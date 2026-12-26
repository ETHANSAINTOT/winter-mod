package fr.mountain.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import fr.mountain.Mountain;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The mountains have a weather of their own, which can be forecast; the other dimensions keep theirs. */
@Mixin(ServerLevel.class)
abstract class Skies {
    @Inject(method = "advanceWeatherCycle", at = @At("HEAD"), cancellable = true)
    private void mountainWeather(CallbackInfo ci) {
        if (Mountain.weather((ServerLevel) (Object) this)) {
            ci.cancel();
        }
    }

    @ModifyExpressionValue(method = "tickPrecipitation", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRaining()Z"))
    private boolean mountainLayers(boolean usual, BlockPos pos) {
        return Mountain.rains((ServerLevel) (Object) this, pos.getX(), pos.getZ(), usual);
    }

    @ModifyExpressionValue(method = "tickThunder", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRaining()Z"))
    private boolean mountainClouds(boolean usual, LevelChunk chunk) {
        return Mountain.rains((ServerLevel) (Object) this, chunk.getPos().getMinBlockX() + 8, chunk.getPos().getMinBlockZ() + 8, usual);
    }

    @ModifyExpressionValue(method = "tickThunder", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isThundering()Z"))
    private boolean mountainStorms(boolean usual, LevelChunk chunk) {
        return Mountain.storms((ServerLevel) (Object) this, chunk.getPos().getMinBlockX() + 8, chunk.getPos().getMinBlockZ() + 8, usual);
    }
}
