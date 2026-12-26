package fr.mountain;

import com.mojang.math.Axis;
import fr.mountain.Drawing.Draw;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The vehicles, box by box, in a frame where y goes up, z forward and x to the left. */
final class MachineModels {
    private static final Block BLACK = Blocks.CONCRETE.black(), STEEL = Blocks.CONCRETE.gray(), SILVER = Blocks.IRON_BLOCK, SEAT = Blocks.WOOL.black(), LAMP = Blocks.SEA_LANTERN,
        GLASS = Blocks.STAINED_GLASS.lightBlue(), WHITE = Blocks.CONCRETE.white(), RED = Blocks.CONCRETE.red(), ORANGE = Blocks.CONCRETE.orange(), YELLOW = Blocks.CONCRETE.yellow();

    private MachineModels() {
    }

    static void draw(Draw d, Ride r, float t) {
        double way = Mth.lerp(t, r.wayO, r.way);
        boolean on = r.isVehicle() && r.flag(Ride.ENGINE), lights = on && r.flag(Machine.LIGHTS);
        double shake = on ? Math.sin((r.tickCount + t) * 2.1) * .006 : 0;
        Draw lit = new Draw(d.pose(), d.buffers(), LightCoordsUtil.FULL_BRIGHT);
        d.pose().pushPose();
        d.pose().translate(0, shake, 0);
        switch (r.gear()) {
            case "snowmobile" -> snowmobile(d, lit, r, way, false, on);
            case "rescue_snowmobile" -> snowmobile(d, lit, r, way, true, on);
            case "groomer", "winch_groomer" -> groomer(d, lit, r, way, t, r.gear().equals("winch_groomer"), lights);
            case "snowplough" -> truck(d, lit, r, way, t, ORANGE, true, lights);
            case "maintenance_truck" -> truck(d, lit, r, way, t, YELLOW, false, lights);
            case "shuttle" -> shuttle(d, lit, r, way, lights);
            case "quad" -> quad(d, lit, r, way, lights);
            case "helicopter" -> helicopter(d, lit, r, t);
            default -> bike(d, r, way, r.gear().equals("electric_bike"));
        }
        d.pose().popPose();
    }

    /** Two tracks with grousers running along them. */
    private static void track(Draw d, double x, double w, double h, double from, double to, double way) {
        double z = (from + to) / 2, l = to - from;
        d.box(BLACK, x, h / 2 + .04, z, w, h, l);
        d.tilt(BLACK, x, h * .62, to + h * .12, w, h * .62, h * .5, -28, 0, 0);
        d.tilt(BLACK, x, h * .62, from - h * .12, w, h * .62, h * .5, 28, 0, 0);
        double step = .34, off = Math.floorMod((long) (way * 1000), (long) (step * 1000)) / 1000.0;
        for (double q = from + off; q < to; q += step) {
            d.box(SILVER, x, .03, to - (q - from), w * 1.04, .06, .06);
            d.box(SILVER, x, h + .06, q, w * 1.04, .05, .06);
        }
        for (double q = from + .3; q < to; q += .62) {
            wheel(d, x, h * .48, q, h * .34, w * 1.03, way, STEEL);
        }
    }

    private static void wheel(Draw d, double x, double y, double z, double radius, double w, double way, Block hub) {
        d.pose().pushPose();
        d.pose().translate(x, y, z);
        d.pose().rotate(Axis.XP, (float) (way / Math.max(.1, radius)));
        for (int k = 0; k < 4; k++) {
            d.tilt(BLACK, 0, 0, 0, w, radius * 2, radius * .84, k * 45, 0, 0);
        }
        d.box(hub, 0, 0, 0, w * 1.06, radius * .9, radius * .9);
        d.box(SILVER, 0, 0, 0, w * 1.1, radius * 1.3, radius * .2);
        d.pose().popPose();
    }

    private static void beacon(Draw d, Draw lit, double x, double y, double z, double time, boolean on) {
        d.box(STEEL, x, y, z, .16, .06, .16);
        lit.box(on && Math.floorMod((long) time, 16L) < 8 ? Blocks.OCHRE_FROGLIGHT : ORANGE, x, y + .12, z, .13, .18, .13);
    }

