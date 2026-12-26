package fr.mountain;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;

/** The rider's log: points per discipline, the ski-school stars they earn, and the advancements. */
final class Logbook {
    static final String[] SPORTS = {"freestyle", "ski", "slalom", "ski_jump", "speed", "climbing", "abseil", "canyoning", "rafting",
        "flight", "hiking", "biking", "competition"};
    static final String[] RANKS = {"Chick", "Bear Cub", "Snowflake", "First Star", "Second Star", "Third Star", "Bronze Star", "Gold Star",
        "Golden Chamois", "Mountain Legend"};
    static final int[] THRESHOLDS = {0, 300, 900, 2000, 4000, 7500, 13000, 22000, 38000, 65000};

    private static String key(ServerPlayer p, String sport) {
        return p.getUUID() + "_pts_" + sport;
    }

    static int total(ServerPlayer p) {
        var best = Records.of(p.level()).best;
        int t = 0;
        for (String s : SPORTS) {
            t += best.getOrDefault(key(p, s), 0);
        }
        return t;
    }

    static int rank(int points) {
        int r = 0;
        while (r + 1 < THRESHOLDS.length && points >= THRESHOLDS[r + 1]) {
            r++;
        }
        return r;
    }

    static void score(ServerPlayer p, String sport, int points) {
        if (points <= 0) {
            return;
        }
        Records data = Records.of(p.level());
        int before = rank(total(p));
        data.best.merge(key(p, sport), points, Integer::sum);
        data.setDirty();
        int after = rank(total(p));
        if (after <= before) {
            return;
        }
        p.sendSystemMessage(T.of("✦ New level: %s ✦", RANKS[after]).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        ItemStack prize = new ItemStack(Items.EMERALD, after * 3);
        if (!p.addItem(prize)) {
            p.drop(prize, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        Race.signal(p, 1.9f);
        if (after >= 4) {
            grant(p, "star");
        }
        if (after >= 8) {
            grant(p, "chamois");
        }
    }

    static int show(ServerPlayer p) {
        var best = Records.of(p.level()).best;
        int t = total(p), r = rank(t);
        p.sendSystemMessage(T.of("— Logbook of %s —", Component.literal(p.getScoreboardName())).withStyle(ChatFormatting.AQUA));
        p.sendSystemMessage(T.of(RANKS[r] + "  •  " + t + " pts"
            + (r + 1 < THRESHOLDS.length ? "  •  " + T.pack("next: %s at %s", RANKS[r + 1], THRESHOLDS[r + 1]) : "")));
        for (String s : SPORTS) {
            int v = best.getOrDefault(key(p, s), 0);
            if (v > 0) {
                p.sendSystemMessage(
                    Component.literal("  ").append(T.of("sport." + s)).append(": " + v + " pts").withStyle(ChatFormatting.GRAY));
            }
        }
        return 1;
    }

    static void grant(ServerPlayer p, String name) {
        var adv = p.level().getServer().getAdvancements().get(Mountain.id(name));
        if (adv != null && !p.getAdvancements().getOrStartProgress(adv).isDone()) {
            p.getAdvancements().award(adv, "fait");
        }
    }
}
