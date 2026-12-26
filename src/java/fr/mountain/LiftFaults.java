package fr.mountain;

import fr.mountain.LiftService.Fault;
import fr.mountain.LiftService.Mode;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

/** The optional simulation of breakdowns: wear, ice, power cuts, and the work of those who keep the lifts going. */
final class LiftFaults {
    /** Seconds of running after which a lift is worn out, and seconds between two faults of a worn one. */
    private static final double LIFE = 5 * 3600, BETWEEN = 900;
    /** Seconds the staff of a resort needs to put its own lifts right. */
    private static final int STAFF = 240;
    /** Strokes of the tools for a repair, and the ones already given. */
    static final int WORK = 4;
    private static final Map<BlockPos, Integer> DONE = new HashMap<>();
    private static final Map<BlockPos, Integer> SINCE = new HashMap<>();

    private LiftFaults() {
    }

    /** Chance of a fault in one second. */
    static double chance(double wear) {
        return Math.pow(Math.min(1, wear), 2) / BETWEEN + 1 / 28800.0;
    }

    /** What breaks, given the weather: ice only on cables, doors only on cabins. */
    static Fault pick(Ropeway w, Weather.Sky sky, RandomSource r) {
        boolean cable = w.kind.family != LiftKind.Family.RAIL && w.kind.family != LiftKind.Family.BELT;
        if (cable && (sky == Weather.Sky.FROST || sky == Weather.Sky.BLIZZARD) && r.nextInt(3) > 0) {
            return Fault.ICE;
        }
        return switch (r.nextInt(3)) {
            case 0 -> Fault.POWER;
            case 1 -> w.kind.closed() ? Fault.DOOR : Fault.ROLLER;
            default -> Fault.ROLLER;
        };
    }

    /** Every second, for a lift somebody is near; true when it changed. */
    static boolean run(ServerLevel l, Ropeway w) {
        LiftService s = w.service;
        if (!Settings.server.breakdowns) {
            if (s.fault == Fault.NONE) {
                return false;
            }
            s.fault = Fault.NONE;
            return true;
        }
        if (s.fault != Fault.NONE) {
            if (w.resort && s.owner == null && SINCE.merge(w.id, 1, Integer::sum) > STAFF) {
                mend(w);
                tell(l, w, T.pack("%s runs again", w.name));
                return true;
            }
            return false;
        }
        if (!w.moving(l.getGameTime())) {
            return false;
        }
        s.wear = Math.min(1, s.wear + 1 / LIFE);
        if (l.getRandom().nextDouble() < chance(s.wear)) {
            s.fault = pick(w, Weather.at(l, w.heads[0].x(), w.heads[0].z()).sky(), l.getRandom());
            tell(l, w, T.pack("%s: %s", w.name, s.fault.label));
            var h = w.heads[0];
            l.playSound(null, BlockPos.containing(h.x(), h.y(), h.z()), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3, .6f);
            return true;
        }
        return false;
    }

    private static void mend(Ropeway w) {
        w.service.fault = Fault.NONE;
        w.service.wear = 0;
        SINCE.remove(w.id);
        DONE.remove(w.id);
    }

    static void tell(ServerLevel l, Ropeway w, String text) {
        for (ServerPlayer p : l.players()) {
            if (w.near(p.getX(), p.getZ(), 80)) {
                p.sendSystemMessage(T.of(text));
            }
        }
    }

    /** Takes the nugget a stroke costs; false when there is none left. */
    static boolean pay(Player p) {
        return p.isCreative() || p.getInventory().clearOrCountMatchingItems(i -> i.is(Items.IRON_NUGGET), false, 1, p.inventoryMenu.getCraftSlots()) > 0;
    }

    /** One stroke of the tools on a station: inspection first, then the repair, a nugget of iron each time. */
    static void work(ServerPlayer p, Ropeway w) {
        LiftService s = w.service;
        if (!LiftNetwork.mayRun(p, w) && !(w.resort && p.mayBuild())) {
            Mountain.info(p, T.pack("This lift belongs to %s", s.ownerName));
            return;
        }
        if (s.fault == Fault.NONE && s.wear < .05) {
            Mountain.info(p, T.pack("%s: everything is in order", w.name));
            return;
        }
        if (!pay(p)) {
            Mountain.info(p, "Iron nuggets are needed for the repairs");
            return;
        }
        p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .5f, 1.4f);
        int n = DONE.merge(w.id, 1, Integer::sum);
        if (n < WORK) {
            Mountain.info(p, T.pack("%s: %s • worn at %s %%", w.name, s.fault.label, Math.round(s.wear * 100)) + "  •  " + n + "/" + WORK);
            return;
        }
        LiftNetwork.change(p.level(), w, LiftFaults::mend);
        SINCE.remove(w.id);
        DONE.remove(w.id);
        tell(p.level(), w, T.pack("%s has been inspected and repaired", w.name));
        Logbook.grant(p, "mechanic");
    }

    /** Before the first ride of a worn lift, its operator is reminded of the inspection. */
    static boolean due(Ropeway w) {
        return w.service.wear > .75 && w.service.mode != Mode.MAINTENANCE;
    }

    static void clear() {
        DONE.clear();
        SINCE.clear();
    }
}
