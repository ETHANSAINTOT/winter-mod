package fr.mountain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Slabs of snow that let go on steep, loaded slopes; those caught are carried down and buried under the deposit. */
final class Avalanche {
    /** Slopes, as rise over run, on which a slab can start, and below which it stops. */
    static final double STEEP = .52, CLIFF = 1.25, FLAT = .17;
    /** Loose snow needed on the slope, in centimetres. */
    static final double SLAB = 20;
    private static final int LIFE = 900;
    /** How far a slide is seen, in blocks. */
    private static final double SEEN = 320;
    static final SimpleParticleType POWDER = new SimpleParticleType(true);
    private static final List<Avalanche> RUNNING = new ArrayList<>();
    /** When each player was dug in, for the searchers. */
    static final Map<UUID, BlockPos> BURIED = new HashMap<>();

    private final ServerLevel level;
    private final Set<UUID> caught = new HashSet<>();
    private double x, y, z, speed = .25, width = 5;
    private Vec3 way = Vec3.ZERO;
    private int age;

    private Avalanche(ServerLevel level, double x, double y, double z) {
        this.level = level;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    // ---- Starting ------------------------------------------------------------------------
    /** Chance that a skier sets off a slab, each time it is asked. */
    static double chance(int danger, double steep, double fresh) {
        if (danger < 3 || steep < STEEP || steep > CLIFF || fresh < SLAB) {
            return 0;
        }
        return .004 * Math.pow(danger - 2, 1.5) * Math.min(1.5, (steep - STEEP) * 4 + .5);
    }

    /** Twice a second for every skier away from the runs. */
    private static void tempt(ServerLevel l, ServerPlayer p) {
        if (!(p.getVehicle() instanceof Ride r) || !Ride.slides(r.gear()) || r.flag(Ride.AIR) || Snow.run(l, p.getBlockX(), p.getBlockZ()) != null) {
            return;
        }
        double[] s = Snow.gradient(l, p.getX(), p.getY(), p.getZ());
        double fresh = SnowCover.of(l).fresh(l, p.getBlockX(), p.getBlockZ(), false);
        if (l.getRandom().nextDouble() < chance(Weather.avalanche(l, p.blockPosition()), Math.hypot(s[0], s[1]), fresh)) {
            // The slab breaks some way above the skier.
            double n = Math.max(.01, Math.hypot(s[0], s[1])), up = 14 + l.getRandom().nextInt(14);
            start(l, p.getX() + s[0] / n * up, p.getY() + n * up, p.getZ() + s[1] / n * up);
        }
    }

    /** Lets a slope go; false when there is nothing to come down. */
    static boolean start(ServerLevel l, double x, double y, double z) {
        double ground = Snow.height(l, x, y, z);
        for (int k = 1; Double.isNaN(ground) && k < 6; k++) {
            ground = Snow.height(l, x, y - k * 5, z);
        }
        if (Double.isNaN(ground) || RUNNING.size() > 4) {
            return false;
        }
        double[] s = Snow.gradient(l, x, ground, z);
        if (Math.hypot(s[0], s[1]) < FLAT * 1.5 || SnowCover.of(l).fresh(l, (int) x, (int) z, false) < SLAB * .5) {
            return false;
        }
        RUNNING.add(new Avalanche(l, x, ground, z));
        l.playSound(null, BlockPos.containing(x, ground, z), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.WEATHER, 6, .5f);
        return true;
    }

    // ---- Running -------------------------------------------------------------------------
    static void tick(ServerLevel l) {
        if (Settings.server.avalanches && l.dimension() == Mountain.WORLD && l.getGameTime() % 10 == 0) {
            for (ServerPlayer p : l.players()) {
                tempt(l, p);
                searching(p);
            }
        }
        for (Iterator<Avalanche> i = RUNNING.iterator(); i.hasNext(); ) {
            Avalanche a = i.next();
            if (a.level == l && !a.run()) {
                i.remove();
            }
        }
    }

    static void stop() {
        RUNNING.clear();
        BURIED.clear();
    }

    private boolean run() {
        if (++age > LIFE || !level.isLoaded(BlockPos.containing(x, y, z))) {
            return false;
        }
        double[] s = Snow.gradient(level, x, y, z);
        double steep = Math.hypot(s[0], s[1]);
        if (steep > .02) {
            way = way.scale(.9).add(new Vec3(-s[0], 0, -s[1]).scale(.1 / steep)).normalize();
        }
        speed = Math.min(1.7, speed + Motion.GRAVITY * 1.3 * steep / (1 + steep * steep) - .0062 - speed * speed * .0022);
        if (speed < .12 || steep < FLAT && speed < .4) {
            settle();
            return false;
        }
        x += way.x * speed;
        z += way.z * speed;
        double ground = Snow.height(level, x, y, z);
        y = Double.isNaN(ground) ? y - 1.5 : ground;
        width = Math.min(44, width + .16);
        show();
        carry();
        if (age % 3 == 0) {
            SnowCover cover = SnowCover.of(level);
            for (double k = -width / 2; k <= width / 2; k += 4) {
                int px = (int) Math.floor(x - way.z * k), pz = (int) Math.floor(z + way.x * k);
                cover.pass(level, px, pz, 45);
                cover.add(level, px, pz, -40);
            }
        }
        return true;
    }

    private void show() {
        BlockParticleOption lump = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState());
        for (int k = 0; k < 8; k++) {
            double side = (level.getRandom().nextDouble() - .5) * width, back = level.getRandom().nextDouble() * 9;
            double px = x - way.z * side - way.x * back, pz = z + way.x * side - way.z * back, py = Snow.height(level, px, y, pz);
            if (Double.isNaN(py)) {
                continue;
            }
            // No count: the three numbers are then the way the billow leaves.
            puff(level, POWDER, new Vec3(px, py + 1 + level.getRandom().nextDouble() * 1.6, pz), 0, new Vec3(way.x * speed * .7, .05 + speed * .07, way.z * speed * .7), 1);
            puff(level, lump, new Vec3(px, py + .5, pz), 9, new Vec3(1.4, .5, 1.4), .2);
            puff(level, ParticleTypes.SNOWFLAKE, new Vec3(px, py + 2.6, pz), 4, new Vec3(2.2, 1.6, 2.2), .1);
        }
        if (age % 12 == 0) {
            level.playSound(null, BlockPos.containing(x, y, z), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 5, .5f);
        }
    }

