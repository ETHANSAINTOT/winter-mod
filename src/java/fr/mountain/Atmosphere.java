package fr.mountain;

import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.level.material.FogType;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** The weather as one sees it: fog banks, the sea of clouds below the summits, snow driven by the wind. */
public final class Atmosphere {
    private static float fog, sea;
    private static double top;

    private Atmosphere() {
    }

    /** Distance at which everything is lost in the fog, or 0 in clear air. */
    public static float sight() {
        return fog < .03f ? 0 : Weather.sight(fog);
    }

    /** Share of grey in the colour of the horizon. */
    static float grey() {
        return fog;
    }

    static void tick(Minecraft mc) {
        if (mc.level == null || !mc.gameRenderer.mainCamera().isInitialized() || !Settings.client.fog || !Zones.zoned(mc.level)) {
            fog = sea = 0;
            return;
        }
        Vec3 eye = mc.gameRenderer.mainCamera().position();
        fog += ((float) Weather.fog(mc.level, eye.x, eye.y, eye.z) - fog) * .04f;
        double want = Weather.cloudTop(mc.level, eye.x, eye.z);
        top = Math.abs(want - top) > 60 ? want : top + (want - top) * .02;
        sea += ((float) Weather.at(mc.level, eye.x, eye.z).sea() - sea) * .03f;
        if (Settings.client.windParticles && !mc.isPaused()) {
            drift(mc, eye);
        }
    }

    /** Snow lifted from the ridges and thrown across the view. */
    private static void drift(Minecraft mc, Vec3 eye) {
        double wind = Weather.wind(mc.level, eye);
        if (wind < 42 || eye.y < 900 && mc.level.dimension() == Mountain.WORLD || mc.level.getBiome(net.minecraft.core.BlockPos.containing(eye)).value().getBaseTemperature() > .3) {
            return;
        }
        double a = Weather.heading(mc.level, eye.x, eye.z), v = Units.pace(wind);
        int n = (int) ((wind - 34) * .35 * Settings.client.spray());
        RandomSource r = mc.level.getRandom();
        for (int k = 0; k < n; k++) {
            double x = eye.x - Math.cos(a) * 9 + r.nextGaussian() * 9, z = eye.z - Math.sin(a) * 9 + r.nextGaussian() * 9, y = eye.y + r.nextGaussian() * 4;
            mc.level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, Math.cos(a) * v, -.03 + r.nextGaussian() * .03, Math.sin(a) * v);
        }
    }

    /** Local fog, sea of clouds and blowing snow bring the horizon closer. */
    static void fog(ViewportEvent.RenderFog e) {
        float sight = sight();
        if (sight <= 0 || e.getType() != FogType.NONE) {
            return;
        }
        FogData d = e.getFogData();
        d.environmentalStart = Math.min(d.environmentalStart, sight * .08f);
        d.environmentalEnd = Math.min(d.environmentalEnd, sight);
        d.skyEnd = Math.min(d.skyEnd, sight * .7f);
        d.cloudEnd = Math.min(d.cloudEnd, sight);
    }

    static void colour(ViewportEvent.ComputeFogColor e) {
        if (fog <= 0 || e.getCamera().getFogType() != FogType.NONE) {
            return;
        }
        // Grey of the bank, as bright as the horizon it hides.
        float k = fog * .85f, bright = Math.max(e.getRed(), Math.max(e.getGreen(), e.getBlue()));
        e.setRed(e.getRed() + (.86f * bright - e.getRed()) * k);
        e.setGreen(e.getGreen() + (.89f * bright - e.getGreen()) * k);
        e.setBlue(e.getBlue() + (.93f * bright - e.getBlue()) * k);
    }

    /** The cloud layer seen from above: a rolling white sheet from which the summits stand out. */
    static void clouds(Glide.View ctx) {
        var mc = Minecraft.getInstance();
        if (sea < .02f || mc.level == null || !Settings.client.seaOfClouds) {
            return;
        }
        Vec3 eye = ctx.eye();
        if (eye.y < top - 2) {
            return;
        }
        int step = Settings.client.modest ? 64 : 32, reach = 768;
        double time = mc.level.getGameTime() * .02;
        float day = Math.max(.08f, 1 - mc.level.getSkyDarken() / 11f);
        PoseStack pose = ctx.pose();
        pose.pushPose();
        pose.translate(-eye.x, -eye.y, -eye.z);
        Matrix4f m = pose.last().pose();
        int cx = Math.floorDiv((int) eye.x, step) * step, cz = Math.floorDiv((int) eye.z, step) * step;
        VertexConsumer b = ctx.buffers().getBuffer(RenderTypes.debugQuads());
        for (int layer = 3; layer >= 0; layer--) {
            float light = day * (1 - layer * .045f);
            for (int x = cx - reach; x < cx + reach; x += step) {
                for (int z = cz - reach; z < cz + reach; z += step) {
                    corner(b, m, x, z, layer, time, light, eye, reach);
                    corner(b, m, x, z + step, layer, time, light, eye, reach);
                    corner(b, m, x + step, z + step, layer, time, light, eye, reach);
                    corner(b, m, x + step, z, layer, time, light, eye, reach);
                }
            }
        }
        pose.popPose();
    }

    private static void corner(VertexConsumer b, Matrix4f m, double x, double z, int layer, double time, float light, Vec3 eye, int reach) {
        double y = top - 3 - layer * 5 + 7 * Alps.noise(9021 + layer, x + time, z, 90) + 3 * Alps.noise(9027 + layer, x, z + time, 37);
        double far = Math.hypot(x - eye.x, z - eye.z) / reach;
        float alpha = (float) (sea * .62 * Alps.clamp((1 - far) * 4));
        b.addVertex(m, (float) x, (float) y, (float) z).setColor(light * .97f, light * .98f, Math.min(1, light), alpha);
    }
}
