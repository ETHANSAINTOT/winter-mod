package fr.mountain;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.core.*;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.*;

/** Everything drawn by hand: mounts, ropes, chairs and their cables, texts on the boards. */
public final class Drawing {
    /** Coloured boxes in a frame where y goes up and z points forward. */
    record Draw(PoseStack pose, Paint buffers, int light) {
        void box(Block b, double x, double y, double z, double w, double h, double d) {
            pose.pushPose();
            pose.translate(x - w / 2, y - h / 2, z - d / 2);
            pose.scale((float) w, (float) h, (float) d);
            buffers.block(b.defaultBlockState(), pose, light);
            pose.popPose();
        }

        /** Box tilted about its own centre: rx nose down, ry left, rz to the right. */
        void tilt(Block b, double x, double y, double z, double w, double h, double d, double rx, double ry, double rz) {
            pose.pushPose();
            pose.translate(x, y, z);
            if (ry != 0) {
                pose.rotateDegrees(Axis.YP, (float) ry);
            }
            if (rx != 0) {
                pose.rotateDegrees(Axis.XP, (float) rx);
            }
            if (rz != 0) {
                pose.rotateDegrees(Axis.ZP, (float) rz);
            }
            box(b, 0, 0, 0, w, h, d);
            pose.popPose();
        }

        void line(Block b, Vec3 p, Vec3 q, double w) {
            Vec3 d = q.subtract(p);
            double len = d.length();
            if (len < .01) {
                return;
            }
            pose.pushPose();
            pose.translate(p.x, p.y, p.z);
            pose.rotate(Axis.YP, (float) Math.atan2(d.x, d.z));
            pose.rotate(Axis.XP, (float) -Math.asin(d.y / len));
            box(b, 0, 0, len / 2, w, w, len);
            pose.popPose();
        }
    }

    /** What the game keeps of an entity from one step of the drawing to the next: here, the entity itself. */
    static final class Held<T extends Entity> extends EntityRenderState {
        T who;
    }

    /** An entity drawn with boxes. */
    abstract static class Handmade<T extends Entity> extends EntityRenderer<T, Held<T>> {
        Handmade(EntityRendererProvider.Context c) {
            super(c);
        }

        public Held<T> createRenderState() {
            return new Held<>();
        }

        public void extractRenderState(T e, Held<T> s, float t) {
            super.extractRenderState(e, s, t);
            s.who = e;
        }

        abstract void draw(T e, float t, PoseStack pose, Paint buffers, int light);

        public void submit(Held<T> s, PoseStack pose, SubmitNodeCollector to, CameraRenderState camera) {
            if (s.who != null) {
                Paint p = new Paint();
                draw(s.who, s.partialTick, pose, p, s.lightCoords);
                p.flush(to);
            }
            super.submit(s, pose, to, camera);
        }
    }

    // ---- Mounts ----------------------------------------------------------------
    /** Leans, slopes, spins and flips shared by a mount and its riders, in the mount's own frame. */
    public static void attitude(PoseStack pose, Ride r, float t) {
        float lean = Mth.lerp(t, r.leanO, r.lean), tilt = Mth.lerp(t, r.tiltO, r.tilt), flip = Mth.lerp(t, r.flipO, r.flip),
            spin = Mth.lerp(t, r.spinO, r.spin);
        if (r.canopy()) {
            // The pilot swings like a pendulum under the wing.
            pose.translate(0, 5, 0);
            pose.rotateDegrees(Axis.ZP, lean);
            pose.translate(0, -5, 0);
            return;
        }
        pose.rotateDegrees(Axis.ZP, lean);
        pose.rotateDegrees(Axis.XP, -tilt);
        pose.translate(0, .9, 0);
        if (r.suit()) {
            pose.rotateDegrees(Axis.XP, 90 + flip);
        } else {
            pose.rotateDegrees(Axis.XP, flip);
            pose.rotateDegrees(Axis.YP, -spin);
        }
        pose.translate(0, -.9, 0);
    }

