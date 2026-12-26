package fr.mountain;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import fr.mountain.LiftService.Halt;

/** What happens to the riders: boarding, falling, leaving the world and coming back. */
final class LiftRiders {
    private LiftRiders() {
    }

    // ---- Riders ------------------------------------------------------------------------
    /** People on their way down from a lift: nothing happens to them until they stand on something. */
    static final Set<UUID> FALLING = new HashSet<>();

    static void lower(Player p) {
        FALLING.add(p.getUUID());
    }

    static void follow(ServerPlayer p) {
        if (FALLING.contains(p.getUUID())) {
            p.fallDistance = 0;
            if (p.onGround() || p.isInWater() || p.isPassenger() || p.getAbilities().flying || !p.isAlive()) {
                FALLING.remove(p.getUUID());
                p.removeEffect(MobEffects.SLOW_FALLING);
            } else {
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false));
            }
        }
        if (p.isSpectator() || p.getVehicle() instanceof LiftVehicle) {
            return;
        }
        Level l = p.level();
        LiftQueue.Ticket had = LiftQueue.of(p.getUUID());
        if (had != null) {
            if (l.getGameTime() % 40 == 0 && LiftQueue.place(p.getUUID()) > 1) {
                Mountain.info(p, T.pack("Number %s in the queue", LiftQueue.place(p.getUUID())));
            }
            return;
        }
        BlockPos at = p.blockPosition();
        boolean mat = l.getBlockState(at).is(Mountain.mat) || l.getBlockState(at.below()).is(Mountain.mat);
        boolean walks = !mat && p.onGround() && p.getLastClientInput().forward();
        if (!mat && !walks || p.isShiftKeyDown() || l.getGameTime() % 4 != 0) {
            return;
        }
        LiftGates.Place near = LiftGates.nearest(p, mat ? 5 : 14);
        if (near == null || walks && !LiftGates.within(p, near)) {
            return;
        }
        if (near.lift().halt != Halt.NONE) {
            if (l.getGameTime() % 40 == 0) {
                Mountain.info(p, T.pack("%s: %s", near.lift().name, near.lift().halt.label));
            }
            return;
        }
        if (!SkiPass.admit(p, near.lift())) {
            return;
        }
        LiftQueue.join(p.getUUID(), new LiftQueue.Line(l.dimension(), near.lift().id, near.stop().head(), near.stop().up()), null,
            l.getGameTime());
    }

    static void changedWorld(ServerPlayer p) {
        LiftQueue.leave(p.getUUID());
        FALLING.remove(p.getUUID());
        LiftNetwork.send(p);
    }

    /** Leaving the game in a cabin keeps the seat until one comes back. */
    static void leave(ServerPlayer p) {
        LiftQueue.leave(p.getUUID());
        FALLING.remove(p.getUUID());
        if (p.getVehicle() instanceof LiftVehicle v) {
            LiftNetwork r = LiftNetwork.of(p.level());
            r.absent.put(p.getUUID(), v.memory(p));
            r.setDirty();
        }
    }

    static void join(ServerPlayer p) {
        LiftNetwork.send(p);
        LiftNetwork r = LiftNetwork.of(p.level());
        CompoundTag t = r.absent.remove(p.getUUID());
        if (t != null) {
            r.setDirty();
            if (!LiftVehicle.resume(p, t)) {
                lower(p);
            }
        }
    }
}
