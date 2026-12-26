package fr.mountain.mixin;

import fr.mountain.Mountain;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The game freezes everything a few hundred metres up; in the mountains the snow line of the region decides, for rain, snow and ice alike. */
@Mixin(Biome.class)
abstract class Frost {
    @Inject(method = "getTemperature", at = @At("HEAD"), cancellable = true)
    private void mountainFrost(BlockPos pos, int seaLevel, CallbackInfoReturnable<Float> result) {
        float t = Mountain.frost(pos, seaLevel);
        if (t > -9) {
            result.setReturnValue(t);
        }
    }
}
