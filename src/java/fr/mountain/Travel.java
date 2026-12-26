package fr.mountain;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import static fr.mountain.Mountain.*;

/** Travel: the lift pass between worlds and valleys, and the heliport. */
final class Travel {
    /** Shuttle destinations from a point: every kind of mountain, nearest first. */
    static List<Resort> shuttles(long seed, int x, int z) {
        List<Resort> all = new ArrayList<>();
        for (var k : Resort.Kind.values()) {
            Resort d = Lattice.nearest(seed, x, z, k);
            if (d != null) {
                all.add(d);
            }
        }
        all.sort(Comparator.comparingDouble(d -> Math.hypot(d.main()[0] - x, d.main()[1] - z)));
        return all;
    }

    /** Sneak-click turns the pages of the pass, a click travels. */
    static void pass(ServerPlayer p, ItemStack stack) {
        if (p.level().dimension() != WORLD) {
            travel(p, false, null);
            return;
        }
        long seed = Terrain.seed;
        var list = shuttles(seed, p.getBlockX(), p.getBlockZ());
        var tag = Tags.of(stack);
        int i = Math.floorMod(tag.getIntOr("Ligne", 0), list.size() + 1);
        if (p.isShiftKeyDown()) {
            i = (i + 1) % (list.size() + 1);
            int page = i;
            Tags.edit(stack, own -> own.putInt("Ligne", page));
            info(p,
                i == 0 ? "Pass: back to the normal world"
                    : T.pack("Shuttle: %s", list.get(i - 1).name) + "  •  " + list.get(i - 1).kind.label + "  •  " +
                        (int) (Math.hypot(list.get(i - 1).main()[0] - p.getBlockX(), list.get(i - 1).main()[1] - p.getBlockZ()))
                        + " m  •  Click to leave");
            return;
        }
        travel(p, i == 0, i == 0 ? null : list.get(i - 1));
        Tags.edit(stack, own -> own.putInt("Ligne", 0));
    }

    static void travel(ServerPlayer p, boolean home, Resort to) {
        var server = p.level().getServer();
        ServerLevel dest = home ? server.overworld() : server.getLevel(WORLD);
        if (dest == null || p.level().dimension() != WORLD && p.level().dimension() != Level.OVERWORLD) {
            info(p, "Only between the mountains and the normal world");
            return;
        }
        if (p.isPassenger()) {
            info(p, "Get off first (sneak)");
            return;
        }
        var data = Records.of(server.overworld());
        BlockPos target;
        float yaw = p.getYRot();
        if (home) {
            target = data.home.getOrDefault(p.getUUID(), dest.getRespawnData().pos());
        } else {
            if (to == null) {
                to = Lattice.gateway(Terrain.seed);
            }
            int[] v = to.main();
            target = new BlockPos(v[0] - Resort.DIR[v[2]][0] * 12, to.yb + 1, v[1] - Resort.DIR[v[2]][1] * 12);
            yaw = Direction.getApproximateNearest(-Resort.DIR[v[2]][0], 0, -Resort.DIR[v[2]][1]).toYRot();
        }
        BlockPos foot = dry(dest, target);
        if (foot == null) {
            info(p, "No dry ground here: clear a landing area");
            return;
        }
        if (!home && p.level().dimension() != WORLD) {
            data.home.put(p.getUUID(), p.blockPosition());
            data.setDirty();
        }
        Race.leave(p);
        p.teleportTo(dest, foot.getX() + .5, foot.getY() + .05, foot.getZ() + .5, java.util.Set.of(), yaw, 0, true);
        p.setDeltaMovement(0, 0, 0);
        p.fallDistance = 0;
        if (home) {
            info(p, "Back from the mountains");
        } else {
            title(p, to.kind.label, to.name + "  •  " + T.pack("summit %s", altitude(to.yp)));
            Logbook.grant(p, "arrival");
        }
    }

    static void title(ServerPlayer p, String title, String sub) {
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(8, 50, 16));
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(T.of(sub)));
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(T.of(title)));
    }

    /** The wanted point, or a clear, dry surface close to it. */
    static BlockPos dry(ServerLevel dest, BlockPos target) {
        for (int i = 0; i < 83; i++) {
            int x = target.getX(), z = target.getZ();
            if (i > 1) {
                x += ((i - 2) % 9 - 4) * 3;
                z += ((i - 2) / 9 - 4) * 3;
            }
            if (!dest.getWorldBorder().isWithinBounds(new BlockPos(x, 0, z))) {
                continue;
            }
            dest.getChunk(x >> 4, z >> 4);
            int y = i == 0 ? target.getY() : dest.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            var foot = new BlockPos(x, y, z);
            if (y <= dest.getMinY() || y + 1 >= dest.getMaxY() + 1 ||
                !dest.getBlockState(foot.below()).isFaceSturdy(dest, foot.below(), Direction.UP) ||
                !dest.getBlockState(foot).getCollisionShape(dest, foot).isEmpty()
                || !dest.getBlockState(foot.above()).getCollisionShape(dest, foot.above()).isEmpty() ||
                !dest.getFluidState(foot).isEmpty() || !dest.getFluidState(foot.above()).isEmpty()) {
                continue;
            }
            return foot;
        }
        return null;
    }

    static void heliski(ServerPlayer p) {
        if (p.level().dimension() != WORLD) {
            info(p, "The helicopter only flies in the mountains");
            return;
        }
        LiftVehicle.stow(p);
        Resort d = Lattice.at(Terrain.seed, p.getBlockX(), p.getBlockZ());
        if (d == null) {
            d = Lattice.nearest(Terrain.seed, p.getBlockX(), p.getBlockZ(), null);
        }
        int[] v = d.main();
        int off = d.kind == Resort.Kind.TITAN ? 5 : 30;
        ServerLevel l = p.level();
        BlockPos foot = dry(l, new BlockPos(d.cx + Resort.DIR[v[2]][0] * off, d.yp + 1, d.cz + Resort.DIR[v[2]][1] * off));
        if (foot == null) {
            info(p, "Cannot land: the summit is cluttered");
            return;
        }
        Race.leave(p);
        l.playSound(null, p.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 2, .6f);
        p.teleportTo(l, foot.getX() + .5, foot.getY() + .05, foot.getZ() + .5, java.util.Set.of(),
            Direction.getApproximateNearest(Resort.DIR[v[2]][0], 0, Resort.DIR[v[2]][1]).toYRot(), 10, true);
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false));
        l.playSound(null, foot, SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 2, .6f);
        title(p, d.name, "Heli-skiing drop • " + altitude(d.yp));
        Logbook.grant(p, "heliski");
    }
}
