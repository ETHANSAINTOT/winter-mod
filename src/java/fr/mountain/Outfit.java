package fr.mountain;

import java.util.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.*;
import net.minecraft.server.level.ServerPlayer;

/** Mountain clothing, and what cold and altitude do to those who go without. */
enum Outfit {
    SKI(12, new int[] {2, 4, 3, 2}, 1),
    FREESTYLE(9, new int[] {1, 3, 2, 1}, 1),
    NEOPRENE(10, new int[] {1, 3, 2, 1}, 1),
    MOUNTAINEERING(18, new int[] {2, 5, 4, 2}, 2),
    OXYGEN(12, new int[] {1, 1, 1, 1}, 1),
    VEST(10, new int[] {2, 2, 2, 2}, 0),
    CLIMBING(10, new int[] {1, 1, 1, 1}, 0),
    HIKING(14, new int[] {2, 2, 2, 2}, 0);

    final int wear, warm;
    final int[] armor;

    Outfit(int wear, int[] armor, int warm) {
        this.wear = wear;
        this.armor = armor;
        this.warm = warm;
    }

    /** What the game needs to know of it; the look comes from assets/mountain/equipment. */
    ArmorMaterial material() {
        return new ArmorMaterial(wear,
            Map.of(ArmorType.HELMET, armor[0], ArmorType.CHESTPLATE, armor[1], ArmorType.LEGGINGS, armor[2], ArmorType.BOOTS, armor[3]), 14,
            SoundEvents.ARMOR_EQUIP_LEATHER, 0, 0, TagKey.create(Registries.ITEM, Mountain.id("repairs_clothing")),
            ResourceKey.create(EquipmentAssets.ROOT_ID, Mountain.id("mountain_" + name().toLowerCase(Locale.ROOT))));
    }

    private static final ArmorType[] TYPES = {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS};

    static final Map<String, Object[]> PIECES = new LinkedHashMap<>();
    static {
        Object[][] all = {{"ski_helmet", SKI, 0}, {"ski_jacket", SKI, 1}, {"ski_trousers", SKI, 2}, {"ski_boots", SKI, 3},
            {"bobble_hat", FREESTYLE, 0}, {"hoodie", FREESTYLE, 1}, {"baggy_trousers", FREESTYLE, 2}, {"snowboard_boots", FREESTYLE, 3},
            {"water_helmet", NEOPRENE, 0}, {"wetsuit_jacket", NEOPRENE, 1}, {"wetsuit_trousers", NEOPRENE, 2},
            {"wetsuit_boots", NEOPRENE, 3}, {"life_jacket", VEST, 1},
            {"climbing_helmet", MOUNTAINEERING, 0}, {"down_jacket", MOUNTAINEERING, 1}, {"mountaineering_bib", MOUNTAINEERING, 2},
            {"crampon_boots", MOUNTAINEERING, 3},
            {"oxygen_mask", OXYGEN, 0}, {"climbing_shoes", CLIMBING, 3}, {"hiking_boots", HIKING, 3}};
        for (Object[] a : all) {
            PIECES.put((String) a[0], a);
        }
    }

    static void register() {
        PIECES.forEach((name, a) -> Mountain.item(name, () -> new Piece((Outfit) a[1], TYPES[(Integer) a[2]], name)));
    }

    static final class Piece extends Item {
        final String key;
        final Outfit material;
        final ArmorType type;

        Piece(Outfit t, ArmorType type, String key) {
            super(Mountain.goods().humanoidArmor(t.material(), type));
            this.key = key;
            material = t;
            this.type = type;
        }

        public void appendHoverText(ItemStack s, net.minecraft.world.item.Item.TooltipContext ctx, net.minecraft.world.item.component.TooltipDisplay shown, java.util.function.Consumer<net.minecraft.network.chat.Component> out, TooltipFlag f) {
            String t = switch (key) {
                case "hiking_boots" -> "Steps up whole blocks";
                case "crampon_boots" -> "Steps up whole blocks • Warm";
                case "climbing_shoes" -> "Climbing: a third less effort";
                case "oxygen_mask" -> "Lets you breathe above 3500 m";
                case "life_jacket" -> "Floats and softens the knocks in white water";
                case "wetsuit_jacket", "wetsuit_trousers", "wetsuit_boots", "water_helmet" -> "Swims faster in canyons";
                case "ski_helmet", "bobble_hat" -> "Protects from falls on skis";
                default -> material.warm > 1 ? "Very warm: high altitude" : "Warm";
            };
            out.accept(T.of(t).withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }

    private static List<ItemStack> worn(Player p) {
        return List.of(p.getItemBySlot(EquipmentSlot.HEAD), p.getItemBySlot(EquipmentSlot.CHEST), p.getItemBySlot(EquipmentSlot.LEGS), p.getItemBySlot(EquipmentSlot.FEET));
    }

    static boolean wears(Player p, String piece) {
        for (ItemStack s : worn(p)) {
            if (s.getItem() instanceof Piece q && q.key.equals(piece)) {
                return true;
            }
        }
        return false;
    }

    static boolean climbs(Player p) {
        return wears(p, "hiking_boots") || wears(p, "crampon_boots");
    }

    /** Damage kept after a tumble. */
    static float padding(Player p) {
        float k = 1;
        for (ItemStack s : worn(p)) {
            if (s.getItem() instanceof Piece q) {
                k -= q.type == ArmorType.HELMET ? .3f : .1f;
            }
        }
        return Math.max(.3f, k);
    }

    static int warmth(Player p) {
        int w = 0;
        for (ItemStack s : worn(p)) {
            w += s.getItem() instanceof Piece q ? q.material.warm
                : s.is(net.minecraft.tags.ItemTags.FREEZE_IMMUNE_WEARABLES) ? 1 : 0;
        }
        return w;
    }

    /** Once a tick on the server, in the Alps. */
    static void weather(ServerPlayer p) {
        if (p.isCreative() || p.isSpectator()) {
            return;
        }
        int y = p.getBlockY(), need = y < 2700 ? 0 : y < 3400 ? 2 : y < 4300 ? 4 : 6;
        boolean shelter = p.level().getBrightness(LightLayer.BLOCK, p.blockPosition()) > 8;
        if (need > 0 && !shelter && warmth(p) < need) {
            // Faster than the thaw of two a tick; the vanilla frost takes over from there.
            p.setTicksFrozen(Math.min(p.getTicksRequiredToFreeze() + 20, p.getTicksFrozen() + 3));
            if (p.tickCount % 100 == 0) {
                Mountain.info(p, "❄ You are freezing: dress warmer or find a shelter");
            }
        }
        if (y > 3500 && !wears(p, "oxygen_mask")) {
            p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, y > 4200 ? 1 : 0, true, false));
            if (p.tickCount % 100 == 0) {
                Mountain.info(p, T.pack("Altitude sickness: you need an oxygen mask above %s", Mountain.altitude(3500)));
                if (y > 4200 && p.getHealth() > 4) {
                    p.hurt(p.damageSources().drown(), 1);
                }
            }
        }
        if (p.isInWater() && (wears(p, "wetsuit_jacket") || wears(p, "wetsuit_trousers"))) {
            p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 30, 0, true, false));
        }
        // Hot springs: warm travertine basins heal.
        if (p.isInWater() && p.tickCount % 40 == 0 && p.level().getBiome(p.blockPosition()).is(Mountain.id("hot_springs"))) {
            p.heal(1);
            p.setTicksFrozen(0);
        }
    }
}
