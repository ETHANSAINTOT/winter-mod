package fr.mountain;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** The booklet: the whole mod explained, chapter by chapter, in English and in French. */
final class GuideBook extends Item {
    static Runnable screen = () -> {
    };
    private static final String GIVEN = "MountainGuide";

    GuideBook() {
        super(Mountain.goods().stacksTo(1));
    }

    /** One for everybody, the first time they come into a world. */
    static void welcome(ServerPlayer p) {
        CompoundTag kept = p.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        if (!Settings.server.guideAtStart || kept.getBooleanOr(GIVEN, false)) {
            return;
        }
        kept.putBoolean(GIVEN, true);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        if (p.getInventory().add(new ItemStack(Mountain.items.get("guide_book")))) {
            p.sendSystemMessage(T.of("A guide to the mountains is in your bag: click to open it").withStyle(ChatFormatting.AQUA));
        }
    }

    public InteractionResult use(Level l, Player p, InteractionHand hand) {
        if (l.isClientSide()) {
            screen.run();
        }
        return InteractionResult.SUCCESS;
    }

    public void appendHoverText(ItemStack s, TooltipContext ctx, net.minecraft.world.item.component.TooltipDisplay shown, Consumer<Component> out, TooltipFlag f) {
        out.accept(T.of("Click: the whole mod explained, in English and in French").withStyle(ChatFormatting.GRAY));
    }
}
