package fr.mountain.mixin;

import fr.mountain.LiftVehicle;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The doors of a cabin stay shut between two stations: sneaking there does not throw anybody out. */
@Mixin(Player.class)
public abstract class Seated {
    @Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
    private void mountain$stay(CallbackInfoReturnable<Boolean> back) {
        if (((Player) (Object) this).getVehicle() instanceof LiftVehicle v && !v.mayLeave()) {
            back.setReturnValue(false);
        }
    }
}
