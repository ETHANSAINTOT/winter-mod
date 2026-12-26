package fr.mountain.mixin;

import fr.mountain.Ride;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.PowderSnowBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PowderSnowBlock.class)
abstract class Powder {
    @Inject(method = "canEntityWalkOnPowderSnow", at = @At("HEAD"), cancellable = true)
    private static void mountainFloat(Entity e, CallbackInfoReturnable<Boolean> result) {
        if (e instanceof Ride || e.getVehicle() instanceof Ride) {
            result.setReturnValue(true);
        }
    }
}
