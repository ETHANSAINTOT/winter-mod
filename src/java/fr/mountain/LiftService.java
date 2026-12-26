package fr.mountain;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;

/** How a lift is run: who owns it, when it opens, how fast it goes, what is broken. Nothing here moves a vehicle. */
final class LiftService {
    enum Mode {
        OPEN("Open"), SLOWED("Slowed down"), CLOSED("Closed"), MAINTENANCE("Under maintenance");
        final String label;

        Mode(String label) {
            this.label = label;
        }
    }
    /** Why a lift stands still or crawls, the most serious first. */
    enum Halt {
        NONE("Running"), EMERGENCY("Emergency stop"), OBSTACLE("Something is in the way"), FAULT("Out of order"), MAINTENANCE("Under maintenance"),
        CLOSED("Closed"), HOURS("Closed at this hour"), WIND("Too much wind"), STORM("Thunderstorm");
        final String label;

        Halt(String label) {
            this.label = label;
        }
    }
    /** Breakdowns of the simulation mode; crawl is the pace the backup engine still allows. */
    enum Fault {
        NONE("No fault", 0), POWER("Power failure", .25), DOOR("Door fault", 0), ICE("Ice on the cable", .3), ROLLER("Roller fault", .3);
        final String label;
        final double crawl;

        Fault(String label, double crawl) {
            this.label = label;
            this.crawl = crawl;
        }
    }

    static final int ALL_PASSES = (1 << SkiPass.Kind.values().length) - 1;

    Mode mode = Mode.OPEN;
    Fault fault = Fault.NONE;
    /** Opening hours in game hours; 0 to 24 never closes. */
    int opens = 0, closes = 24;
    /** Wind in km/h above which the lift stops; it slows down from three quarters of it. */
    int wind;
    /** Share of the seats offered, in percent. */
    int flow = 100;
    boolean backup;
    /** Emergency stop pressed in the control room; redstone has its own. */
    boolean stopped;
    /** Last support served on the way up when only the lower sections run, 0 for the whole line. */
    int last;
    /** Kinds of pass taken here, one bit each. */
    int passes = ALL_PASSES;
    /** 0 is new, 1 is worn out: it grows with the hours run and an inspection brings it back to 0. */
    double wear;
    long carried;
    UUID owner;
    String ownerName = "";
    final List<UUID> staff = new ArrayList<>();

    /** The owner, the staff, and everybody when nobody owns the lift. */
    boolean allows(UUID player) {
        return owner == null || owner.equals(player) || staff.contains(player);
    }

    boolean hour(long dayTime) {
        if (opens == 0 && closes == 24 || opens == closes) {
            return true;
        }
        int now = (int) ((dayTime / 1000 + 6) % 24);
        return opens < closes ? now >= opens && now < closes : now >= opens || now < closes;
    }

    LiftService copy() {
        return load(save());
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("Mode", mode.name());
        t.putString("Fault", fault.name());
        t.putInt("Opens", opens);
        t.putInt("Closes", closes);
        t.putInt("Wind", wind);
        t.putInt("Flow", flow);
        t.putBoolean("Backup", backup);
        t.putBoolean("Stopped", stopped);
        t.putInt("Last", last);
        t.putInt("Passes", passes);
        t.putDouble("Wear", wear);
        t.putLong("Carried", carried);
        t.putString("OwnerName", ownerName);
        if (owner != null) {
            Tags.uuid(t, "Owner", owner);
        }
        ListTag l = new ListTag();
        for (UUID u : staff) {
            l.add(new net.minecraft.nbt.IntArrayTag(net.minecraft.core.UUIDUtil.uuidToIntArray(u)));
        }
        t.put("Staff", l);
        return t;
    }

    static LiftService load(CompoundTag t) {
        LiftService s = new LiftService();
        s.mode = named(Mode.values(), t.getStringOr("Mode", ""), Mode.OPEN);
        s.fault = named(Fault.values(), t.getStringOr("Fault", ""), Fault.NONE);
        s.opens = Math.max(0, Math.min(24, t.getIntOr("Opens", 0)));
        s.closes = t.contains("Closes") ? Math.max(0, Math.min(24, t.getIntOr("Closes", 0))) : 24;
        s.wind = t.getIntOr("Wind", 0);
        s.flow = t.contains("Flow") ? Math.max(10, Math.min(100, t.getIntOr("Flow", 0))) : 100;
        s.backup = t.getBooleanOr("Backup", false);
        s.stopped = t.getBooleanOr("Stopped", false);
        s.last = Math.max(0, t.getIntOr("Last", 0));
        s.passes = t.contains("Passes") ? t.getIntOr("Passes", 0) & ALL_PASSES : ALL_PASSES;
        s.wear = Math.max(0, Math.min(1, t.getDoubleOr("Wear", 0)));
        s.carried = t.getLongOr("Carried", 0);
        s.ownerName = t.getStringOr("OwnerName", "");
        s.owner = t.contains("Owner") ? Tags.uuid(t, "Owner") : null;
        for (Tag u : t.getListOrEmpty("Staff")) {
            u.asIntArray().map(net.minecraft.core.UUIDUtil::uuidFromIntArray).ifPresent(s.staff::add);
        }
        return s;
    }

    static <E extends Enum<E>> E named(E[] all, String name, E usual) {
        for (E e : all) {
            if (e.name().equals(name)) {
                return e;
            }
        }
        return usual;
    }
}
