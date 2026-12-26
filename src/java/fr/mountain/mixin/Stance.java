package fr.mountain.mixin;

import fr.mountain.*;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Body positions on every mount, on the rope and in the slides. */
@Mixin(PlayerModel.class)
abstract class Stance {
    private static void limb(ModelPart m, float x, float y, float z) {
        m.xRot = x;
        m.yRot = y;
        m.zRot = z;
    }

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void mountainPose(AvatarRenderState state, CallbackInfo ci) {
        Player p = state.getRenderData(Glide.WHO);
        if (p == null) {
            return;
        }
        var m = (PlayerModel) (Object) this;
        float age = state.ageInTicks;
        if (p.getVehicle() instanceof Ride r) {
            String gear = r.gear();
            boolean air = r.flag(Ride.AIR), tuck = r.flag(Ride.TUCK), grab = r.flag(Ride.GRAB), down = r.flag(Ride.DOWN);
            m.body.yRot = 0;
            if (r.lying(p)) {
                limb(m.rightArm, -.35f, -.5f, 0);
                limb(m.leftArm, -.35f, .5f, 0);
                limb(m.rightLeg, 0, 0, .04f);
                limb(m.leftLeg, 0, 0, -.04f);
                m.head.xRot = 0;
                m.head.yRot = 0;
            } else if (r.bike()) {
                // Standing on level pedals, bent over the handlebar.
                m.body.xRot = .42f;
                limb(m.rightArm, -1.25f, -.12f, .12f);
                limb(m.leftArm, -1.25f, .12f, -.12f);
                limb(m.rightLeg, -1.0f, .1f, .05f);
                limb(m.leftLeg, -.55f, -.1f, -.05f);
                m.rightLeg.z = m.leftLeg.z = 4;
            } else if (r.machine()) {
                boolean pilot = r.getPassengers().indexOf(p) == 0;
                limb(m.rightArm, -1.05f, pilot ? -.12f : .2f, 0);
                limb(m.leftArm, -1.05f, pilot ? .12f : -.2f, 0);
            } else {
                switch (gear) {
                    case "raft" -> {
                        float s = (float) Math.sin(age * .28) * .5f;
                        boolean left = r.getPassengers().indexOf(p) % 2 == 0;
                        limb(m.rightArm, -1.1f + s, left ? -.5f : .1f, 0);
                        limb(m.leftArm, -1.1f + s, left ? -.1f : .5f, 0);
                        m.body.xRot = .15f + s * .2f;
                    }
                    case "sled", "coaster_sled" -> {
                        limb(m.rightArm, -.8f, -.2f, 0);
                        limb(m.leftArm, -.8f, .2f, 0);
                        limb(m.rightLeg, -1.5f, .12f, 0);
                        limb(m.leftLeg, -1.5f, -.12f, 0);
                    }
                    case "paraglider", "wingsuit" -> {
                        if (r.flag(Ride.CANOPY)) {
                            limb(m.rightArm, -2.75f, 0, -.32f);
                            limb(m.leftArm, -2.75f, 0, .32f);
                            boolean seated = gear.equals("paraglider");
                            limb(m.rightLeg, seated ? -1.35f : -.15f, .08f, .06f);
                            limb(m.leftLeg, seated ? -1.35f : -.15f, -.08f, -.06f);
                        } else if (r.flag(Ride.SUIT)) {
                            limb(m.rightArm, 0, 0, 1.15f);
                            limb(m.leftArm, 0, 0, -1.15f);
                            limb(m.rightLeg, 0, 0, .26f);
                            limb(m.leftLeg, 0, 0, -.26f);
                            m.body.xRot = 0;
                            m.head.xRot = -1.2f;
                        } else {
                            // Running or standing with the pack on.
                            float w = (float) Math.cos(age * .6) * (float) Math.min(1, Math.hypot(r.getX() - r.xo, r.getZ() - r.zo) * 4);
                            limb(m.rightLeg, w, 0, 0);
                            limb(m.leftLeg, -w, 0, 0);
                            limb(m.rightArm, -w * .6f, 0, .1f);
                            limb(m.leftArm, w * .6f, 0, -.1f);
                        }
                    }
                    default -> {
                        boolean board = gear.endsWith("board");
                        if (down) {
                            limb(m.rightArm, -2.4f, 0, .9f);
                            limb(m.leftArm, -1.9f, 0, -1.2f);
                            limb(m.rightLeg, -.6f, 0, .3f);
                            limb(m.leftLeg, .4f, 0, -.3f);
                        } else if (board) {
                            m.head.yRot = Math.max(-1.45f, Math.min(1.45f, m.head.yRot - 1.2f));
                            float bend = tuck ? .55f : .22f;
                            limb(m.rightLeg, -bend * .5f, 0, .24f);
                            limb(m.leftLeg, -bend * .5f, 0, -.24f);
                            limb(m.rightArm, -.2f, 0, 1.0f);
                            limb(m.leftArm, -.2f, 0, -1.0f);
                            if (grab) {
                                limb(m.rightArm, -.35f, 0, .12f);
                                limb(m.rightLeg, -.9f, 0, .25f);
                                limb(m.leftLeg, -.9f, 0, -.25f);
                            }
                        } else if (gear.equals("jump_skis") && air) {
                            m.body.xRot = .55f;
                            limb(m.rightArm, .5f, 0, .14f);
                            limb(m.leftArm, .5f, 0, -.14f);
                            limb(m.rightLeg, .2f, 0, 0);
                            limb(m.leftLeg, .2f, 0, 0);
                        } else if (tuck) {
                            // Egg position: chest on the knees, fists ahead.
                            m.body.xRot = .75f;
                            limb(m.rightArm, -1.3f, -.3f, 0);
                            limb(m.leftArm, -1.3f, .3f, 0);
                            limb(m.rightLeg, -.35f, 0, .03f);
                            limb(m.leftLeg, -.35f, 0, -.03f);
                            m.rightLeg.z = m.leftLeg.z = 5;
                            m.head.y = 2;
                            m.body.y = 1.5f;
                            m.rightArm.y = m.leftArm.y = 4;
                        } else if (gear.equals("nordic_skis") || gear.equals("touring_skis")) {
                            float s = (float) Math.sin(age * .45) * (float) Math.min(1, Math.hypot(r.getX() - r.xo, r.getZ() - r.zo) * 5);
                            limb(m.rightArm, -.4f + s * .9f, 0, .12f);
                            limb(m.leftArm, -.4f - s * .9f, 0, -.12f);
                            limb(m.rightLeg, -s * .4f, 0, .03f);
                            limb(m.leftLeg, s * .4f, 0, -.03f);
                        } else {
                            m.body.xRot = .2f;
                            limb(m.rightArm, -.62f, 0, .34f);
                            limb(m.leftArm, -.62f, 0, -.34f);
                            limb(m.rightLeg, -.12f, 0, .03f);
                            limb(m.leftLeg, -.12f, 0, -.03f);
                            if (grab) {
                                limb(m.rightArm, -.3f, 0, .05f);
                                limb(m.rightLeg, -.8f, 0, .05f);
                                limb(m.leftLeg, -.8f, 0, -.05f);
                            }
                        }
                    }
                }
            }
        } else if (p.getVehicle() instanceof RopeParty c) {
            if (c.mode() == 1) {
                limb(m.rightArm, -2.3f, -.2f, 0);
                limb(m.leftArm, -.4f, .1f, 0);
                limb(m.rightLeg, -1.2f, .1f, .08f);
                limb(m.leftLeg, -1.0f, -.1f, -.08f);
            } else {
                float s = (float) Math.sin(c.getY() * 2.2) * .55f;
                limb(m.rightArm, -2.75f + s * .5f, 0, .18f);
                limb(m.leftArm, -2.75f - s * .5f, 0, -.18f);
                limb(m.rightLeg, -.75f - s, .3f, .12f);
                limb(m.leftLeg, -.75f + s, -.3f, -.12f);
            }
        } else if (p.getVehicle() instanceof LiftVehicle c && c.towing()) {
            // Leaning back a little against the button, both hands on the pole.
            m.body.xRot = -.08f;
            limb(m.rightArm, -1.15f, -.35f, 0);
            limb(m.leftArm, -1.35f, .35f, 0);
            limb(m.rightLeg, -.12f, 0, .04f);
            limb(m.leftLeg, -.12f, 0, -.04f);
        } else if (p.getVehicle() instanceof LiftVehicle c && c.standing()) {
            limb(m.rightLeg, 0, 0, .03f);
            limb(m.leftLeg, 0, 0, -.03f);
            limb(m.rightArm, 0, 0, .05f);
            limb(m.leftArm, -2.5f, 0, .1f);
        } else if (!p.isPassenger() && Mountain.sliding(p)) {
            limb(m.rightLeg, -1.5f, .1f, 0);
            limb(m.leftLeg, -1.5f, -.1f, 0);
            limb(m.rightArm, -2.6f, 0, .4f);
            limb(m.leftArm, -2.6f, 0, -.4f);
        }
    }
}