    private static void snowmobile(Draw d, Draw lit, Ride r, double way, boolean rescue, boolean on) {
        Block paint = rescue ? YELLOW : RED;
        track(d, 0, .44, .26, -1.2, .1, way);
        for (int i = -1; i <= 1; i += 2) {
            d.box(Blocks.CONCRETE.lightGray(), i * .36, .28, -.35, .24, .05, 1.2);
            d.pose().pushPose();
            d.pose().translate(i * .46, 0, .85);
            d.pose().rotateDegrees(Axis.YP, -r.lean * 1.1f);
            d.box(BLACK, 0, .05, 0, .17, .05, .95);
            d.tilt(BLACK, 0, .13, .55, .17, .05, .3, -32, 0, 0);
            d.pose().popPose();
            d.tilt(SILVER, i * .38, .24, .8, .05, .36, .05, 0, 0, i * 24);
        }
        d.box(paint, 0, .5, .55, .74, .36, .95);
        d.tilt(paint, 0, .62, .85, .62, .2, .7, 18, 0, 0);
        d.box(WHITE, 0, .52, .55, .76, .07, .8);
        for (int i = -1; i <= 1; i += 2) {
            (on ? lit : d).box(LAMP, i * .2, .5, 1.04, .16, .11, .03);
        }
        d.tilt(GLASS, 0, .98, .42, .56, .36, .03, -32, 0, 0);
        handlebar(d, r, .95, .16);
        d.box(SEAT, 0, .6, -.45, .36, .18, 1.15);
        d.box(paint, 0, .45, -.5, .42, .16, 1.35);
        d.box(SEAT, 0, .86, -1.08, .32, .34, .09);
        d.box(Blocks.REDSTONE_BLOCK, 0, .5, -1.2, .3, .07, .03);
        if (!rescue) {
            return;
        }
        d.box(WHITE, 0, .95, -1.12, .3, .3, .05);
        d.box(RED, 0, .95, -1.15, .08, .24, .05);
        d.box(RED, 0, .95, -1.15, .24, .08, .05);
        beacon(d, lit, 0, 1.12, -1.1, r.tickCount, on);
        stretcher(d);
    }

    /** Sled with a stretcher, towed behind a snowmobile or a patroller. */
    static void stretcher(Draw d) {
        d.box(SILVER, 0, .2, -1.5, .06, .06, .8);
        d.box(ORANGE, 0, .16, -2.75, .72, .12, 2);
        d.tilt(ORANGE, 0, .24, -1.72, .6, .12, .4, 28, 0, 0);
        for (int i = -1; i <= 1; i += 2) {
            d.box(YELLOW, i * .36, .32, -2.75, .06, .1, 1.9);
        }
        for (double z = -3.4; z < -2; z += .5) {
            d.box(BLACK, 0, .24, z, .7, .03, .08);
        }
    }

    private static void handlebar(Draw d, Ride r, double y, double z) {
        d.pose().pushPose();
        d.pose().translate(0, y, z);
        d.pose().rotateDegrees(Axis.YP, -r.lean * 1.4f);
        d.box(SILVER, 0, -.1, 0, .05, .26, .05);
        d.box(BLACK, 0, .03, 0, .72, .05, .05);
        d.pose().popPose();
    }