    /** Same attitude for a rider, whose own frame is turned half a circle round. */
    public static void rider(PoseStack pose, Ride r, Entity p, float t) {
        double dx = Mth.lerp(t, p.xo, p.getX()) - Mth.lerp(t, r.xo, r.getX()),
            dy = Mth.lerp(t, p.yo, p.getY()) - Mth.lerp(t, r.yo, r.getY()), dz = Mth.lerp(t, p.zo, p.getZ()) - Mth.lerp(t, r.zo, r.getZ());
        double a = Math.toRadians(Mth.rotLerp(t, r.yRotO, r.getYRot())), x = dx * Math.cos(a) + dz * Math.sin(a),
            z = -dx * Math.sin(a) + dz * Math.cos(a);
        pose.rotateDegrees(Axis.YP, 180);
        pose.translate(-x, -dy, -z);
        attitude(pose, r, t);
        pose.translate(x, dy, z);
        if (Ride.board(r.gear())) {
            pose.rotateDegrees(Axis.YP, -72);
        }
        // On the stretcher: on the back, head towards the pilot.
        if (r.lying(p)) {
            pose.rotateDegrees(Axis.XP, 90);
        }
        pose.rotateDegrees(Axis.YP, 180);
    }

    static final class RideRenderer extends Handmade<Ride> {
        RideRenderer(EntityRendererProvider.Context c) {
            super(c);
            shadowRadius = .4f;
        }

        public boolean shouldRender(Ride r, Frustum f, double x, double y, double z, float t) {
            return r.shouldRender(x, y, z) && f.isVisible(r.getBoundingBox().inflate(4));
        }

        void draw(Ride r, float t, PoseStack pose, Paint buffers, int light) {
            pose.pushPose();
            pose.rotateDegrees(Axis.YP, -Mth.rotLerp(t, r.yRotO, r.getYRot()));
            attitude(pose, r, t);
            Draw d = new Draw(pose, buffers, light);
            String g = r.gear();
            switch (g) {
                case "raft" -> raft(d, r, t);
                case "sled" -> sled(d);
                case Coaster.SLED -> coaster(d);
                case Zipline.HARNESS -> harness(d);
                case "evacuation_sled" -> {
                    planks(d, "skis", r.isVehicle(), false);
                    MachineModels.stretcher(d);
                }
                case "paraglider" -> {
                    if (r.flag(Ride.CANOPY)) {
                        wing(d, false);
                    } else if (!r.isVehicle()) {
                        bag(d, Blocks.WOOL.orange());
                    } else {
                        folded(d);
                    }
                }
                case "wingsuit" -> {
                    if (r.flag(Ride.CANOPY)) {
                        wing(d, true);
                    } else if (r.flag(Ride.SUIT)) {
                        suit(d);
                    } else if (!r.isVehicle()) {
                        bag(d, Blocks.WOOL.yellow());
                    }
                }
                default -> {
                    if (Machine.is(g)) {
                        MachineModels.draw(d, r, t);
                    } else {
                        planks(d, g, r.isVehicle(), r.flag(Ride.AIR));
                    }
                }
            }
            pose.popPose();
        }
    }

    static void planks(Draw d, String name, boolean ridden, boolean airborne) {
        boolean board = Ride.board(name), pair = !board;
        String kind = name.substring(0, Math.max(0, name.indexOf('_')));
        double length = switch (kind) {
            case "slalom" -> 1.65;
            case "powder" -> 2.0;
            case "speed" -> 2.4;
            case "jump" -> 2.6;
            case "park" -> board ? 1.5 : 1.7;
            case "touring" -> 1.8;
            case "nordic" -> 2.1;
            default -> 1.85;
        };
        double w = board ? (kind.equals("powder") ? .34 : .29) : switch (kind) {
            case "powder" -> .19;
            case "slalom" -> .12;
            case "jump" -> .18;
            case "speed" -> .13;
            case "nordic" -> .08;
            default -> .14;
        };
        Block paint = switch (kind) {
            case "slalom" -> Blocks.CONCRETE.red();
            case "powder" -> Blocks.CONCRETE.purple();
            case "speed" -> Blocks.CONCRETE.yellow();
            case "jump" -> Blocks.CONCRETE.lightBlue();
            case "park" -> Blocks.CONCRETE.lime();
            case "touring" -> Blocks.CONCRETE.orange();
            case "nordic" -> Blocks.CONCRETE.white();
            default -> Blocks.CONCRETE.cyan();
        };
        boolean flying = kind.equals("jump") && airborne;
        for (int i : board ? new int[] {0} : new int[] {-1, 1}) {
            double x = i * (ridden ? .15 : .11);
            d.pose.pushPose();
            // Jumpers open their skis in a V once airborne.
            if (flying) {
                d.pose.translate(0, 0, -.5);
                d.pose.rotateDegrees(Axis.YP, i * 13);
                d.pose.translate(0, 0, .5);
            }
            d.box(Blocks.CONCRETE.black(), x, .03, 0, w, .03, length);
            d.box(paint, x, .06, 0, w, .035, length);
            d.box(Blocks.CONCRETE.white(), x, .08, length * .3, w * .96, .008, .12);
            d.box(Blocks.CONCRETE.yellow(), x, .08, -length * .36, w * .96, .008, .07);
            if (kind.equals("touring")) {
                d.box(Blocks.WOOL.red(), x, .012, 0, w * .9, .01, length * .8);
            }
            for (int end : new int[] {-1, 1}) {
                boolean curl = end > 0 || kind.equals("park") || board;
                d.tilt(paint, x, .06 + (curl ? .045 : .01), end * (length / 2 + .07), w * .92, .035, .2, curl ? -end * 26 : 0, 0, 0);
            }
            for (int end : new int[] {-1, 1}) {
                d.box(Blocks.CONCRETE.gray(), x, .11, end * (board ? .24 : .11), board ? .26 : w * .85, .07, board ? .12 : .09);
            }
            d.pose.popPose();
        }
        if (pair && !ridden && !kind.equals("jump") && !kind.equals("speed")) {
            for (int i : new int[] {-1, 1}) {
                // Poles planted beside the skis while they wait.
                d.box(Blocks.CONCRETE.gray(), i * .36, .55, .1, .025, 1.1, .025);
                d.box(Blocks.CONCRETE.black(), i * .36, 1.08, .1, .045, .14, .045);
                d.box(Blocks.CONCRETE.black(), i * .36, .1, .1, .11, .015, .11);
            }
        }
    }

