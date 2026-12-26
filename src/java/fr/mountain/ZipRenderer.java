package fr.mountain;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Cables of the zip lines, drawn as far as the eye goes. */
final class ZipRenderer {
    private static final double THICK = .05;

    private ZipRenderer() {
    }

    static void draw(Glide.View c) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Mountain.WORLD || Terrain.seed == 0) {
            return;
        }
        Vec3 eye = c.eye();
        Resort d = Lattice.at(Terrain.seed, (int) eye.x, (int) eye.z);
        if (d == null || !d.isReady() || d.zips.isEmpty()) {
            return;
        }
        double reach = Math.min(320, mc.options.getEffectiveRenderDistance() * 16);
        PoseStack pose = c.pose();
        pose.pushPose();
        pose.translate(-eye.x, -eye.y, -eye.z);
        Matrix4f m = pose.last().pose();
        VertexConsumer out = c.buffers().getBuffer(RenderTypes.leash());
        for (Zipline k : d.zips) {
            strip(k, mc, out, m, eye, reach, true);
            strip(k, mc, out, m, eye, reach, false);
        }
        pose.popPose();
    }

    private static void strip(Zipline k, Minecraft mc, VertexConsumer out, Matrix4f m, Vec3 eye, double reach, boolean flat) {
        double dx = k.x[k.x.length - 1] - k.x[0], dz = k.z[k.z.length - 1] - k.z[0], h = Math.hypot(dx, dz), ax = flat ? -dz / h * THICK : 0,
            ay = flat ? 0 : THICK, az = flat ? dx / h * THICK : 0;
        boolean drawing = false;
        double[] last = null;
        int light = 0;
        for (int i = 0; i < k.x.length; i += 2) {
            if (Math.abs(k.x[i] - eye.x) > reach || Math.abs(k.z[i] - eye.z) > reach) {
                if (drawing) {
                    point(out, m, last[0], last[1], last[2], light);
                    drawing = false;
                }
                continue;
            }
            if (!drawing || i % 16 == 0) {
                light = LightCoordsUtil.getLightCoords(mc.level, BlockPos.containing(k.x[i], k.y[i] + 1, k.z[i]));
            }
            if (!drawing) {
                point(out, m, k.x[i] - ax, k.y[i] - ay, k.z[i] - az, light);
                drawing = true;
            }
            point(out, m, k.x[i] - ax, k.y[i] - ay, k.z[i] - az, light);
            last = new double[] {k.x[i] + ax, k.y[i] + ay, k.z[i] + az};
            point(out, m, last[0], last[1], last[2], light);
        }
        if (drawing) {
            point(out, m, last[0], last[1], last[2], light);
        }
    }

    private static void point(VertexConsumer out, Matrix4f m, double x, double y, double z, int light) {
        out.addVertex(m, (float) x, (float) y, (float) z).setColor(.2f, .21f, .24f, 1f).setLight(light);
    }
}
