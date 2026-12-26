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
                    wheel(d, h);
                }
                pose.rotate(Axis.YP, (float) (k == n - 1 ? yaw + Math.PI : yaw));
                if (h.role() == Role.END) {
                    chassis(d, h);
                } else if (h.role() == Role.STATION) {
                    guides(d);
                } else {
                    arm(d, h.role() == Role.COMPRESSION, away < detail() * detail());
                }
                pose.popPose();
            }
            if (r.kind.motion == LiftKind.Motion.DETACHABLE || r.kind.motion == LiftKind.Motion.PULSED) {
                launchers();
            }
        }

        /** Distance from a point up to the first thing built above it, or down to what stands below; -1 when there is nothing within reach. */
        private static double held(double x, double y, double z, int way, int reach) {
            Level l = Minecraft.getInstance().level;
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            int from = (int) Math.floor(way > 0 ? y + .3 : y - .3);
            for (int k = 0; k < reach; k++) {
                var s = l.getBlockState(p.set(Math.floor(x), from + way * k, Math.floor(z)));
                if (!(s.getBlock() instanceof Support) && !s.getCollisionShape(l, p).isEmpty()) {
                    return way > 0 ? Math.max(0, from + k - y) : Math.max(0, y - from + k - 1);
                }
            }
            return -1;
        }

        /** The great wheel, its shaft between the post below and whatever is built above it. */
        private void wheel(Draw d, Head h) {
            double rim = r.gauge - .12;
            boolean jig = !r.kind.loop();
            double turn = jig ? r.track.distance(Math.min(r.track.period, 0)) : spin(r.gauge);
            double up = held(h.x(), h.y(), h.z(), 1, 12), down = held(h.x(), h.y(), h.z(), -1, up < 0 ? 12 : 3);
            double high = up < 0 ? DECK : up, low = Math.max(0, down);
            d.box(Blocks.CONCRETE.gray(), 0, (high - low) / 2, 0, .5, high + low + .02, .5);
            d.box(Blocks.CONCRETE.lightGray(), 0, .34, 0, 1.3, .16, 1.3);
            pose.pushPose();
            pose.rotate(Axis.YP, (float) turn);
            // One flat ring of twenty-four pieces, each a little longer than its share: no daylight between them.
            int n = rim > 3 ? 24 : 16;
            double piece = 2 * (rim + .14) * Math.tan(Math.PI / n) + .02;
            for (int q = 0; q < n; q++) {
                double a = q * 2 * Math.PI / n;
                d.tilt(q % (n / 4) == 0 ? Blocks.CONCRETE.red() : Blocks.CONCRETE.yellow(), rim * Math.cos(a), 0, rim * Math.sin(a), .28, .3, piece, 0, -Math.toDegrees(a), 0);
            }
            for (int q = 0; q < 4; q++) {
                d.tilt(Blocks.CONCRETE.gray(), 0, 0, 0, rim * 2, .16, .24, 0, q * 45, 0);
            }
            d.box(Blocks.CONCRETE.yellow(), 0, 0, 0, 1.1, .46, 1.1);
            d.tilt(Blocks.CONCRETE.yellow(), 0, 0, 0, 1.1, .45, 1.1, 0, 45, 0);
            pose.popPose();
        }

        /** Height of the frame of a station over the cable, where no building carries it. */
        private static final double DECK = .95;

        /** Frame of an open station: a beam in the axis of the line, from which the rails and the wheel hang. */
        private void chassis(Draw d, Head h) {
            if (held(h.x(), h.y(), h.z(), 1, 12) >= 0) {
                return;
            }
            double front = r.kind.motion == LiftKind.Motion.DETACHABLE || r.kind.motion == LiftKind.Motion.PULSED ? r.zone : r.gauge * .55, back = r.gauge * .55;
            d.box(Blocks.CONCRETE.gray(), 0, DECK, (front - back) / 2, .6, .4, front + back);
            d.box(LiftModels.PAINT[r.color], 0, DECK + .32, 0, 1.5, .34, 1.5);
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

        /** Cross-arm of a pylon, braced from the mast, with its rollers turning under the cable, or over it. */
        private void arm(Draw d, boolean compression, boolean near) {
            Block steel = Blocks.CONCRETE.lightGray();
            boolean tow = r.kind.family == LiftKind.Family.TOW;
            double g = r.gauge, side = compression ? .16 : -.14, half = r.kind.rope == LiftKind.Rope.DOUBLE ? r.width() * .52 : 0, end = g + half + .34;
            // One beam from end to end through the head of the mast, and two struts that carry it.
            d.box(steel, 0, .92, 0, end * 2, .36, .42);
            for (int s = -1; s <= 1; s += 2) {
                double far = Math.min(end - .4, tow ? 1.6 : 2.4);
                d.line(steel, new Vec3(s * .4, .92 - far * .7, 0), new Vec3(s * far, .86, 0), .2);
                if (near && !tow) {
                    // Walkway for those who grease the rollers.
                    d.box(Blocks.CONCRETE.gray(), s * (end / 2 + .2), 1.13, .42, end - .4, .06, .5);
                    d.box(Blocks.CONCRETE.yellow(), s * (end / 2 + .2), 1.95, .64, end - .4, .05, .05);
                    for (int q = 0; q <= 2; q++) {
                        d.box(Blocks.CONCRETE.yellow(), s * (.45 + (end - .5) * q / 2), 1.54, .64, .05, .82, .05);
                    }
                }
            }
            int rollers = compression ? 6 : tow ? 2 : 4;
            boolean track = r.kind.rope == LiftKind.Rope.TWO || r.kind.rope == LiftKind.Rope.THREE;
            for (int s = -1; s <= 1; s += 2) {
                if (track) {
                    // Saddles for the track cables.
                    d.box(Blocks.CONCRETE.gray(), s * g, -.12, 0, r.kind == LiftKind.BI_CABLE ? .3 : 1.1, .12, 2.6);
                }
                for (int c = half > 0 ? -1 : 0; c <= 1; c += 2) {
                    double x = s * g + c * half, under = track ? -.48 : side, out = x + s * .22;
                    // Hanger, on the side away from the mast, then the rocker that holds the rollers.
                    d.box(steel, out, (under + .92) / 2, 0, .14, .92 - under + .16, .34);
                    d.box(Blocks.CONCRETE.gray(), x + s * .13, under, 0, .1, .16, rollers * .48 + .1);
                    if (!near) {
                        d.box(Blocks.CONCRETE.black(), x, under, 0, .14, .26, rollers * .48);
                        continue;
                    }
                    for (int q = 0; q < rollers; q++) {
                        pose.pushPose();
                        pose.translate(x, under, (q - (rollers - 1) / 2.0) * .48);
                        pose.rotate(Axis.XP, (float) (spin(.17) * s));
                        d.box(Blocks.CONCRETE.black(), 0, 0, 0, .16, .34, .2);
                        d.box(Blocks.CONCRETE.black(), 0, 0, 0, .16, .2, .34);
                        d.tilt(Blocks.CONCRETE.black(), 0, 0, 0, .15, .32, .18, 45, 0, 0);
                        d.tilt(Blocks.CONCRETE.black(), 0, 0, 0, .15, .18, .32, 45, 0, 0);
                        d.box(Blocks.IRON_BLOCK, 0, 0, 0, .3, .08, .08);
                        pose.popPose();
                    }
                }
            }
        }

        /** Rail and tyres that slow the vehicles down in the stations, lead them round the wheel and launch them again. */
        private void launchers() {
            var mc = Minecraft.getInstance();
            for (var stop : r.track.stops) {
                Spot at = r.track.at(stop.distance());
                if (at.flat(eye.x, eye.z) > detail()) {
                    continue;
                }
                Head h = r.heads[stop.head()];
                boolean middle = h.role() == Role.STATION, start = middle || stop.up() == (stop.head() == 0), end = middle || !start;
                double from = stop.distance() - (end ? r.zone : 0), to = stop.distance() + (start ? r.zone : 0);
                if (!middle && end) {
                    // Half a turn, from the way in to the way out.
                    to = stop.up() ? r.track.back : r.track.length;
                }
                int n = Math.max(1, (int) Math.round(to - from));
                double step = (to - from) / n;
                for (int q = 0; q < n; q++) {
                    double p = from + (q + .5) * step;
                    if (p < 0 || p > r.track.length) {
                        continue;
                    }
                    Spot s = r.track.at(p);
                    boolean turning = !middle && p > stop.distance() && end;
                    pose.pushPose();
                    pose.translate(s.x(), s.y(), s.z());
                    pose.rotateDegrees(Axis.YP, (float) -s.yaw());
                    Draw d = new Draw(pose, buffers, light(mc.level, s.x(), s.y() - .5, s.z()));
                    d.box(Blocks.CONCRETE.lightGray(), -.2, .36, 0, .16, .2, step * (turning ? 1.12 : 1.01));
                    if (q % 3 == 1) {
                        // Carried by the building where there is one, by the frame of the station elsewhere.
                        double up = held(s.x(), s.y(), s.z(), 1, 12);
                        double top = up < 0 ? DECK : up;
                        d.box(Blocks.CONCRETE.lightGray(), -.2, (top + .36) / 2, 0, .16, Math.max(.1, top - .3), .3);
                        if (up < 0) {
                            d.box(Blocks.CONCRETE.lightGray(), r.gauge / 2 - .12, DECK, 0, r.gauge + .3, .24, .3);
                        }
                    }
                    if (!turning) {
                        d.box(Blocks.CONCRETE.gray(), -.02, .4, 0, .3, .08, .1);
                        pose.translate(.16, .4, 0);
                        pose.rotate(Axis.XP, (float) spin(.26));
                        d.box(Blocks.CONCRETE.black(), 0, 0, 0, .16, .56, .34);
                        d.box(Blocks.CONCRETE.black(), 0, 0, 0, .16, .34, .56);
                        d.box(Blocks.CONCRETE.yellow(), 0, 0, 0, .18, .2, .2);
                    }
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
        if (stack.getItem() instanceof LiftKit.Kit) {
            kit(mc, stack, new Draw(pose, buffers, LightCoordsUtil.FULL_BRIGHT));
            return;
        }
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

    private static final double AIM = 160;

    /** What a kit is about to build: both stations on the ground, the cable between them, green when it can be done. */
    private static void kit(Minecraft mc, ItemStack stack, Draw d) {
        BlockPos start = LiftKit.Kit.start(stack, mc.level);
        var aimed = mc.player.pick(AIM, 1, false);
        BlockPos there = aimed instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK ? b.getBlockPos() : mc.player.blockPosition().below();
        if (mc.level.hasChunk(there.getX() >> 4, there.getZ() >> 4)) {
            there = there.atY(LiftKit.ground(mc.level, there.getX(), there.getZ()));
        }
        var choice = LiftKit.Choice.of(stack);
        Ropeway sample = choice.sample();
        String no = start == null ? null : choice.refuse(start, there);
        Block paint = start != null && no != null ? Blocks.CONCRETE.red() : Blocks.CONCRETE.lime();
        double dx = start == null ? -Math.sin(Math.toRadians(mc.player.getYRot())) : there.getX() - start.getX(), dz = start == null ? Math.cos(Math.toRadians(mc.player.getYRot())) : there.getZ() - start.getZ();
        double up = LiftPlanner.dock(sample.kind, sample.hang()) + 1;
        frame(d, paint, sample, there, -dx, -dz, up);
        if (start != null) {
            frame(d, Blocks.CONCRETE.lightBlue(), sample, start, dx, dz, up);
            Vec3 a = new Vec3(start.getX() + .5, start.getY() + up, start.getZ() + .5), b = new Vec3(there.getX() + .5, there.getY() + up, there.getZ() + .5);
            d.line(paint, a, b, .1);
        }
        if (mc.level.getGameTime() % 10 == 0) {
            int flat = start == null ? 0 : (int) Math.hypot(dx, dz);
            mc.player.sendOverlayMessage(start == null ? T.of("%s, %s places • click the ground: first station", T.of(sample.kind.label), sample.seats)
                : no != null ? T.of(no).withStyle(net.minecraft.ChatFormatting.RED) : T.of("%s m long, %s m of climb • click the ground: second station", flat, Math.abs(there.getY() - start.getY())));
        }
    }

    /** Outline of a station on the ground, open on the side of the cable. */
    private static void frame(Draw d, Block paint, Ropeway sample, BlockPos p, double dx, double dz, double up) {
        int[] e = Stations.extent(sample), f = Resort.DIR[ResortDraft.facing(dx, dz)];
        double y = p.getY() + 1.1, x = p.getX() + .5, z = p.getZ() + .5;
        Vec3[] c = new Vec3[4];
        for (int k = 0; k < 4; k++) {
            double side = (k == 0 || k == 3 ? -1 : 1) * e[0], away = k < 2 ? -e[1] : e[2];
            c[k] = new Vec3(x + f[0] * away - f[1] * side, y, z + f[1] * away + f[0] * side);
        }
        for (int k = 0; k < 4; k++) {
            d.line(paint, c[k], c[(k + 1) % 4], .16);
        }
        d.line(paint, new Vec3(x, y, z), new Vec3(x, p.getY() + up, z), .24);
    }
}
