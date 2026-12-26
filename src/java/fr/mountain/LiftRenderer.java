package fr.mountain;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import fr.mountain.Drawing.Draw;
import fr.mountain.LiftTrack.Head;
import fr.mountain.LiftTrack.Role;
import fr.mountain.LiftTrack.Spot;

/** Lifts on the client: cables, wheels, and every vehicle turning on them, ridden or not. */
final class LiftRenderer {
    /** Distance under which the numbers painted on the vehicles are written. */
    private static final int NUMBERS = 22;

    private record Seated(BlockPos line, int fleet, int index) {
    }

    private static final Set<Resort> ASKED = ConcurrentHashMap.newKeySet();
    private static final Set<Seated> RIDDEN = new HashSet<>();
    /** Snow lying on the vehicles of each lift, 0 to 1. */
    private static final Map<BlockPos, Float> SNOW = new HashMap<>();
    private static long last = -1;

    private LiftRenderer() {
    }

    static void forget() {
        ASKED.clear();
        SNOW.clear();
        RIDDEN.clear();
        Ropeway.forget();
    }

    /** Game time at the moved two ticks of the entities: the vehicles are drawn between the two, in step with their riders. */
    private static long before, moved;

    /** Before the entities of the client move. */
    static void tick(Level l) {
        before = moved;
        moved = l.getGameTime();
        if (Math.abs(moved - before) > 40) {
            before = moved - 1;
        }
    }

    private static double clock(double part) {
        return before + (moved - before) * part;
    }

