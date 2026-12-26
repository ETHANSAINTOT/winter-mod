package fr.mountain;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** The electronic pass: what it opens, until when, and the rides it has counted. */
final class SkiPass {
    static final Identifier BUY = Mountain.id("pass_buy");
    /** Rides kept in the history of a card. */
    private static final int HISTORY = 12;

    enum Kind {
        DAY("Day pass", 1, 3), WEEK("Week pass", 7, 14), SEASON("Season pass", 90, 48), PEDESTRIAN("Pedestrian pass", 1, 1),
        BEGINNER("Beginner pass", 1, 1), MULTI("Multi-resort pass", 7, 24);
        final String label;
        /** Length in game days, price in emeralds. */
        final int days, price;

        Kind(String label, int days, int price) {
            this.label = label;
            this.days = days;
            this.price = price;
        }
    }

    /** Opens the shop; filled in by the client. */
    static Consumer<BlockPos> shop = p -> {
    };

    /** Day shown on the cards in the inventory: the client keeps it up to date. */
    static long today;

    private SkiPass() {
    }

    // ---- What a card says ----------------------------------------------------------------
    static Kind kind(ItemStack s) {
        CompoundTag t = Tags.of(s);
        return !t.contains("Kind") ? null : LiftService.named(Kind.values(), t.getStringOr("Kind", ""), Kind.DAY);
    }

    static long today(Level l) {
        return Math.floorDiv(l.getOverworldClockTime(), 24000L);
    }

    static ItemStack issue(Kind k, String resort, long today) {
        ItemStack s = new ItemStack(Mountain.items.get("lift_pass"));
        CompoundTag t = Tags.of(s);
        t.putString("Kind", k.name());
        t.putString("Resort", resort);
        t.putLong("From", today);
        t.putLong("Until", today + k.days - 1);
        Tags.edit(s, own -> own.merge(t));
        return s;
    }

    /** Why this card does not open this lift, or null. */
    static String refuse(ItemStack s, Ropeway w, String resort, long today) {
        Kind k = kind(s);
        CompoundTag t = Tags.of(s);
        if (k == null) {
            return "This pass is blank: buy one at a ticket machine";
        }
        if (today > t.getLongOr("Until", 0) || today < t.getLongOr("From", 0)) {
            return "This pass has expired";
        }
        if (k != Kind.MULTI && !resort.isEmpty() && !t.getStringOr("Resort", "").isEmpty() && !t.getStringOr("Resort", "").equals(resort)) {
            return T.pack("This pass is for %s", T.raw(t.getStringOr("Resort", "")));
        }
        if (k == Kind.PEDESTRIAN && w.kind.skiing()) {
            return "Pedestrians may only take cabins and trains";
        }
        if (k == Kind.BEGINNER && !gentle(w)) {
            return "This lift is not on the beginner pass";
        }
        if ((w.service.passes & 1 << k.ordinal()) == 0) {
            return "This lift does not take that pass";
        }
        return null;
    }

    /** Lifts of the learners' area: carpets, ropes, and whatever stays low. */
    static boolean gentle(Ropeway w) {
        return w.kind.family == LiftKind.Family.BELT || w.kind == LiftKind.ROPE_TOW || w.drop() < 130;
    }

