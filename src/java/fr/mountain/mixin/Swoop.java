package fr.mountain.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.mountain.*;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Riders lean, spin and flip with their mount; climbers lean back on the rope. */
@Mixin(AvatarRenderer.class)
abstract class Swoop {
    @Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V", at = @At("TAIL"))
    private void mountainSwoop(AvatarRenderState s, PoseStack pose, float yaw, float scale, CallbackInfo ci) {
        Player p = s.getRenderData(Glide.WHO);
        if (p == null) {
            return;
        }
        if (p.getVehicle() instanceof Ride r) {
            Drawing.rider(pose, r, p, s.getRenderDataOrDefault(Glide.PART, 1f));
        } else if (p.getVehicle() instanceof RopeParty c && c.mode() == 1) {
            pose.translate(0, .35, 0);
            pose.rotateDegrees(Axis.XP, 42);
        } else if (!p.isPassenger() && Mountain.sliding(p)) {
            pose.translate(0, -.55, 0);
            pose.rotateDegrees(Axis.XP, 22);
        }
    }
}