    static void draw(Glide.View ctx) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Vec3 eye = ctx.eye();
        double reach = Math.min(Settings.client.modest ? 260 : 400, mc.options.getEffectiveRenderDistance() * 16 + 24);
        List<Ropeway> lines = new ArrayList<>(LiftNetwork.client.around(eye.x, eye.z, reach));
        if (mc.level.dimension() == Mountain.WORLD && Terrain.seed != 0) {
            Resort d = Lattice.at(Terrain.seed, (int) eye.x, (int) eye.z);
            if (d != null && !d.isReady()) {
                // The layout takes a moment: let a worker do it.
                if (ASKED.add(d)) {
                    CompletableFuture.runAsync(d::ready);
                }
            } else if (d != null) {
                for (var l : d.lifts) {
                    Ropeway r = Ropeway.of(d, l);
                    if (LiftNetwork.client.get(r.id) == null && r.near(eye.x, eye.z, reach)) {
                        lines.add(r);
                    }
                }
            }
        }
        double now = clock(ctx.part());
        observe(mc, lines);
        PoseStack pose = ctx.pose();
        pose.pushPose();
        pose.translate(-eye.x, -eye.y, -eye.z);
        for (Ropeway r : lines) {
            new Pass(r, pose, ctx.buffers(), eye, reach, now, ctx.frustum()).all();
        }
        preview(mc, pose, ctx.buffers());
        pose.popPose();
    }

    /** Once a tick: which vehicles carry somebody, and how much snow has settled. */
    private static void observe(Minecraft mc, List<Ropeway> lines) {
        long now = mc.level.getGameTime();
        if (now == last) {
            return;
        }
        float dt = last < 0 || now < last ? 1 : Math.min(200, now - last);
        last = now;
        RIDDEN.clear();
        for (Entity e : mc.level.entitiesForRendering()) {
            Ropeway w = e instanceof LiftVehicle v && v.isVehicle() ? v.line() : null;
            if (w != null) {
                RIDDEN.add(new Seated(w.id, w.fleet, ((LiftVehicle) e).index()));
            }
        }
        for (Ropeway r : lines) {
            boolean falling = mc.level.isRaining() && r.track.maxY > 60 && mc.level.dimension() == Mountain.WORLD;
            float most = r.moving(now) ? .35f : 1, had = SNOW.getOrDefault(r.id, 0f);
            SNOW.put(r.id, Math.clamp(falling ? Math.max(had, Math.min(most, had + dt / 2400)) : had - dt / 4000, 0, 1));
        }
    }

    private static int light(Level l, double x, double y, double z) {
        return LightCoordsUtil.getLightCoords(l, BlockPos.containing(x, y, z));
    }

    /** Everything drawn for one lift in one frame. */
    private record Pass(Ropeway r, PoseStack pose, Paint buffers, Vec3 eye, double reach, double now, Frustum frustum) {
        /** Distance under which wheels, rails and vehicles are drawn whole. */
        private static int detail() {
            return Settings.client.detail();
        }

        void all() {
            switch (r.kind.rope) {
                case MONO -> rope(0, 0, .045);
                case DOUBLE -> {
                    rope(r.width() * .52, 0, .045);
                    rope(-r.width() * .52, 0, .045);
                }
                case TWO -> {
                    double apart = r.kind == LiftKind.CABLE_CAR ? .3 : 0;
                    rope(apart, .02, .06);
                    if (apart > 0) {
                        rope(-apart, .02, .06);
                    }
                    rope(0, -.34, .035);
                }
                case THREE -> {
                    rope(.42, .02, .06);
                    rope(-.42, .02, .06);
                    rope(0, -.34, .035);
                }
                case RAIL -> rails();
                case BELT -> belt();
            }
            machines();
            if (r.former != null) {
                fleet(r.former, true);
            }
            fleet(r, false);
        }

        // ---- Cables ----------------------------------------------------------------------
        /** One rope beside the middle of the track: two crossed ribbons read as a round cable from every side. */
        private void rope(double beside, double above, double w) {
            LiftTrack k = r.track;
            VertexConsumer out = buffers.getBuffer(RenderTypes.leash());
            Matrix4f m = pose.last().pose();
            for (int face = 0; face < 2; face++) {
                boolean drawing = false;
                double lx = 0, ly = 0, lz = 0;
                for (int i = 0; i < k.x.length; i++) {
                    boolean cut = i == k.cut;
                    if (drawing && (cut || Math.abs(k.x[i] - eye.x) > reach || Math.abs(k.z[i] - eye.z) > reach)) {
                        point(out, m, lx, ly, lz);
                        drawing = false;
                    }
                    if (Math.abs(k.x[i] - eye.x) > reach || Math.abs(k.z[i] - eye.z) > reach) {
                        continue;
                    }
                    int a = cut ? i : Math.max(0, i - 1), b = i + 1 == k.cut ? i : Math.min(k.x.length - 1, i + 1);
                    double dx = k.x[b] - k.x[a], dz = k.z[b] - k.z[a], h = Math.max(1e-6, Math.hypot(dx, dz)), nx = -dz / h, nz = dx / h;
                    double ax = face == 0 ? nx * w : 0, ay = face == 0 ? 0 : w, az = face == 0 ? nz * w : 0;
                    double x = k.x[i] + nx * beside, y = k.y[i] + above, z = k.z[i] + nz * beside;
                    if (!drawing) {
                        point(out, m, x - ax, y - ay, z - az);
                        drawing = true;
                    }
                    point(out, m, x - ax, y - ay, z - az);
                    lx = x + ax;
                    ly = y + ay;
                    lz = z + az;
                    point(out, m, lx, ly, lz);
                }
                if (drawing) {
                    point(out, m, lx, ly, lz);
                }
            }
        }

        private static void point(VertexConsumer out, Matrix4f m, double x, double y, double z) {
            out.addVertex(m, (float) x, (float) y, (float) z).setColor(.12f, .12f, .13f, 1f).setLight(LightCoordsUtil.FULL_BRIGHT);
        }

        /** Runs something at regular intervals along the track, close to the eye only. */
        private void along(double step, double near, double phase, java.util.function.BiConsumer<Spot, Draw> what) {
            var mc = Minecraft.getInstance();
            for (double q = LiftTrack.mod(phase, step); q < r.track.length; q += step) {
                Spot s = r.track.at(q);
                if (Math.abs(s.x() - eye.x) > near || Math.abs(s.z() - eye.z) > near || Math.abs(s.y() - eye.y) > near) {
                    q += step * Math.floor(Math.max(0, s.flat(eye.x, eye.z) - near * 1.5) / step);
                    continue;
                }
                pose.pushPose();
                pose.translate(s.x(), s.y(), s.z());
                pose.rotateDegrees(Axis.YP, (float) -s.yaw());
                pose.rotate(Axis.XP, (float) -Math.atan(s.slope()));
                what.accept(s, new Draw(pose, buffers, light(mc.level, s.x(), s.y() + 1, s.z())));
                pose.popPose();
            }
        }

        private void rails() {
            boolean rack = r.kind == LiftKind.RACK_RAILWAY;
            along(1.5, detail(), 0, (s, d) -> {
                double length = 1.52 * Math.sqrt(1 + s.slope() * s.slope());
                for (int i = -1; i <= 1; i += 2) {
                    d.box(Blocks.IRON_BLOCK, i * .8, .02, .75, .1, .14, length);
                }
                d.box(rack ? Blocks.DARK_OAK_PLANKS : Blocks.CONCRETE.lightGray(), 0, -.1, 0, 2.1, .12, .3);
                if (rack) {
                    d.box(Blocks.CONCRETE.gray(), 0, .02, .75, .14, .12, length);
                    d.box(Blocks.IRON_BLOCK, 0, .1, .2, .1, .08, .12);
                    d.box(Blocks.IRON_BLOCK, 0, .1, .7, .1, .08, .12);
                } else {
                    d.box(Blocks.CONCRETE.black(), 0, -.02, .75, .05, .05, length);
                }
            });
            if (!rack) {
                // The track of a funicular lies on a beam, carried by pillars where the ground falls away.
                along(1.5, detail(), 0, (s, d) -> d.box(Blocks.CONCRETE.lightGray(), 0, -.52, .75, 1.5, .6, 1.52 * Math.sqrt(1 + s.slope() * s.slope())));
            }
        }

        private void belt() {
            double run = r.track.distance(LiftTrack.mod(r.clock.at(now), r.track.period));
            along(1.02, detail(), 0, (s, d) -> {
                double length = 1.04 * Math.sqrt(1 + s.slope() * s.slope());
                d.box(Blocks.CONCRETE.black(), 0, .02, 0, 1, .06, length);
                for (int i = -1; i <= 1; i += 2) {
                    d.box(LiftModels.PAINT[r.color], i * .6, .03, 0, .18, .12, length);
                }
            });
            along(.8, Math.min(28, detail()), run, (s, d) -> d.box(Blocks.CONCRETE.gray(), 0, .055, 0, .96, .03, .08));
            if (r.cover) {
                along(2, detail(), 1, (s, d) -> {
                    for (int i = -1; i <= 1; i += 2) {
                        d.box(LiftModels.GLASS[11], i * 1.25, 1.1, 0, .06, 2, 2);
                        d.tilt(LiftModels.GLASS[11], i * .7, 2.36, 0, 1.3, .06, 2, 0, 0, i * 28);
                        d.box(Blocks.CONCRETE.lightGray(), i * 1.25, 1.1, 1, .1, 2.1, .1);
                    }
                    d.box(Blocks.CONCRETE.lightGray(), 0, 2.68, 1, .3, .1, .1);
                });
            }
        }

        // ---- Machines --------------------------------------------------------------------
        /** Angle of a wheel of a given radius over which the cable runs. */
        private double spin(double radius) {
            double pace = r.kind.motion == LiftKind.Motion.FIXED ? r.kind.speed : r.kind.speed * .8;
            return r.clock.at(now) * pace / radius % (Math.PI * 2);
        }

        private void machines() {
            var mc = Minecraft.getInstance();
            int n = r.heads.length;
            for (int k = 0; k < n; k++) {
                Head h = r.heads[k];
                double away = eye.distanceToSqr(h.x(), h.y(), h.z());
                if (away > 150 * 150 || r.kind.ground()) {
                    continue;
                }
                Head a = r.heads[Math.max(0, k - 1)], b = r.heads[Math.min(n - 1, k + 1)];
                double yaw = Math.atan2(b.x() - a.x(), b.z() - a.z());
                Draw d = new Draw(pose, buffers, light(mc.level, h.x() + 1.5, h.y() - 1, h.z() + .5));
                pose.pushPose();
                pose.translate(h.x(), h.y(), h.z());
                if (h.role() == Role.END) {
                    wheel(d);
                }
                pose.rotate(Axis.YP, (float) yaw);
                if (h.role() == Role.STATION) {
                    guides(d);
                } else if (h.role() != Role.END) {
                    arm(d, h.role() == Role.COMPRESSION, away < detail() * detail());
                }
                pose.popPose();
            }
            if (r.kind.motion == LiftKind.Motion.DETACHABLE || r.kind.motion == LiftKind.Motion.PULSED) {
                launchers();
            }
        }

        private void wheel(Draw d) {
            double rim = r.gauge - .12;
            boolean jig = !r.kind.loop();
            double turn = jig ? r.track.distance(Math.min(r.track.period, 0)) : spin(r.gauge);
            pose.pushPose();
            pose.rotate(Axis.YP, (float) turn);
            for (int q = 0; q < 16; q++) {
                double a = q * Math.PI / 8;
                d.tilt(q % 4 == 0 ? Blocks.CONCRETE.red() : Blocks.CONCRETE.yellow(), rim * Math.cos(a), 0, rim * Math.sin(a), .2, .26, rim * .41, 0, -Math.toDegrees(a), 0);
            }
            for (int q = 0; q < 4; q++) {
                d.tilt(Blocks.CONCRETE.gray(), 0, 0, 0, rim * 2, .12, .18, 0, q * 45, 0);
            }
            d.box(Blocks.IRON_BLOCK, 0, .1, 0, .7, .5, .7);
            pose.popPose();
        }

        /** Half-way station: a beam and two pairs of guide wheels, one for each side. */
        private void guides(Draw d) {
            d.box(Blocks.CONCRETE.gray(), 0, .5, 0, r.gauge * 2 + .6, .3, .4);
            for (int s = -1; s <= 1; s += 2) {
                for (int e = -1; e <= 1; e += 2) {
                    pose.pushPose();
                    pose.translate(s * r.gauge, .12, e * 1.4);
                    pose.rotate(Axis.YP, (float) (spin(.4) * s));
                    d.box(Blocks.CONCRETE.yellow(), 0, 0, 0, .8, .12, .2);
                    d.box(Blocks.CONCRETE.yellow(), 0, 0, 0, .2, .12, .8);
                    pose.popPose();
                }
            }
        }

        /** Cross-arm of a pylon, with its walkway and its rollers turning under the cable, or over it. */
        private void arm(Draw d, boolean compression, boolean near) {
            double g = r.gauge, side = compression ? .16 : -.14;
            d.box(Blocks.CONCRETE.lightGray(), 0, .62, 0, g * 2 + .5, .26, .3);
            int rollers = compression ? 6 : r.kind.family == LiftKind.Family.TOW ? 2 : 4;
            double half = r.kind.rope == LiftKind.Rope.DOUBLE ? r.width() * .52 : 0;
            for (int s = -1; s <= 1; s += 2) {
                d.box(Blocks.CONCRETE.lightGray(), s * (g + .16), .34, 0, .1, .6, .24);
                if (r.kind.rope == LiftKind.Rope.TWO || r.kind.rope == LiftKind.Rope.THREE) {
                    // Saddles for the track cables.
                    d.box(Blocks.CONCRETE.gray(), s * g, .1, 0, 1.1, .1, 2.6);
                }
                for (int c = half > 0 ? -1 : 0; c <= 1; c += 2) {
                    double x = s * g + c * half;
                    d.box(Blocks.CONCRETE.gray(), x + .16, side + .06, 0, .06, .12, rollers * .46 + .3);
                    if (!near) {
                        d.box(Blocks.CONCRETE.black(), x, side, 0, .1, .2, rollers * .46);
                        continue;
                    }
                    for (int q = 0; q < rollers; q++) {
                        pose.pushPose();
                        pose.translate(x, side, (q - (rollers - 1) / 2.0) * .48);
                        pose.rotate(Axis.XP, (float) (spin(.17) * s));
                        d.box(Blocks.CONCRETE.black(), 0, 0, 0, .12, .3, .16);
                        d.box(Blocks.CONCRETE.black(), 0, 0, 0, .12, .16, .3);
                        d.box(Blocks.IRON_BLOCK, 0, .08, 0, .13, .06, .06);
                        pose.popPose();
                    }
                }
            }
        }

        /** Rail and tyres that slow the vehicles down in the stations and launch them again. */
        private void launchers() {
            var mc = Minecraft.getInstance();
            for (var stop : r.track.stops) {
                Spot at = r.track.at(stop.distance());
                if (at.flat(eye.x, eye.z) > detail()) {
                    continue;
                }
                Head h = r.heads[stop.head()];
                boolean start = h.role() == Role.STATION || stop.up() == (stop.head() == 0), end = h.role() == Role.STATION || !start;
                for (double q = end ? -r.zone : 0; q <= (start ? r.zone : 0); q += 1) {
                    double p = stop.distance() + q;
                    if (p < 0 || p > r.track.length) {
                        continue;
                    }
                    Spot s = r.track.at(p);
                    pose.pushPose();
                    pose.translate(s.x(), s.y(), s.z());
                    pose.rotateDegrees(Axis.YP, (float) -s.yaw());
                    Draw d = new Draw(pose, buffers, light(mc.level, s.x(), s.y() - .5, s.z()));
                    d.box(Blocks.CONCRETE.lightGray(), -.2, .3, 0, .12, .16, 1.02);
                    pose.translate(.16, .32, 0);
                    pose.rotate(Axis.XP, (float) spin(.26));
                    d.box(Blocks.CONCRETE.black(), 0, 0, 0, .14, .5, .28);
                    d.box(Blocks.CONCRETE.black(), 0, 0, 0, .14, .28, .5);
                    d.box(Blocks.CONCRETE.yellow(), 0, 0, 0, .15, .14, .14);
                    pose.popPose();
                }
            }
        }

        // ---- Vehicles --------------------------------------------------------------------
        private void fleet(Ropeway f, boolean leaving) {
            var mc = Minecraft.getInstance();
            if (f.kind.family == LiftKind.Family.BELT) {
                return;
            }
            double far = Math.min(Settings.client.vehicles(), reach), plain = detail() * 1.5;
            long day = Math.floorMod(mc.level.getOverworldClockTime(), 24000L);
            boolean night = Settings.client.nightLights && (day > 12600 && day < 23400 || mc.level.isThundering());
            float snow = Settings.client.snowOnVehicles ? SNOW.getOrDefault(r.id, 0f) : 0;
            for (int i = 0; i < f.count; i++) {
                if (leaving ? !r.formerTravels(i, now) : !f.shown(i, now)) {
                    continue;
                }
                double q = f.distance(i, now);
                Spot s = f.floor(i, q);
                double away = Math.hypot(s.x() - eye.x, s.z() - eye.z), l = f.depth(i), hang = f.hang();
                if (away > far) {
                    continue;
                }
                if (frustum != null && !frustum.isVisible(new AABB(s.x() - l, s.y() - l, s.z() - l, s.x() + l, s.y() + hang + l, s.z() + l))) {
                    continue;
                }
                boolean ridden = RIDDEN.contains(new Seated(f.id, f.fleet, i));
                boolean rail = f.kind.family == LiftKind.Family.RAIL, tow = f.kind.family == LiftKind.Family.TOW;
                Spot low = tow && ridden ? LiftVehicle.resting(mc.level, f, s) : s;
                pose.pushPose();
                pose.translate(s.x(), low.y(), s.z());
                pose.rotateDegrees(Axis.YP, (float) -s.yaw());
                if (away < plain && !rail && !tow && Settings.client.swing) {
                    pose.translate(0, hang, 0);
                    pose.rotateDegrees(Axis.XP, (float) LiftSwing.pitch(f, q, now));
                    pose.rotateDegrees(Axis.ZP, (float) LiftSwing.roll(mc.level, f, i, s, now));
                    pose.translate(0, -hang, 0);
                }
                boolean detached = f.kind.motion == LiftKind.Motion.DETACHABLE;
                double grip = rail ? s.slope() : detached ? Alps.clamp((f.zone - f.track.clear(q)) / 1.2) : 0;
                var look = new LiftModels.Look(f.open(q), grip, snow, night, away < NUMBERS, ridden, i + 1);
                Draw d = new Draw(pose, buffers, light(mc.level, s.x(), s.y() + 1.5, s.z()));
                if (away > plain) {
                    LiftModels.distant(d, f, i, look);
                } else {
                    LiftModels.vehicle(d, f, i, look);
                }
                pose.popPose();
            }
        }
    }

    // ---- The occupied vehicle: only what its riders wear is the entity's business ----------------
    static final class LiftVehicleRenderer extends Drawing.Handmade<LiftVehicle> {
        LiftVehicleRenderer(EntityRendererProvider.Context c) {
            super(c);
        }

        public boolean shouldRender(LiftVehicle r, Frustum f, double x, double y, double z, float t) {
            return r.isVehicle() && r.distanceToSqr(x, y, z) < 90 * 90 && f.isVisible(r.getBoundingBox().inflate(4));
        }

        void draw(LiftVehicle r, float t, PoseStack pose, Paint buffers, int light) {
            Ropeway w = r.line();
            if (w == null) {
                return;
            }
            pose.pushPose();
            pose.rotateDegrees(Axis.YP, -Mth.rotLerp(t, r.yRotO, r.getYRot()));
            for (Entity e : r.getPassengers()) {
                ItemStack skis = r.skis(e);
                if (skis.isEmpty() || !(skis.getItem() instanceof Mountain.Gear g)) {
                    continue;
                }
                Ropeway.Seat s = w.seat(r.index(), Math.min(w.places() - 1, r.seat(e)));
                pose.pushPose();
                pose.translate(-s.right(), s.up(), s.forward());
                if (!r.standing()) {
                    pose.translate(0, .04, .62);
                    pose.rotateDegrees(Axis.XP, 14);
                }
                Drawing.planks(new Draw(pose, buffers, light), g.name, true, false);
                pose.popPose();
            }
            pose.popPose();
        }
    }

    /** The cable being laid, from support to support and on to the block looked at. */
    private static void preview(Minecraft mc, PoseStack pose, Paint buffers) {
        if (mc.player == null) {
            return;
        }
        ItemStack stack = mc.player.getMainHandItem();
        if (!(stack.getItem() instanceof Support.Cable)) {
            return;
        }
        List<BlockPos> line = Support.Cable.line(stack);
        if (line.isEmpty()) {
            return;
        }
        Draw d = new Draw(pose, buffers, LightCoordsUtil.FULL_BRIGHT);
        Vec3 before = null;
        for (BlockPos p : line) {
            Vec3 v = new Vec3(p.getX() + .5, p.getY() + .25, p.getZ() + .5);
            d.box(Blocks.CONCRETE.lime(), v.x, v.y + .9, v.z, .3, .3, .3);
            if (before != null) {
                d.line(Blocks.CONCRETE.lime(), before, v, .09);
            }
            before = v;
        }
        Vec3 to = mc.hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK ? Vec3.atCenterOf(b.getBlockPos()) : mc.player.getEyePosition().add(mc.player.getLookAngle().scale(5));
        Block paint = LiftBuilder.refuse(mc.level, line, BlockPos.containing(to)) == null ? Blocks.CONCRETE.yellow() : Blocks.CONCRETE.red();
        d.line(paint, before, to, .07);
    }
}
