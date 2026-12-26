package fr.mountain;

import net.minecraft.util.LightCoordsUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.mountain.Drawing.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Rails of the alpine coasters: two tubes drawn as far as the eye goes, their ties only close by. */
final class CoasterRenderer {
    private static final double GAUGE = .3, TIES = 44;

    private CoasterRenderer() {
    }

    static void draw(Glide.View c) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Mountain.WORLD || Terrain.seed == 0) {
            return;
        }
        Vec3 eye = c.eye();
        Resort d = Lattice.at(Terrain.seed, (int) eye.x, (int) eye.z);
        // Worked out by a worker the first time: never in the middle of a picture.
        Coaster k = d == null || !d.isReady() ? null : d.liftPlans.coasterLater();
        double reach = Math.min(300, mc.options.getEffectiveRenderDistance() * 16);
        if (k == null || Math.hypot(k.site.x() - eye.x, k.site.z() - eye.z) > reach + 300) {
            return;
        }
        PoseStack pose = c.pose();
        pose.pushPose();
        pose.translate(-eye.x, -eye.y, -eye.z);
        VertexConsumer out = c.buffers().getBuffer(RenderTypes.leash());
        for (int side = -1; side <= 1; side += 2) {
            for (int face = 0; face < 2; face++) {
                tube(k, mc, out, pose.last().pose(), eye, reach, side * GAUGE, face == 0);
            }
        }
        for (int i = 0; i < k.x.length - 1; i += 2) {
            if (eye.distanceToSqr(k.x[i], k.y[i], k.z[i]) > TIES * TIES) {
                continue;
            }
            Coaster.Spot s = k.at(i);
            pose.pushPose();
            pose.translate(s.x(), s.y(), s.z());
            pose.rotateDegrees(Axis.YP, (float) -s.yaw());
            pose.rotate(Axis.XP, (float) -Math.atan(s.slope()));
            Draw d2 = new Draw(pose, c.buffers(), LightCoordsUtil.getLightCoords(mc.level, BlockPos.containing(s.x(), s.y() + 1, s.z())));
            d2.box(Blocks.CONCRETE.gray(), 0, -.16, 0, .72, .06, .1);
            d2.box(Blocks.CONCRETE.red(), 0, -.24, .5, .14, .14, 2 * Math.sqrt(1 + s.slope() * s.slope()));
            if (i >= Coaster.FIRST_POST && (i - Coaster.FIRST_POST) % Coaster.POST == 0) {
                // Head of the post, from the last whole block up to the beam.
                d2.box(Blocks.CONCRETE.lightGray(), 0, -.72, 0, .3, 1, .3);
            }
            if (i < k.top) {
                d2.box(Blocks.CONCRETE.black(), 0, -.12, .5, .05, .05, 2.1);
            }
            pose.popPose();
        }
        pose.popPose();
    }

    private static void tube(Coaster k, Minecraft mc, VertexConsumer out, Matrix4f m, Vec3 eye, double reach, double beside, boolean flat) {
        boolean drawing = false;
        double lx = 0, ly = 0, lz = 0;
        int light = 0, last = -9;
        for (int i = 0; i < k.x.length; i++) {
            boolean seen = Math.abs(k.x[i] - eye.x) < reach && Math.abs(k.z[i] - eye.z) < reach;
            if (!seen) {
                if (drawing) {
                    point(out, m, lx, ly, lz, light);
                    drawing = false;
                }
                continue;
            }
            if (i - last > 5) {
                last = i;
                light = LightCoordsUtil.getLightCoords(mc.level, BlockPos.containing(k.x[i], k.y[i] + 1, k.z[i]));
            }
            int a = Math.max(0, i - 1), b = Math.min(k.x.length - 1, i + 1);
            double dx = k.x[b] - k.x[a], dz = k.z[b] - k.z[a], h = Math.max(1e-6, Math.hypot(dx, dz)), nx = -dz / h, nz = dx / h, w = .055;
            double ax = flat ? nx * w : 0, ay = flat ? 0 : w, az = flat ? nz * w : 0;
            double x = k.x[i] + nx * beside, y = k.y[i] - .07, z = k.z[i] + nz * beside;
            if (!drawing) {
                point(out, m, x - ax, y - ay, z - az, light);
                drawing = true;
            }
            point(out, m, x - ax, y - ay, z - az, light);
            lx = x + ax;
            ly = y + ay;
            lz = z + az;
            point(out, m, lx, ly, lz, light);
        }
        if (drawing) {
            point(out, m, lx, ly, lz, light);
        }
    }

    private static void point(VertexConsumer out, Matrix4f m, double x, double y, double z, int light) {
        out.addVertex(m, (float) x, (float) y, (float) z).setColor(.62f, .64f, .68f, 1f).setLight(light);
    }
}