    /** Particles seen from the other side of the valley: the game keeps the ordinary ones within 32 blocks. */
    static void puff(ServerLevel l, ParticleOptions kind, Vec3 at, int count, Vec3 spread, double pace) {
        for (ServerPlayer p : l.players()) {
            if (p.distanceToSqr(at) < SEEN * SEEN) {
                l.sendParticles(p, kind, true, true, at.x, at.y, at.z, count, spread.x, spread.y, spread.z, pace);
            }
        }
    }

    private void carry() {
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - x, dz = p.getZ() - z, along = dx * way.x + dz * way.z, side = Math.abs(-dx * way.z + dz * way.x);
            if (p.isSpectator() || p.getAbilities().flying || along > 3 || along < -10 || side > width / 2 || p.getY() > y + 5 + Math.max(0, -along) || p.getY() < y - 8) {
                continue;
            }
            if (p.getVehicle() instanceof LiftVehicle || p.getVehicle() instanceof Ride r && (r.gear().equals("helicopter") || r.flag(Ride.AIR) && Ride.flies(r.gear()))) {
                continue;
            }
            if (caught.add(p.getUUID())) {
                p.stopRiding();
                Stats.add(p, "avalanches", 1);
                p.sendSystemMessage(T.of("Avalanche! You are swept away").withStyle(net.minecraft.ChatFormatting.RED));
                if (!p.isCreative()) {
                    p.hurt(p.damageSources().flyIntoWall(), 4 * Outfit.padding(p));
                }
            }
            p.setDeltaMovement(way.x * speed * .9, .12, way.z * speed * .9);
            p.syncVelocity = true;
            p.fallDistance = 0;
        }
    }

    /** The deposit: heaps of lumpy snow, and those it covers. */
    private void settle() {
        for (int k = 0; k < 90; k++) {
            double side = (level.getRandom().nextDouble() - .5) * width * .8, back = level.getRandom().nextDouble() * 14 - 4;
            double px = x - way.z * side - way.x * back, pz = z + way.x * side - way.z * back, py = Snow.height(level, px, y, pz);
            if (Double.isNaN(py)) {
                continue;
            }
            BlockPos at = BlockPos.containing(px, py + .01, pz);
            BlockState here = level.getBlockState(at);
            if (here.isAir() || here.getBlock() instanceof SnowLayerBlock) {
                level.setBlock(at, k % 3 == 0 ? Blocks.SNOW_BLOCK.defaultBlockState() : Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3 + level.getRandom().nextInt(5)), 2);
            }
        }
        for (UUID id : caught) {
            if (level.getPlayerByUUID(id) instanceof ServerPlayer p && p.distanceToSqr(x, y, z) < 900 && !p.isCreative()) {
                bury(p);
            }
        }
    }

    private void bury(ServerPlayer p) {
        BlockPos at = p.blockPosition();
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 3, 1))) {
            boolean body = q.getX() == at.getX() && q.getZ() == at.getZ() && q.getY() <= at.getY() + 1;
            BlockState s = level.getBlockState(q);
            if (s.isAir() || s.getBlock() instanceof SnowLayerBlock) {
                level.setBlock(q, (body ? Blocks.POWDER_SNOW : Blocks.SNOW_BLOCK).defaultBlockState(), 2);
            }
        }
        BURIED.put(p.getUUID(), at);
        p.sendSystemMessage(T.of("Buried under the snow! Dig upwards, or wait for somebody with a transceiver and a shovel").withStyle(net.minecraft.ChatFormatting.AQUA));
    }

    // ---- Searching -----------------------------------------------------------------------
    /** A transceiver in the hand looks for the others: distance, arrow and beeps, as on the real ones. */
    private static void searching(ServerPlayer p) {
        BlockPos hole = BURIED.get(p.getUUID());
        if (hole != null && (p.blockPosition().distSqr(hole) > 9 || p.level().canSeeSky(p.blockPosition().above()))) {
            BURIED.remove(p.getUUID());
        }
        if (!p.getMainHandItem().is(Mountain.items.get("transceiver"))) {
            return;
        }
        ServerPlayer best = null;
        double near = 70;
        for (ServerPlayer o : p.level().players()) {
            double d = o.distanceTo(p);
            if (o != p && d < near && o.getInventory().countItem(Mountain.items.get("transceiver")) > 0) {
                best = o;
                near = d;
            }
        }
        if (best == null) {
            Mountain.info(p, "Searching... no signal within 70 m");
            return;
        }
        double a = Math.toDegrees(Math.atan2(-(best.getX() - p.getX()), best.getZ() - p.getZ())) - p.getYRot();
        String[] arrows = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
        String arrow = near < 3 ? "✕" : arrows[(int) Math.floorMod(Math.round(a / 45), 8L)];
        Mountain.info(p, arrow + "  " + String.format("%.1f m", near) + (near < 3 ? "  •  Probe here, then dig" : ""));
        if (p.level().getGameTime() % (near < 5 ? 10 : near < 20 ? 20 : 40) == 0) {
            p.level().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, .5f, near < 5 ? 2 : near < 20 ? 1.5f : 1);
        }
    }

    /** Sounding the snow with the probe. */
    static void probe(ServerPlayer p, BlockPos at) {
        for (ServerPlayer o : p.level().players()) {
            if (o != p && Math.hypot(o.getX() - at.getX() - .5, o.getZ() - at.getZ() - .5) < 1.3 && o.getY() < at.getY() + 1 && o.getY() > at.getY() - 6) {
                Mountain.info(p, T.pack("Somebody is there, %s m down: dig!", String.format("%.1f", Math.max(0, at.getY() - o.getY() - .8))));
                p.level().playSound(null, at, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 1, 1.4f);
                return;
            }
        }
        Mountain.info(p, "Nothing under the probe");
        p.level().playSound(null, at, Noise.of("block.snow.hit"), SoundSource.PLAYERS, .8f, .8f);
    }
}