    static void sled(Draw d) {
        for (int i : new int[] {-1, 1}) {
            d.box(Blocks.IRON_BLOCK, i * .31, .03, 0, .05, .05, 1.45);
            d.tilt(Blocks.IRON_BLOCK, i * .31, .12, .8, .05, .05, .3, -38, 0, 0);
            for (double z : new double[] {-.45, .35}) {
                d.box(Blocks.DARK_OAK_PLANKS, i * .29, .14, z, .05, .2, .05);
            }
        }
        for (int k = -2; k <= 2; k++) {
            d.box(Blocks.SPRUCE_PLANKS, k * .135, .26, -.05, .115, .04, 1.4);
        }
        d.box(Blocks.WOOL.red(), 0, .3, -.35, .56, .05, .55);
        d.box(Blocks.DARK_OAK_PLANKS, 0, .24, .62, .7, .06, .08);
    }

    /** Bucket seat on four rollers, a back rest and the two brake levers. */
    static void coaster(Draw d) {
        d.box(Blocks.CONCRETE.yellow(), 0, .1, .05, .62, .1, 1.25);
        d.box(Blocks.CONCRETE.yellow(), 0, .2, .75, .5, .12, .14);
        d.tilt(Blocks.CONCRETE.yellow(), 0, .45, -.5, .56, .62, .08, -14, 0, 0);
        d.box(Blocks.WOOL.black(), 0, .17, -.18, .46, .06, .5);
        for (int i : new int[] {-1, 1}) {
            d.box(Blocks.CONCRETE.yellow(), i * .31, .2, -.1, .05, .18, .8);
            for (double z : new double[] {-.42, .5}) {
                d.box(Blocks.CONCRETE.black(), i * .3, .01, z, .09, .13, .18);
            }
            d.tilt(Blocks.CONCRETE.gray(), i * .37, .36, .12, .05, .42, .05, 24, 0, 0);
            d.box(Blocks.CONCRETE.black(), i * .37, .56, .2, .07, .07, .12);
        }
    }

    static void harness(Draw d) {
        d.box(Blocks.WOOL.red(), 0, .02, 0, .5, .08, .4);
        for (int i : new int[] {-1, 1}) {
            d.tilt(Blocks.WOOL.black(), i * .14, 1.35, 0, .05, 2.6, .05, 0, 0, i * 5);
        }
        d.box(Blocks.CONCRETE.orange(), 0, 2.62, 0, .16, .16, .5);
        for (double z : new double[] {-.16, .16}) {
            d.box(Blocks.CONCRETE.gray(), 0, 2.76, z, .1, .12, .12);
        }
    }