    private static void groomer(Draw d, Draw lit, Ride r, double way, float t, boolean winch, boolean lights) {
        double time = r.tickCount + t;
        for (int i = -1; i <= 1; i += 2) {
            track(d, i * 1.35, 1, .78, -1.9, 1.7, way);
        }
        d.box(RED, 0, .95, -.7, 1.7, .5, 3);
        d.box(BLACK, 0, .62, 0, 1.6, .3, 3.6);
        // Load bed and engine at the back.
        d.box(STEEL, 0, 1.25, -1.35, 2.3, .12, 1.6);
        d.box(RED, 0, 1.55, -.75, 1.5, .55, .5);
        for (int i = -1; i <= 1; i += 2) {
            d.box(SILVER, i * 1.08, 1.45, -1.35, .06, .3, 1.6);
            d.box(BLACK, i * .55, 1.95, -.75, .12, .45, .12);
        }
        // Glazed cab with a steep windscreen.
        d.box(RED, 0, 1.3, .75, 2.1, .5, 1.5);
        d.box(BLACK, 0, 2.62, .55, 2.05, .1, 1.5);
        d.box(RED, 0, 2.71, .5, 1.9, .08, 1.3);
        for (int i = -1; i <= 1; i += 2) {
            d.box(GLASS, i * 1, 2.05, .55, .04, 1, 1.3);
            d.box(BLACK, i * 1, 2.05, -.12, .1, 1.1, .1);
            d.tilt(BLACK, i * .98, 2.05, 1.32, .08, 1.15, .08, -14, 0, 0);
        }
        d.tilt(GLASS, 0, 2.05, 1.34, 1.9, 1.1, .03, -14, 0, 0);
        d.box(GLASS, 0, 2.05, -.12, 1.9, 1, .03);
        d.box(SEAT, 0, 1.75, .45, .5, .14, .5);
        d.box(SEAT, 0, 2.1, .2, .5, .65, .1);
        d.box(STEEL, 0, 1.75, 1.15, 1.5, .25, .2);
        beacon(d, lit, -.7, 2.78, .1, time, r.isVehicle());
        beacon(d, lit, .7, 2.78, .1, time + 8, r.isVehicle());
        for (int i = -3; i <= 3; i += 2) {
            (lights ? lit : d).box(LAMP, i * .27, 2.8, 1.12, .22, .14, .08);
            (lights ? lit : d).box(LAMP, i * .3, 2.45, -.4, .2, .12, .08);
        }
        // Blade: twelve positions in life, up and down here, wings angled forward.
        double down = r.blade, y = Mth.lerp(down, 1.05, .42);
        d.tilt(STEEL, -.5, Mth.lerp(down, .9, .55), 2.2, .12, .12, 1.3, down * 14 - 4, 0, 0);
        d.tilt(STEEL, .5, Mth.lerp(down, .9, .55), 2.2, .12, .12, 1.3, down * 14 - 4, 0, 0);
        d.tilt(RED, 0, y, 2.85, 2.9, .85, .1, 10, 0, 0);
        d.box(SILVER, 0, y - .42, 2.9, 2.9, .1, .12);
        for (int i = -1; i <= 1; i += 2) {
            d.tilt(RED, i * 1.8, y, 3.12, .9, .85, .1, 10, i * -32, 0);
            d.tilt(SILVER, i * 1.8, y - .42, 3.16, .9, .1, .12, 0, i * -32, 0);
        }
        // Tiller and its comb.
        double work = r.tiller, ty = Mth.lerp(work, .85, .26);
        for (int i = -1; i <= 1; i += 2) {
            d.tilt(STEEL, i * .6, (ty + .75) / 2, -2.3, .12, .12, 1.1, -14 * (1 - work), 0, 0);
        }
        d.box(RED, 0, ty + .18, -2.95, 4.3, .22, .6);
        d.pose().pushPose();
        d.pose().translate(0, ty, -2.95);
        d.pose().rotate(Axis.XP, (float) (work > .6 ? time * .9 : 0));
        for (int k = 0; k < 4; k++) {
            d.tilt(SILVER, 0, 0, 0, 4.2, .34, .08, k * 45, 0, 0);
        }
        d.pose().popPose();
        for (int k = -10; k <= 10; k++) {
            d.box(BLACK, k * .205, ty - .12, -3.4, .1, .14, .55);
        }
        if (winch) {
            d.box(YELLOW, 0, 1.7, -1.6, .9, .7, .8);
            d.tilt(YELLOW, 0, 2.55, -1.1, .3, .3, 2.6, -24, 0, 0);
            wheel(d, 0, 1.75, -2.1, .3, .5, r.flag(Machine.WINCH) ? way * 2 : 0, SILVER);
        }
    }

