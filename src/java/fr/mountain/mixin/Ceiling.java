package fr.mountain.mixin;

import fr.mountain.Mountain;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Building stops at 5750, a little above the highest summit; sections can only end on a multiple of 16. */
@Mixin(BlockItem.class)
public class Ceiling {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void mountain$limit(BlockPlaceContext c, CallbackInfoReturnable<InteractionResult> r) {
        if (c.getLevel().dimension() != Mountain.WORLD || c.getClickedPos().getY() < Mountain.LIMIT) {
            return;
        }
        if (c.getPlayer() instanceof ServerPlayer p) {
            p.sendOverlayMessage(Component.translatable("build.tooHigh", Mountain.LIMIT - 1).withStyle(ChatFormatting.RED));
        }
        r.setReturnValue(InteractionResult.FAIL);
    }
}