    static void raft(Draw d, Ride r, float t) {
        Block tube = Blocks.CONCRETE.orange(), trim = Blocks.CONCRETE.black();
        for (int i : new int[] {-1, 1}) {
            d.box(tube, i * .86, .3, 0, .4, .42, 2.5);
            d.box(trim, i * .86, .3, 0, .42, .05, 2.5);
            d.box(Blocks.CONCRETE.yellow(), i * .86, .52, 0, .12, .02, 2.2);
            d.tilt(tube, i * .62, .42, 1.45, .4, .4, .8, -16, -i * 42, 0);
            d.tilt(tube, i * .62, .42, -1.45, .4, .4, .8, 16, i * 42, 0);
        }
        d.box(tube, 0, .5, 1.66, .8, .4, .38);
        d.box(tube, 0, .5, -1.66, .8, .4, .38);
        d.box(Blocks.CONCRETE.gray(), 0, .14, 0, 1.4, .08, 2.9);
        for (double z : new double[] {-.55, .35}) {
            d.box(Blocks.CONCRETE.red(), 0, .34, z, 1.4, .24, .26);
        }
        // Paddles follow the crew.
        double stroke = r.isVehicle() ? Math.sin((r.tickCount + t) * .28) * 28 : 0;
        for (int i : new int[] {-1, 1}) {
            d.pose.pushPose();
            d.pose.translate(i * 1.02, .75, -.1 * i);
            d.pose.rotateDegrees(Axis.XP, (float) stroke);
            d.pose.rotateDegrees(Axis.ZP, -i * -24);
            d.box(Blocks.SPRUCE_PLANKS, 0, -.2, 0, .05, 1.3, .05);
            d.box(Blocks.CONCRETE.yellow(), 0, -.95, 0, .05, .42, .2);
            d.pose.popPose();
        }
    }

    static void bag(Draw d, Block b) {
        d.box(b, 0, .24, 0, .5, .44, .66);
        d.box(Blocks.WOOL.black(), 0, .24, .2, .52, .46, .06);
        d.box(Blocks.WOOL.black(), 0, .24, -.2, .52, .46, .06);
        d.box(Blocks.WOOL.gray(), 0, .5, 0, .34, .1, .4);
    }

    /** Wing trailing behind a pilot running down the launch. */
    static void folded(Draw d) {
        Block[] c = {Blocks.WOOL.orange(), Blocks.WOOL.white(), Blocks.WOOL.lightBlue()};
        for (int k = 0; k < 9; k++) {
            d.box(c[k % 3], (k - 4) * .5, .05, -2.2 + Math.abs(k - 4) * .12, .5, .05, .9);
        }
        for (int k = 0; k < 9; k += 2) {
            d.line(Blocks.CONCRETE.black(), new Vec3((k - 4) * .5, .08, -1.8), new Vec3(Math.signum(k - 4) * .2, .9, -.1), .015);
        }
    }

    /** Ram-air canopy above the pilot, with its lines down to the harness. */
    static void wing(Draw d, boolean square) {
        int cells = square ? 7 : 13;
        double span = square ? 4.2 : 9, top = square ? 4.3 : 5.6;
        Block[] colours = square ? new Block[] {Blocks.WOOL.black(), Blocks.WOOL.red()}
            : new Block[] {Blocks.WOOL.orange(), Blocks.WOOL.white(), Blocks.WOOL.lightBlue()};
        for (int i = 0; i < cells; i++) {
            double x = -span / 2 + span * (i + .5) / cells, y = top - (square ? .03 : .062) * x * x,
                slope = Math.toDegrees(Math.atan((square ? .06 : .124) * x));
            double chord = (square ? 1.7 : 1.75) * (1 - (square ? 0 : .35) * Math.pow(Math.abs(x) * 2 / span, 3));
            d.tilt(colours[i % colours.length], x, y, .1, span / cells * 1.05, .24, chord * .55, -4, 0, -slope);
            d.tilt(colours[i % colours.length], x, y - .05, -.1 - chord * .45, span / cells * 1.05, .12, chord * .5, 5, 0, -slope);
            if (i % 2 == 0) {
                for (double z : new double[] {.35, -.55}) {
                    d.line(Blocks.CONCRETE.gray(), new Vec3(x, y - .1, z), new Vec3(Math.signum(x) * .24, 1.45, z * .2), .018);
                }
            }
        }
        d.box(Blocks.WOOL.black(), 0, .72, -.26, .5, .7, .18);
        if (!square) {
            d.box(Blocks.WOOL.black(), 0, .42, -.02, .52, .12, .5);
        }
    }

    /** Fabric between arms, body and legs; the frame is already lying along the flight path. */
    static void suit(Draw d) {
        for (int side : new int[] {-1, 1}) {
            d.tilt(Blocks.WOOL.yellow(), side * .52, 1.12, 0, .62, .62, .04, 0, 0, side * -14);
            d.tilt(Blocks.WOOL.orange(), side * .4, .86, 0, .34, .3, .045, 0, 0, side * -30);
        }
        d.box(Blocks.WOOL.black(), 0, .36, 0, .4, .62, .04);
        d.box(Blocks.WOOL.black(), 0, 1.1, -.2, .36, .5, .14);
    }