    private static void truck(Draw d, Draw lit, Ride r, double way, float t, Block paint, boolean plough, boolean lights) {
        double time = r.tickCount + t;
        for (int i = -1; i <= 1; i += 2) {
            for (double z : new double[]{1.45, -1.35}) {
                wheel(d, i * .92, .45, z, .45, .32, way, STEEL);
            }
            (lights ? lit : d).box(LAMP, i * .7, .95, 2.32, .28, .2, .04);
            d.box(Blocks.REDSTONE_BLOCK, i * .75, .9, -2.42, .2, .16, .04);
        }
        d.box(BLACK, 0, .62, 0, 1.4, .24, 4.6);
        d.box(paint, 0, 1.05, 1.75, 2, .7, 1.1);
        d.box(paint, 0, 2.3, 1.3, 1.95, .12, 1.5);
        d.tilt(GLASS, 0, 1.85, 1.98, 1.85, .95, .04, -14, 0, 0);
        for (int i = -1; i <= 1; i += 2) {
            d.box(GLASS, i * .97, 1.8, 1.25, .04, .8, 1.1);
            d.box(paint, i * .95, 1.8, .6, .1, .9, .1);
            d.box(BLACK, i * 1.15, 1.7, 1.95, .1, .35, .2);
            d.box(SEAT, i * .5, 1, 1, .55, .14, .55);
            d.box(SEAT, i * .5, 1.36, .74, .55, .6, .1);
        }
        d.box(paint, 0, 1.75, .56, 1.95, .95, .08);
        beacon(d, lit, 0, 2.38, 1.2, time, r.isVehicle());
        if (plough) {
            double y = Mth.lerp(r.tiller, .95, .42);
            d.tilt(ORANGE, 0, y, 2.95, 2.7, .8, .1, 12, 18, 0);
            d.tilt(SILVER, 0, y - .4, 2.98, 2.7, .1, .12, 0, 18, 0);
            d.box(STEEL, 0, .62, 2.55, .5, .16, .7);
            // Grit in the back.
            d.box(STEEL, 0, 1.25, -.95, 2, 1, 2.6);
            d.box(Blocks.GRAVEL, 0, 1.72, -.95, 1.8, .14, 2.4);
            d.box(SILVER, 0, .62, -2.45, .6, .3, .3);
            return;
        }
        // Open body with a folded aerial lift for the pylons.
        d.box(STEEL, 0, .82, -.95, 2, .12, 2.8);
        for (int i = -1; i <= 1; i += 2) {
            d.box(YELLOW, i * .97, 1.08, -.95, .07, .42, 2.8);
            d.box(BLACK, i * .97, 1.02, -.95, .08, .1, 2.6);
        }
        d.box(SILVER, 0, 1.05, -.3, .5, .4, .5);
        d.tilt(YELLOW, 0, 1.45, -1.1, .22, .22, 2.4, 8, 0, 0);
        d.tilt(YELLOW, 0, 1.72, -.9, .18, .18, 2.2, -4, 0, 0);
        d.box(WHITE, 0, 1.75, .1, .8, .7, .06);
        d.box(Blocks.OAK_PLANKS, -.6, 1.05, -1.7, .5, .35, .7);
        d.box(RED, .6, 1.02, -1.8, .4, .3, .5);
    }