    /** The card that opens a lift, or the best reason why none does. */
    static ItemStack card(Player p, Ropeway w, String resort, String[] why) {
        long today = today(p.level());
        why[0] = "You need a ski pass: buy one at a ticket machine";
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(Mountain.items.get("lift_pass"))) {
                String no = refuse(s, w, resort, today);
                if (no == null) {
                    return s;
                }
                why[0] = no;
            }
        }
        return ItemStack.EMPTY;
    }

    static String resort(Level l, double x, double z) {
        if (l.dimension() != Mountain.WORLD || Terrain.seed == 0) {
            return "";
        }
        Resort d = Lattice.at(Terrain.seed, (int) x, (int) z);
        return d == null ? "" : d.name;
    }

    /** At the gates: true when somebody may go through. Without the rule on, a card only counts the rides. */
    static boolean admit(ServerPlayer p, Ropeway w) {
        String[] why = new String[1];
        ItemStack s = card(p, w, resort(p.level(), w.heads[0].x(), w.heads[0].z()), why);
        if (s.isEmpty() && Settings.server.passes && !p.isCreative()) {
            Mountain.info(p, why[0]);
            if (p.level().getGameTime() % 40 < 4) {
                p.level().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, .6f, .6f);
            }
            return false;
        }
        return true;
    }

    /** Counts a ride on the card that opened the gate. */
    static void ridden(ServerPlayer p, Ropeway w) {
        ItemStack s = card(p, w, resort(p.level(), w.heads[0].x(), w.heads[0].z()), new String[1]);
        if (s.isEmpty()) {
            return;
        }
        CompoundTag t = Tags.of(s);
        t.putInt("Rides", t.getIntOr("Rides", 0) + 1);
        t.putInt("Climbed", t.getIntOr("Climbed", 0) + (int) w.drop());
        ListTag l = t.getListOrEmpty("History");
        CompoundTag r = new CompoundTag();
        r.putString("Lift", w.name);
        r.putLong("Time", p.level().getOverworldClockTime());
        l.add(0, r);
        while (l.size() > HISTORY) {
            l.remove(l.size() - 1);
        }
        t.put("History", l);
        Tags.edit(s, own -> own.merge(t));
        p.level().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, .7f, 1.6f);
    }

    static String clock(long dayTime) {
        long h = (dayTime / 1000 + 6) % 24, m = dayTime % 1000 * 60 / 1000;
        return String.format("%02d:%02d", h, m);
    }

    static List<Component> read(ItemStack s, long today, boolean whole) {
        List<Component> out = new ArrayList<>();
        Kind k = kind(s);
        CompoundTag t = Tags.of(s);
        if (k == null) {
            out.add(T.of("Blank card: buy a pass at a ticket machine").withStyle(ChatFormatting.GRAY));
            return out;
        }
        out.add(T.of(k.label).withStyle(ChatFormatting.AQUA));
        if (k != Kind.MULTI && !t.getStringOr("Resort", "").isEmpty()) {
            out.add(T.of(t.getStringOr("Resort", "")).withStyle(ChatFormatting.GRAY));
        }
        long left = t.getLongOr("Until", 0) - today + 1;
        out.add((left > 0 ? T.of("%s days left", left) : T.of("Expired")).withStyle(left > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
        out.add(T.of("%s rides • %s m climbed", t.getIntOr("Rides", 0), t.getIntOr("Climbed", 0)).withStyle(ChatFormatting.GRAY));
        if (whole) {
            for (Tag r : t.getListOrEmpty("History")) {
                CompoundTag c = (CompoundTag) r;
                out.add(Component.literal("  " + clock(c.getLongOr("Time", 0)) + "  ").append(T.of(c.getStringOr("Lift", ""))).withStyle(ChatFormatting.GRAY));
            }
        }
        return out;
    }

    // ---- Buying --------------------------------------------------------------------------
    static void buy(ServerPlayer p, BlockPos at, int kind) {
        if (kind < 0 || kind >= Kind.values().length || at.distToCenterSqr(p.position()) > 100 || !p.level().getBlockState(at).is(Mountain.blocks.get("ticket_machine"))) {
            return;
        }
        Kind k = Kind.values()[kind];
        if (!p.isCreative()) {
            if (p.getInventory().countItem(Items.EMERALD) < k.price) {
                Mountain.info(p, T.pack("%s emeralds are needed", k.price));
                return;
            }
            p.getInventory().clearOrCountMatchingItems(s -> s.is(Items.EMERALD), false, k.price, p.inventoryMenu.getCraftSlots());
        }
        ItemStack s = issue(k, resort(p.level(), at.getX(), at.getZ()), today(p.level()));
        if (!p.addItem(s)) {
            p.drop(s, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        Mountain.info(p, T.pack("%s: have a good time!", k.label));
        p.level().playSound(null, at, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, .7f, 1.3f);
    }
}