    // ---- LiftNetwork -------------------------------------------------------------------
    static final class RopePartyRenderer extends Handmade<RopeParty> {
        RopePartyRenderer(EntityRendererProvider.Context c) {
            super(c);
        }

        public boolean shouldRender(RopeParty r, Frustum f, double x, double y, double z, float t) {
            return true;
        }

        void draw(RopeParty c, float t, PoseStack pose, Paint buffers, int light) {
            BlockPos a = c.anchor();
            Vec3 at = new Vec3(Mth.lerp(t, c.xo, c.getX()), Mth.lerp(t, c.yo, c.getY()), Mth.lerp(t, c.zo, c.getZ()));
            Vec3 top = new Vec3(a.getX() + .5, a.getY() + .6, a.getZ() + .5).subtract(at), waist = new Vec3(0, 1.02, 0);
            Draw d = new Draw(pose, buffers, light);
            Block rope = c.mode() == 1 ? Blocks.WOOL.lime() : Blocks.WOOL.orange();
            if (c.mode() == 1) {
                // Over the edge first, then straight down, and the tail hanging below.
                Vec3 lip = new Vec3(0, Math.max(2, top.y - .4), 0);
                d.line(rope, top, lip, .045);
                d.line(rope, lip, waist, .045);
                d.line(rope, waist, new Vec3(.1, -3.5, .1), .045);
            } else {
                d.line(rope, top, waist, .04);
                d.line(rope, top.add(.12, 0, .12), new Vec3(.3, -2.5, .3), .03);
            }
        }
    }

    /** The same for what stands on the ground. */
    static final class Kept<T extends BlockEntity> extends BlockEntityRenderState {
        T what;
        float part;
    }

    abstract static class Fixture<T extends BlockEntity> implements BlockEntityRenderer<T, Kept<T>> {
        public Kept<T> createRenderState() {
            return new Kept<>();
        }

        public void extractRenderState(T e, Kept<T> s, float part, Vec3 eye, ModelFeatureRenderer.CrumblingOverlay cracks) {
            BlockEntityRenderer.super.extractRenderState(e, s, part, eye, cracks);
            s.what = e;
            s.part = part;
        }

        abstract void draw(T e, float part, PoseStack pose, Paint buffers, int light);

        public void submit(Kept<T> s, PoseStack pose, SubmitNodeCollector to, CameraRenderState camera) {
            if (s.what != null) {
                Paint p = new Paint();
                draw(s.what, s.part, pose, p, s.lightCoords);
                p.flush(to);
            }
        }
    }

    // ---- Boards -----------------------------------------------------------------------
    static final class BoardRenderer extends Fixture<DirectionBoard.BoardText> {
        private final Font font;

        BoardRenderer(BlockEntityRendererProvider.Context c) {
            font = c.font();
        }

        public int getViewDistance() {
            return 48;
        }

        private void write(String s, float cx, float cy, float max, float size, int color, PoseStack pose, Paint buffers) {
            if (s.isEmpty()) {
                return;
            }
            float k = Math.min(size, max / Math.max(1, font.width(s)));
            pose.pushPose();
            pose.translate(cx, cy, 0);
            pose.scale(k, -k, k);
            buffers.text(s, -font.width(s) / 2f, -4, color, pose, LightCoordsUtil.FULL_BRIGHT);
            pose.popPose();
        }

        void draw(DirectionBoard.BoardText t, float partial, PoseStack pose, Paint buffers, int light) {
            var s = t.getBlockState();
            if (!s.hasProperty(TallSign.FACE) || s.getValue(TallSign.HALF) != DoubleBlockHalf.UPPER) {
                return;
            }
            int c = s.getValue(DirectionBoard.COLOR), ink = c == 4 ? 0xff101010 : 0xffffffff;
            pose.pushPose();
            pose.translate(.5, .5, .5);
            pose.rotateDegrees(Axis.YP, -s.getValue(TallSign.FACE).toYRot());
            pose.translate(0, 0, .075);
            write(t.number, -.51f, .03f, .3f, .032f, ink, pose, buffers);
            String arrow = t.arrow < 0 ? "◀ " : "", end = t.arrow > 0 ? " ▶" : "";
            write(arrow + T.of(t.name).getString() + end, .2f, .12f, .94f, .017f, ink, pose, buffers);
            write(T.of(t.sub).getString(), .2f, -.12f, .94f, .0125f, c == 4 ? 0xff303030 : 0xffe8eef4, pose, buffers);
            pose.popPose();
        }
    }
}