    private static void shuttle(Draw d, Draw lit, Ride r, double way, boolean lights) {
        for (int i = -1; i <= 1; i += 2) {
            for (double z : new double[]{1.6, -1.7}) {
                wheel(d, i * 1, .42, z, .42, .28, way, SILVER);
            }
            (lights ? lit : d).box(LAMP, i * .82, .82, 2.72, .28, .18, .04);
            d.box(Blocks.REDSTONE_BLOCK, i * .9, 1, -2.72, .16, .4, .04);
            d.box(WHITE, i * 1.08, .78, 0, .06, .7, 5.3);
            d.box(Blocks.CONCRETE.blue(), i * 1.1, .95, 0, .05, .14, 5.2);
            d.box(GLASS, i * 1.08, 1.68, 0, .04, 1.05, 5);
            for (double z = -2.6; z <= 2.7; z += 1.05) {
                d.box(WHITE, i * 1.08, 1.68, z, .08, 1.1, .1);
            }
            for (int k = 0; k < 4; k++) {
                d.box(Blocks.WOOL.blue(), i * .6, .95, .7 - k * .85, .5, .12, .45);
                d.box(Blocks.WOOL.blue(), i * .6, 1.3, .48 - k * .85, .5, .6, .08);
            }
        }
        d.box(STEEL, 0, .46, 0, 1.7, .16, 5.2);
        d.box(Blocks.CONCRETE.lightGray(), 0, .6, 0, 2.1, .06, 5.3);
        d.box(WHITE, 0, 2.28, 0, 2.2, .14, 5.4);
        d.box(WHITE, 0, .8, 2.66, 2.1, .75, .08);
        d.box(WHITE, 0, 1.4, -2.66, 2.1, 1.7, .08);
        d.tilt(GLASS, 0, 1.7, 2.6, 2.05, 1.1, .04, -8, 0, 0);
        lit.box(BLACK, 0, 2.18, 2.72, 1.5, .26, .05);
        lit.box(Blocks.OCHRE_FROGLIGHT, 0, 2.18, 2.75, 1.2, .1, .03);
        d.box(SEAT, .55, .95, 1.7, .5, .12, .5);
        d.box(SEAT, .55, 1.35, 1.45, .5, .7, .08);
        d.tilt(BLACK, .55, 1.25, 2.2, .5, .05, .5, -50, 0, 0);
        // Ski rack at the back.
        for (int k = -3; k <= 3; k++) {
            d.box(k % 2 == 0 ? RED : Blocks.CONCRETE.cyan(), k * .24, 1.35, -2.8, .1, 1.5, .05);
        }
        d.box(STEEL, 0, .62, -2.85, 2, .1, .25);
    }

    private static void quad(Draw d, Draw lit, Ride r, double way, boolean lights) {
        for (int i = -1; i <= 1; i += 2) {
            d.pose().pushPose();
            d.pose().translate(i * .48, .32, .62);
            d.pose().rotateDegrees(Axis.YP, -r.lean * 1.3f);
            wheel(d, 0, 0, 0, .32, .26, way, RED);
            d.pose().popPose();
            wheel(d, i * .48, .32, -.62, .32, .3, way, RED);
            d.tilt(Blocks.CONCRETE.green(), i * .46, .74, .62, .34, .06, .7, -8, 0, 0);
            d.box(Blocks.CONCRETE.green(), i * .46, .74, -.62, .34, .06, .75);
            (lights ? lit : d).box(LAMP, i * .16, .78, 1, .14, .1, .03);
        }
        d.box(BLACK, 0, .42, 0, .5, .24, 1.5);
        d.box(Blocks.CONCRETE.green(), 0, .72, .55, .4, .3, .8);
        d.box(SEAT, 0, .78, -.35, .34, .16, 1);
        for (double z : new double[]{.95, -1}) {
            d.box(SILVER, 0, .9, z, .8, .04, .45);
        }
        handlebar(d, r, 1.08, .35);
    }

