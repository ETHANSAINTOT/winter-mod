package fr.mountain.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import fr.mountain.Mountain;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The game has one weather for a whole world; here it rains in one valley and not in the next. */
@Mixin(Level.class)
abstract class Showers {
    @Inject(method = "getRainLevel", at = @At("HEAD"), cancellable = true)
    private void mountainRain(float part, CallbackInfoReturnable<Float> result) {
        float r = Mountain.shown((Level) (Object) this, false, part);
        if (r >= 0) {
            result.setReturnValue(r);
        }
    }

    @Inject(method = "getThunderLevel", at = @At("HEAD"), cancellable = true)
    private void mountainThunder(float part, CallbackInfoReturnable<Float> result) {
        float r = Mountain.shown((Level) (Object) this, true, part);
        if (r >= 0) {
            result.setReturnValue(r);
        }
    }

    @ModifyExpressionValue(method = "precipitationAt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;isRaining()Z"))
    private boolean mountainRainsAt(boolean usual, BlockPos pos) {
        return Mountain.rains((Level) (Object) this, pos.getX(), pos.getZ(), usual);
    }
}
