package fr.mountain;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import fr.mountain.Drawing.Draw;

/** The vehicles, box by box. In their frame x to the right of travel is negative, z points forward, y goes up from the floor. */
final class LiftModels {
    static final Block[] PAINT = new Block[16], WOOL = new Block[16], GLASS = new Block[16];

    static {
        for (DyeColor c : DyeColor.values()) {
            PAINT[c.getId()] = block(c + "_concrete");
            WOOL[c.getId()] = block(c + "_wool");
            GLASS[c.getId()] = block(c + "_stained_glass");
        }
    }

    private static final Block STEEL = Blocks.CONCRETE.gray(), IRON = Blocks.IRON_BLOCK, PANE = Blocks.STAINED_GLASS.lightBlue();

    /** State of one vehicle at one moment: open 0 to 1, grip open 0 to 1, snow lying on it 0 to 1. */
    record Look(double open, double grip, double snow, boolean lit, boolean near, boolean ridden, int number) {
    }

    private LiftModels() {
    }

    private static Block block(String n) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.parse(n));
    }

    static void vehicle(Draw d, Ropeway r, int i, Look k) {
        double w = r.width(i), l = r.depth(i);
        switch (r.kind.family) {
            case TOW -> tow(d, r, k);
            case BELT -> {
            }
            case CHAIR -> chair(d, r, w, k);
            case RAIL -> railCar(d, r, w, l, k);
            case CABIN -> {
                if (!r.cabin(i)) {
                    chair(d, r, w, k);
                } else if (r.kind == LiftKind.CABLE_CAR) {
                    cableCar(d, r, w, l, k);
                } else {
                    cabin(d, r, w, l, k);
                }
            }
        }
    }

    /** A vehicle too far for its details to be seen: the same outline and colours in a handful of boxes. */
    static void distant(Draw d, Ropeway r, int i, Look k) {
        double w = r.width(i), l = r.depth(i), top = r.hang();
        boolean chair = r.kind.family == LiftKind.Family.CHAIR || r.kind.family == LiftKind.Family.CABIN && !r.cabin(i);
        if (chair) {
            d.box(STEEL, 0, 2.2, -.36, .12, 1.7, .12);
            d.box(WOOL[r.color], 0, .33, -.02, w, .1, .58);
            d.box(k.snow > .5 && !k.ridden ? Blocks.SNOW_BLOCK : WOOL[r.color], 0, .74, -.34, w, .72, .1);
            return;
        }
        if (r.kind.family != LiftKind.Family.CABIN) {
            vehicle(d, r, i, k);
            return;
        }
        int decks = r.kind == LiftKind.CABLE_CAR ? r.decks() : 1;
        double h = r.kind == LiftKind.CABLE_CAR ? 2.5 : 2.15;
        for (int deck = 0; deck < decks; deck++) {
            d.box(PAINT[r.color], 0, deck * h + h * .25, 0, w, h * .5, l);
            d.box(k.lit ? Blocks.SEA_LANTERN : PANE, 0, deck * h + h * .74, 0, w * .98, h * .48, l * .98);
        }
        d.box(k.snow > .3 ? Blocks.SNOW_BLOCK : PAINT[r.color], 0, decks * h + .06, 0, w, .16, l);
        d.box(STEEL, 0, (top + decks * h) / 2, 0, .2, top - decks * h, .2);
    }

    // ---- Chairs --------------------------------------------------------------------------
    /** Jaws of a grip: closed on the cable, apart on the rail of a station. */
    private static void grip(Draw d, double y, double apart) {
        for (int k = -1; k <= 1; k += 2) {
            d.tilt(IRON, k * (.06 + apart * .07), y + .05, 0, .07, .24, .5, 0, 0, k * apart * 24);
        }
        d.box(STEEL, 0, y - .1, 0, .14, .1, .62);
        for (int k = -1; k <= 1; k += 2) {
            d.box(Blocks.CONCRETE.black(), .16, y - .02, k * .24, .08, .16, .16);
        }
    }

    private static void chair(Draw d, Ropeway r, double w, Look k) {
        int n = r.seats, color = r.color;
        double h = w / 2;
        if (r.kind.motion == LiftKind.Motion.FIXED) {
            d.box(IRON, 0, 3.08, 0, .16, .18, .34);
        } else {
            grip(d, 3.06, k.grip);
        }
        // The arm comes down behind the backs, so that nothing swings the chair over its riders.
        d.box(STEEL, 0, 2.96, -.18, .1, .1, .42);
        d.box(STEEL, 0, 2.25, -.38, .1, 1.5, .1);
        d.box(STEEL, 0, 1.45, -.38, w, .09, .09);
        int struts = n >= 6 ? 3 : 1;
        for (int q = -struts; q <= struts; q += 2) {
            d.box(STEEL, q * h / struts * .97, .88, -.38, .07, 1.1, .07);
        }
        for (int q = -1; q <= 1; q += 2) {
            d.box(STEEL, q * h * .97, .34, -.05, .07, .07, .68);
            d.box(STEEL, q * h * .97, .62, .12, .07, .06, .5);
        }
        for (int q = 0; q < n; q++) {
            double x = -(n - 1) * .26 + q * .52;
            d.box(WOOL[color], x, .33, -.02, .48, .1, .58);
            d.tilt(WOOL[color], x, .72, -.31, .48, .68, .09, -8, 0, 0);
            d.tilt(STEEL, x, .72, -.36, .5, .7, .03, -8, 0, 0);
        }
        if (k.snow > .05 && !k.ridden) {
            d.box(Blocks.SNOW_BLOCK, 0, .38 + k.snow * .09, -.02, w * .96, k.snow * .18, .54);
            d.box(Blocks.SNOW_BLOCK, 0, 1.5 + k.snow * .05, -.38, w, k.snow * .1, .12);
        }
        if (k.near) {
            number(d, k.number, 0, 1.18, -.44, 180, .02f);
        }
        // Safety bar and foot rests: up over the heads in the stations, down on the way.
        double ease = k.open * k.open * (3 - 2 * k.open);
        d.pose().pushPose();
        d.pose().translate(0, .95, -.3);
        d.pose().rotateDegrees(Axis.XP, (float) (ease * -105));
        d.box(Blocks.CONCRETE.yellow(), 0, 0, .68, w * .96, .06, .06);
        for (int q = -1; q <= 1; q += 2) {
            d.box(Blocks.CONCRETE.yellow(), q * h * .95, 0, .34, .05, .05, .7);
        }
        for (int q = 0; q < n; q += 2) {
            double x = -(n - 1) * .26 + q * .52 + (n > 1 ? .26 : 0);
            d.box(STEEL, x, -.5, .76, .04, 1, .04);
            d.box(STEEL, x, -1.02, .84, n > 1 ? .62 : .4, .04, .05);
        }
        if (r.cover) {
            d.tilt(GLASS[color], 0, .62, .5, w, 1.05, .03, -38, 0, 0);
            d.tilt(GLASS[color], 0, .05, .86, w, .55, .03, 0, 0, 0);
        }
        d.pose().popPose();
    }

    // ---- Drag lifts ------------------------------------------------------------------------
    /** Hanger of a drag lift; the floor of the frame is the snow, the cable is somewhere above. */
    private static void tow(Draw d, Ropeway r, Look k) {
        double top = r.hang(), low = k.ridden ? .75 : top - 1.1;
        if (r.kind == LiftKind.ROPE_TOW) {
            d.box(IRON, 0, k.ridden ? .95 : top, 0, .3, .07, .07);
            return;
        }
        boolean reel = r.kind == LiftKind.BUTTON_REEL || r.kind == LiftKind.T_BAR;
        d.box(IRON, 0, top, 0, .14, .2, .3);
        if (reel) {
            d.box(PAINT[r.color], 0, top - .32, 0, .3, .42, .42);
        }
        d.line(reel ? Blocks.CONCRETE.black() : STEEL, new Vec3(0, top - .1, 0), new Vec3(0, low, -.12), reel ? .03 : .05);
        if (r.kind == LiftKind.T_BAR) {
            d.box(Blocks.SPRUCE_PLANKS, 0, low, -.18, 1.3, .08, .1);
        } else {
            d.box(Blocks.CONCRETE.black(), 0, low, -.16, .34, .34, .05);
        }
    }

    // ---- Cabins ----------------------------------------------------------------------------
    /** Door leaves in a side wall; they slide back along the wall as the cabin enters a station. */
    private static void leaves(Draw d, Block paint, double x, double y, double h, double span, double open) {
        for (int k = -1; k <= 1; k += 2) {
            double z = k * (span / 4 + open * span * .46), out = Math.signum(x) * Math.min(1, open * 5) * .07;
            d.box(paint, x + out, y + h * .22, z, .07, h * .44, span / 2 - .02);
            d.box(PANE, x + out, y + h * .7, z, .04, h * .52, span / 2 - .06);
            d.box(paint, x + out, y + h * .97, z, .07, .08, span / 2 - .02);
        }
    }

    private static boolean door(int doors, int side) {
        // Negative x is the right-hand side.
        return doors == 2 || doors == 0 && side < 0 || doors == 1 && side > 0;
    }

    private static void cabin(Draw d, Ropeway r, double w, double l, Look k) {
        Block paint = PAINT[r.color], frame = Blocks.CONCRETE.lightGray();
        double h = 2.15, x = w / 2, z = l / 2, top = r.hang();
        hanger(d, r, w, l, h, top, k);
        d.box(STEEL, 0, .03, 0, w, .12, l);
        d.box(paint, 0, h + .08, 0, w, .14, l);
        d.box(paint, 0, h + .18, 0, w * .7, .1, l * .7);
        for (int i = -1; i <= 1; i += 2) {
            for (int j = -1; j <= 1; j += 2) {
                d.box(frame, i * (x - .05), h / 2, j * (z - .05), .1, h, .1);
            }
        }
        boolean front = r.doors == 3;
        double gate = Math.min(r.seats > 10 ? 1.7 : 1.15, l * .62);
        for (int i = -1; i <= 1; i += 2) {
            if (door(r.doors, i)) {
                leaves(d, paint, i * (x - .02), .08, h - .1, gate, k.open);
                double rest = (l - gate) / 2;
                for (int j = -1; j <= 1; j += 2) {
                    d.box(paint, i * (x - .03), .55, j * (gate / 2 + rest / 2), .06, .95, rest);
                    d.box(PANE, i * (x - .03), 1.58, j * (gate / 2 + rest / 2), .03, 1.1, rest);
                }
            } else {
                d.box(paint, i * (x - .03), .55, 0, .06, .95, l - .1);
                d.box(PANE, i * (x - .03), 1.58, 0, .03, 1.1, l - .1);
            }
        }
        for (int j = -1; j <= 1; j += 2) {
            if (front && j > 0) {
                double g = Math.min(1.2, w * .7), rest = (w - g) / 2;
                d.pose().pushPose();
                d.pose().rotateDegrees(Axis.YP, -90);
                leaves(d, paint, z - .02, .08, h - .1, g, k.open);
                d.pose().popPose();
                for (int i = -1; i <= 1; i += 2) {
                    d.box(paint, i * (g / 2 + rest / 2), .55, z - .03, rest, .95, .06);
                    d.box(PANE, i * (g / 2 + rest / 2), 1.58, z - .03, rest, 1.1, .03);
                }
                continue;
            }
            d.box(paint, 0, .55, j * (z - .03), w - .1, .95, .06);
            d.box(PANE, 0, 1.58, j * (z - .03), w - .1, 1.1, .03);
            if (r.seats <= 10) {
                d.box(Blocks.SPRUCE_PLANKS, 0, .36, j * (z - .3), w - .2, .08, .44);
                d.box(Blocks.SPRUCE_PLANKS, 0, .75, j * (z - .1), w - .2, .55, .06);
            }
        }
        if (r.seats > 10) {
            for (int j = -1; j <= 1; j++) {
                d.box(IRON, 0, 1.15, j * l * .3, .05, 2.1, .05);
            }
        }
        // Racks outside, with the skis of those who ride.
        for (int j = -1; j <= 1; j += 2) {
            d.box(STEEL, j * w * .25, .62, -z - .08, .4, .06, .1);
            if (k.ridden) {
                d.tilt(Blocks.CONCRETE.red(), j * w * .25 - .06, 1, -z - .12, .08, 1.5, .03, 4, 0, 0);
                d.tilt(Blocks.CONCRETE.red(), j * w * .25 + .06, 1, -z - .12, .08, 1.5, .03, 4, 0, 0);
            }
        }
        dress(d, w, l, h + .24, k);
    }

    /** From the roof up to the cable, or to the carriage running on the track cables. */
    private static void hanger(Draw d, Ropeway r, double w, double l, double h, double top, Look k) {
        switch (r.kind.rope) {
            case DOUBLE -> {
                // A funitel hangs from two cables far apart, which keeps it steady in the wind.
                for (int i = -1; i <= 1; i += 2) {
                    d.pose().pushPose();
                    d.pose().translate(i * w * .52, 0, 0);
                    grip(d, top, k.grip);
                    d.pose().popPose();
                    d.line(STEEL, new Vec3(i * w * .52, top - .1, 0), new Vec3(i * w * .3, h + .2, 0), .16);
                }
                d.box(STEEL, 0, h + .3, 0, w * .8, .16, .3);
            }
            case TWO, THREE -> {
                double apart = r.kind.rope == LiftKind.Rope.THREE ? .42 : 0;
                for (int i = apart > 0 ? -1 : 0; i <= 1; i += 2) {
                    d.box(STEEL, i * apart, top + .16, 0, .14, .2, l * .62);
                    for (int q = -3; q <= 3; q += 2) {
                        d.box(IRON, i * apart, top + .06, q * l * .1, .12, .24, .24);
                    }
                }
                d.box(STEEL, 0, top + .04, 0, apart * 2 + .2, .12, .3);
                d.pose().pushPose();
                d.pose().scale(.7f, .7f, .7f);
                grip(d, (top - .34) / .7, k.grip);
                d.pose().popPose();
                d.box(STEEL, 0, (top + h) / 2 + .1, 0, .18, top - h - .1, .24);
                d.box(STEEL, 0, h + .3, 0, w * .6, .1, .3);
            }
            default -> {
                grip(d, top - .04, k.grip);
                d.box(STEEL, 0, (top + h) / 2 + .03, 0, .12, top - h - .15, .12);
                d.box(STEEL, 0, h + .24, 0, w * .6, .08, .12);
            }
        }
    }

    /** Snow on the roof, lamp inside, number on the front. */
    private static void dress(Draw d, double w, double l, double roof, Look k) {
        if (k.snow > .05) {
            d.box(Blocks.SNOW_BLOCK, 0, roof + k.snow * .11, 0, w * .92, k.snow * .22, l * .92);
        }
        if (k.lit) {
            new Draw(d.pose(), d.buffers(), LightCoordsUtil.FULL_BRIGHT).box(Blocks.SEA_LANTERN, 0, roof - .28, 0, Math.min(1.1, w * .4), .05, Math.min(1.6, l * .4));
        }
        if (k.near) {
            number(d, k.number, 0, .7, l / 2 + .02, 0, .03f);
            number(d, k.number, 0, .7, -l / 2 - .02, 180, .03f);
        }
    }

    private static void number(Draw d, int n, double x, double y, double z, float yaw, float size) {
        Font f = Minecraft.getInstance().font;
        String s = String.valueOf(n);
        d.pose().pushPose();
        d.pose().translate(x, y, z);
        d.pose().rotateDegrees(Axis.YP, yaw);
        d.pose().scale(size, -size, size);
        d.buffers().text(s, -f.width(s) / 2f, -4, 0xfff4f4f4, d.pose(), d.light());
        d.pose().popPose();
    }

    private static void cableCar(Draw d, Ropeway r, double w, double l, Look k) {
        Block paint = PAINT[r.color], white = Blocks.CONCRETE.white();
        int decks = r.decks();
        double x = w / 2, z = l / 2, hang = r.hang(), top = decks * 2.5 + .05;
        // Carriage on the track cables, and the long suspension arm.
        for (int i = -1; i <= 1; i += 2) {
            d.box(STEEL, i * .3, hang + .2, 0, .14, .22, l * .75);
            for (int q = -3; q <= 3; q++) {
                d.box(IRON, i * .3, hang + .06, q * l * .11, .12, .28, .28);
            }
        }
        d.box(STEEL, 0, hang + .1, 0, .8, .2, .4);
        d.box(STEEL, 0, (hang + top) / 2 + .2, 0, .34, hang - top - .1, .34);
        for (int q = -1; q <= 1; q += 2) {
            d.line(STEEL, new Vec3(0, top + (hang - top) * .6, 0), new Vec3(0, top, q * z * .7), .16);
        }
        d.box(STEEL, 0, top + .05, 0, w * .5, .12, l * .8);
        for (int deck = 0; deck <= decks; deck++) {
            d.box(deck == decks ? paint : STEEL, 0, deck == 0 ? .02 : deck * 2.5 + .03, 0, w, .16, l);
        }
        for (int deck = 0; deck < decks; deck++) {
            double b = .1 + deck * 2.5, h = 2.34;
            Block skirt = deck == 0 ? paint : white;
            for (int i = -1; i <= 1; i += 2) {
                for (int q = -1; q <= 1; q += 2) {
                    d.box(white, i * (x - .07), b + h / 2, q * (z - .07), .14, h, .14);
                }
                wall(d, paint, skirt, i, x, b, h, l, door(r.doors, i) ? Math.min(2.2, l * .4) : 0, k.open);
            }
            for (int q = -1; q <= 1; q += 2) {
                d.pose().pushPose();
                d.pose().rotateDegrees(Axis.YP, -90 * q);
                wall(d, paint, skirt, 1, z, b, h, w, r.doors == 3 ? Math.min(2, w * .5) : 0, k.open);
                d.pose().popPose();
            }
            for (int q = -1; q <= 1; q++) {
                d.box(IRON, 0, b + 1.2, q * z * .55, .05, 2.3, .05);
            }
        }
        if (decks == 2) {
            // Stairs between the two decks.
            for (int q = 0; q < 8; q++) {
                d.box(STEEL, x - .55, .3 + q * .3, -z + .6 + q * .24, .7, .06, .26);
            }
        }
        dress(d, w, l, top + .12, k);
    }

    /** One wall of a big cabin, seen along its own length, with or without a door in the middle. */
    private static void wall(Draw d, Block paint, Block skirt, int side, double x, double b, double h, double l, double gate, double open) {
        if (gate > 0) {
            leaves(d, paint, side * (x - .03), b, h, gate, open);
        }
        double rest = gate > 0 ? (l - gate) / 2 : l - .1;
        for (int q = -1; q <= 1; q += 2) {
            if (gate <= 0 && q > 0) {
                continue;
            }
            double c = gate > 0 ? q * (gate / 2 + rest / 2) : 0, at = side * (x - .04);
            d.box(skirt, at, b + .4, c, .08, .8, rest);
            d.box(PANE, at, b + 1.45, c, .04, 1.3, rest);
            d.box(Blocks.CONCRETE.white(), at, b + 2.2, c, .08, .22, rest);
        }
    }

    // ---- On rails --------------------------------------------------------------------------
    /** Compartments one above the other, their floors level whatever the slope of the track. */
    private static void railCar(Draw d, Ropeway r, double w, double l, Look k) {
        Block paint = PAINT[r.color];
        int parts = Math.max(1, (int) Math.round(l / 3.2));
        double part = l / parts, h = 2.5, x = w / 2;
        for (int p = 0; p < parts; p++) {
            double z = -l / 2 + part * (p + .5);
            d.pose().pushPose();
            d.pose().translate(0, z * k.grip, z);
            d.box(STEEL, 0, -.12, 0, w * .8, .3, part);
            d.box(STEEL, 0, .05, 0, w, .1, part);
            d.box(paint, 0, h, 0, w, .16, part);
            for (int i = -1; i <= 1; i += 2) {
                wall(d, paint, paint, i, x, .08, h - .12, part, door(r.doors, i) || r.doors == 3 ? 1.3 : 0, k.open);
                if (p == 0 && i < 0 || p == parts - 1 && i > 0) {
                    d.box(paint, 0, .55, i * (part / 2 - .04), w - .1, .95, .08);
                    d.box(PANE, 0, 1.6, i * (part / 2 - .04), w - .1, 1.2, .04);
                }
            }
            for (int i = -1; i <= 1; i += 2) {
                d.box(Blocks.CONCRETE.black(), i * w * .32, -.3, 0, .14, .34, .5);
            }
            if (k.snow > .05) {
                d.box(Blocks.SNOW_BLOCK, 0, h + .08 + k.snow * .1, 0, w * .92, k.snow * .2, part * .96);
            }
            if (k.lit) {
                new Draw(d.pose(), d.buffers(), LightCoordsUtil.FULL_BRIGHT).box(Blocks.SEA_LANTERN, 0, h - .1, 0, .9, .05, part * .5);
            }
            d.pose().popPose();
        }
        if (k.near) {
            number(d, k.number, 0, .7 + l / 2 * k.grip, l / 2 + .03, 0, .03f);
        }
    }
}