    private static void helicopter(Draw d, Draw lit, Ride r, float t) {
        double spin = Mth.lerp(t, r.rotorO, r.rotor);
        for (int i = -1; i <= 1; i += 2) {
            d.box(STEEL, i * .95, .08, .1, .1, .08, 3.4);
            d.tilt(STEEL, i * .95, .18, 1.9, .1, .08, .4, -30, 0, 0);
            for (double z : new double[]{-.7, .9}) {
                d.tilt(STEEL, i * .78, .32, z, .07, .5, .07, 0, 0, i * 26);
            }
            d.box(GLASS, i * 1.02, 1.32, .55, .04, 1.1, 1.5);
            d.box(RED, i * 1, .62, .2, .08, .4, 2.6);
            d.box(RED, i * 1, 1.32, -.55, .08, 1.2, .7);
            d.box(RED, i * 1.02, 1.32, 1.28, .08, 1.1, .08);
        }
        d.box(STEEL, 0, .45, .2, 2, .1, 2.8);
        d.box(RED, 0, 1.97, -.1, 2, .16, 2.4);
        d.box(RED, 0, 1.2, -.98, 1.9, 1.4, .1);
        d.tilt(GLASS, 0, 1.48, 1.56, 1.9, 1.12, .04, -34, 0, 0);
        d.tilt(GLASS, 0, .82, 1.88, 1.7, .5, .04, 32, 0, 0);
        d.tilt(RED, 0, .58, 1.6, 1.6, .16, .7, 14, 0, 0);
        d.box(WHITE, 0, .98, -1.04, .5, .5, .04);
        d.box(RED, 0, .98, -1.07, .14, .4, .04);
        d.box(RED, 0, .98, -1.07, .4, .14, .04);
        for (int i = -1; i <= 1; i++) {
            if (i != 0) {
                d.box(SEAT, i * .5, .56, 1.05, .5, .12, .45);
                d.box(SEAT, i * .5, .9, .84, .5, .6, .08);
            }
            d.box(SEAT, i * .62, .56, -.1, .5, .12, .45);
            d.box(SEAT, i * .62, .9, -.34, .5, .6, .08);
        }
        // Engine, tail boom, fin and rotors.
        d.box(RED, 0, 2.2, -.4, .9, .35, 1.6);
        d.box(BLACK, .35, 2.2, -1.25, .22, .22, .2);
        d.tilt(RED, 0, 1.75, -2.6, .4, .42, 3.4, 3, 0, 0);
        d.tilt(RED, 0, 2.2, -4.3, .1, 1.1, .6, -18, 0, 0);
        d.box(WHITE, 0, 1.85, -3.9, 1.5, .06, .4);
        beacon(d, lit, 0, 1.96, -2.4, r.tickCount, r.isVehicle());
        d.box(SILVER, 0, 2.58, -.2, .12, .5, .12);
        d.pose().pushPose();
        d.pose().translate(0, 2.84, -.2);
        d.pose().rotate(Axis.YP, (float) spin);
        for (int k = 0; k < 2; k++) {
            d.pose().rotateDegrees(Axis.YP, 90);
            d.box(BLACK, 0, 0, 0, .24, .035, 8.4);
        }
        d.pose().popPose();
        d.pose().pushPose();
        d.pose().translate(.16, 2.2, -4.4);
        d.pose().rotate(Axis.XP, (float) (spin * 1.7));
        d.box(BLACK, 0, 0, 0, .04, 1.3, .1);
        d.box(BLACK, 0, 0, 0, .04, .1, 1.3);
        d.pose().popPose();
    }

    private static void bike(Draw d, Ride r, double way, boolean electric) {
        Block paint = electric ? Blocks.CONCRETE.lime() : ORANGE;
        wheel(d, 0, .36, -.56, .36, .07, way, STEEL);
        d.pose().pushPose();
        d.pose().translate(0, 1.02, .42);
        d.pose().rotateDegrees(Axis.YP, -r.lean * .35f);
        for (int i = -1; i <= 1; i += 2) {
            d.tilt(BLACK, i * .07, -.34, .12, .04, .75, .05, -18, 0, 0);
        }
        d.box(BLACK, 0, .06, 0, .74, .045, .045);
        wheel(d, 0, -.66, .22, .36, .07, way, STEEL);
        d.pose().popPose();
        d.tilt(paint, 0, .68, .1, .07, .08, .9, -32, 0, 0);
        d.tilt(paint, 0, .84, .06, .06, .06, .82, -12, 0, 0);
        d.tilt(paint, 0, .62, -.28, .06, .62, .06, 12, 0, 0);
        d.tilt(paint, 0, .5, -.32, .1, .05, .56, 18, 0, 0);
        d.tilt(SILVER, 0, .64, -.18, .06, .06, .4, 34, 0, 0);
        d.box(SEAT, 0, .98, -.36, .14, .06, .32);
        d.box(electric ? BLACK : paint, 0, .4, -.02, electric ? .2 : .1, electric ? .24 : .12, electric ? .26 : .14);
        if (electric) {
            d.tilt(BLACK, 0, .62, .16, .1, .13, .5, -32, 0, 0);
        }
        d.pose().pushPose();
        d.pose().translate(0, .36, -.02);
        d.pose().rotate(Axis.XP, (float) (r.flag(Ride.AIR) ? 0 : way * 1.1));
        for (int i = -1; i <= 1; i += 2) {
            d.box(STEEL, i * .12, i * .09, 0, .03, .2, .04);
            d.box(BLACK, i * .2, i * .18, 0, .14, .03, .1);
        }
        d.pose().popPose();
    }
}
