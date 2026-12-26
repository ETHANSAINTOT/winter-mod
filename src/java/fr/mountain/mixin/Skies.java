package fr.mountain.mixin;

import fr.mountain.Mountain;
import net.minecraft.server.level.ServerLevel;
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
}
