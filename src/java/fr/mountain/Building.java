package fr.mountain;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;

/**
 * Builder in a local frame: x across, z towards the door or the slope, y 0 the floor, level with the
 * ground outside. Rotated by dir and clipped to one chunk, so every chunk builds exactly its share.
 */
final class Building {
    static final Direction N = Direction.NORTH, S = Direction.SOUTH, E = Direction.EAST, W = Direction.WEST;
    final WorldGenLevel level;
    final int x0, z0, ox, oy, oz, dir;
    final long seed;
    /** Roofs of snowy places carry their load of snow. */
    final boolean snowy;
    /** Local materials and colours, null for the plain ones. */
    Style style;
    private final Set<BlockPos> joints = new LinkedHashSet<>();
    /** Ground of the place, when it is not one of our mountains, and what is told of every block changed; null for both in the generation. */
    private java.util.function.IntBinaryOperator land;
    private Notes notes;

    /** Told of every block that takes the place of another. */
    interface Notes {
        void changed(BlockPos p, BlockState was, BlockState now);
    }

    /** Work done in a world being played: no chunk limits it, and it is written down so that it can be undone. */
    static Building live(net.minecraft.server.level.ServerLevel level, BlockPos floor, int dir, boolean snowy, java.util.function.IntBinaryOperator land, Notes notes) {
        Building b = new Building(level, floor, dir, snowy);
        b.land = land;
        b.notes = notes;
        return b;
    }

    private Building(WorldGenLevel level, BlockPos floor, int dir, boolean snowy) {
        this.level = level;
        x0 = z0 = 0;
        ox = floor.getX();
        oy = floor.getY();
        oz = floor.getZ();
        this.dir = dir & 3;
        seed = 0;
        this.snowy = snowy;
    }

    private int land(int x, int z) {
        return land == null ? Landmarks.ground(seed, x, z) : land.applyAsInt(x, z);
    }

    Building(WorldGenLevel level, int x0, int z0, int ox, int oy, int oz, int dir, long seed) {
        this.level = level;
        this.x0 = x0;
        this.z0 = z0;
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        this.dir = dir & 3;
        this.seed = seed;
        boolean snow = false;
        if (ox != 0 || oz != 0) {
            var a = Alps.sample(seed, ox, oz);
            snow = a.ground() >= a.snow() || a.surface() == Alps.Surface.PLAZA;
        }
        snowy = snow;
    }

    BlockPos at(int x, int y, int z) {
        return switch (dir) {
            case 1 -> new BlockPos(ox - z, oy + y, oz + x);
            case 2 -> new BlockPos(ox - x, oy + y, oz - z);
            case 3 -> new BlockPos(ox + z, oy + y, oz - x);
            default -> new BlockPos(ox + x, oy + y, oz + z);
        };
    }

    double hash(int x, int z) {
        return Alps.hash(seed ^ ox * 31L ^ oz * 17L, x, z);
    }

    boolean in(BlockPos p) {
        return (land != null || p.getX() >= x0 && p.getX() < x0 + 16 && p.getZ() >= z0 && p.getZ() < z0 + 16) && !level.isOutsideBuildHeight(p);
    }

    /** Width added to the banks round what is built in a world being played. */
    static final int BANK = 6;

    private static boolean joins(BlockState s) {
        var b = s.getBlock();
        return b instanceof CrossCollisionBlock || b instanceof WallBlock || b instanceof StairBlock;
    }

    void raw(BlockPos p, BlockState s) {
        if (!in(p)) {
            return;
        }
        if (!snowy && s.is(Mountain.piste)) {
            s = Blocks.SMOOTH_STONE.defaultBlockState();
        }
        if (!snowy && oy != 0 && (s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.SNOW))) {
            // Below the snow line the same places stand on grass, under bare roofs.
            if (p.getY() > oy) {
                return;
            }
            s = (p.getY() == oy ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState();
        }
        if (style != null) {
            s = style.of(s);
        }
        if (notes != null) {
            BlockState was = level.getBlockState(p);
            if (was == s) {
                return;
            }
            notes.changed(p, was, s);
        }
        level.setBlock(p, s, 2);
        if (joins(s)) {
            joints.add(p);
        }
    }

    void put(BlockPos p, BlockState s) {
        raw(p, s.rotate(Landmarks.ROT[dir]));
    }

    void set(int x, int y, int z, BlockState s) {
        put(at(x, y, z), s);
    }

    void set(int x, int y, int z, Block b) {
        set(x, y, z, b.defaultBlockState());
    }

    /** Fences, panes, walls and stairs take their final shape once everything stands, across chunk borders too. */
    void finish() {
        Set<BlockPos> all = new LinkedHashSet<>(joints);
        for (BlockPos p : joints) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos q = p.relative(d);
                if (!in(q) && joins(level.getBlockState(q))) {
                    all.add(q);
                }
            }
        }
        for (BlockPos p : all) {
            BlockState s = level.getBlockState(p);
            if (!joins(s)) {
                continue;
            }
            BlockState n = Block.updateFromNeighbourShapes(s, level, p);
            if (n != s) {
                level.setBlock(p, n, 2);
            }
        }
    }

    void box(int x1, int y1, int z1, int x2, int y2, int z2, BlockState s) {
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    set(x, y, z, s);
                }
            }
        }
    }

    void box(int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
        box(x1, y1, z1, x2, y2, z2, b.defaultBlockState());
    }

    void walls(int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    if (x == x1 || x == x2 || z == z1 || z == z2) {
                        set(x, y, z, b);
                    }
                }
            }
        }
    }

    void corners(int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
        for (int x : new int[] {x1, x2}) {
            for (int z : new int[] {z1, z2}) {
                box(x, y1, z, x, y2, z, b);
            }
        }
    }

    void clear(int x1, int y1, int z1, int x2, int y2, int z2) {
        box(x1, y1, z1, x2, y2, z2, Blocks.AIR);
    }

    int ground(int x, int z) {
        BlockPos p = at(x, 0, z);
        return land(p.getX(), p.getZ());
    }

    /**
     * Levels the plot at floor height and grades the slope around it, one step a block over `skirt` blocks,
     * so that the door always opens on the ground and no wall of earth or snow stands against the house.
     */
    void plot(int x1, int z1, int x2, int z2, int skirt, int height, Block base) {
        // On ground that nothing has shaped beforehand, longer banks.
        skirt = land == null ? skirt : skirt + BANK;
        for (int x = x1 - skirt; x <= x2 + skirt; x++) {
            for (int z = z1 - skirt; z <= z2 + skirt; z++) {
                BlockPos p = at(x, 0, z);
                if (!in(p)) {
                    continue;
                }
                int g = land(p.getX(), p.getZ());
                int d = Math.max(Math.max(x1 - x, x - x2), Math.max(z1 - z, z - z2));
                int hi = oy + Math.max(0, d), lo = oy - Math.max(0, d), y = Math.max(lo, Math.min(hi, g));
                BlockPos top = new BlockPos(p.getX(), g, p.getZ());
                BlockState skin = level.getBlockState(top);
                if (!skin.getFluidState().isEmpty() || skin.isAir()) {
                    skin = base.defaultBlockState();
                }
                for (int q = g + 1; q <= y; q++) {
                    raw(top.atY(q), q == y ? skin : base.defaultBlockState());
                }
                if (g > y) {
                    raw(top.atY(y), skin);
                }
                boolean white = land != null && d > 0 && y != g && level.getBlockState(top.above()).is(Blocks.SNOW);
                int above = d <= 0 ? oy + height : Math.max(g + 3, y + 3);
                for (int q = y + 1; q <= above; q++) {
                    if (!level.getBlockState(top.atY(q)).isAir()) {
                        raw(top.atY(q), Blocks.AIR.defaultBlockState());
                    }
                }
                if (white) {
                    raw(top.atY(y + 1), Blocks.SNOW.defaultBlockState());
                }
            }
        }
    }

    /** Place on the natural ground of a column, ly blocks above it. */
    void onGround(int x, int ly, int z, BlockState s) {
        BlockPos p = at(x, 0, z);
        put(p.atY(ground(x, z) + ly), s);
    }

    void onGround(int x, int ly, int z, Block b) {
        onGround(x, ly, z, b.defaultBlockState());
    }

    // ---- Pieces --------------------------------------------------------------
    void door(int x, int y, int z, Direction face, Block door) {
        var s = door.defaultBlockState().setValue(DoorBlock.FACING, face.getOpposite());
        set(x, y, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(x, y + 1, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    void doors(int x, int y, int z, Block door) {
        for (int k = 0; k < 2; k++) {
            var s = door.defaultBlockState().setValue(DoorBlock.FACING, N).setValue(DoorBlock.HINGE,
                k == 0 ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT);
            set(x + k, y, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
            set(x + k, y + 1, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }
    }

    void bed(int x, int y, int z, Direction head, Block bed) {
        var s = bed.defaultBlockState().setValue(BedBlock.FACING, head);
        set(x, y, z, s.setValue(BedBlock.PART, BedPart.FOOT));
        set(x + head.getStepX(), y, z + head.getStepZ(), s.setValue(BedBlock.PART, BedPart.HEAD));
    }

    /** face is the high side of the step, the back of a seat. */
    void stairs(int x, int y, int z, Block b, Direction face) {
        set(x, y, z, b.defaultBlockState().setValue(StairBlock.FACING, face));
    }

    void facing(int x, int y, int z, Block b, Direction face) {
        var s = b.defaultBlockState();
        set(x, y, z, s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? s.setValue(BlockStateProperties.HORIZONTAL_FACING, face)
            : s.setValue(BlockStateProperties.FACING, face));
    }

    void log(int x, int y, int z, Block b, Direction.Axis a) {
        set(x, y, z, b.defaultBlockState().setValue(RotatedPillarBlock.AXIS, a));
    }

    void slab(int x, int y, int z, Block b, boolean top) {
        set(x, y, z, b.defaultBlockState().setValue(SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM));
    }

    /** Hanging shop sign with its name. */
    void shopSign(int x, int y, int z, Direction face, String name) {
        set(x, y, z, Outbuildings.facing("shop_sign", face));
        if (in(at(x, y, z)) && level.getBlockEntity(at(x, y, z)) instanceof Fittings.FittingEntity e) {
            e.text = name;
        }
    }

    /** Rack with somebody's skis in it. */
    void rack(int x, int y, int z, Direction face, String... gear) {
        set(x, y, z, Outbuildings.facing("ski_rack", face));
        if (in(at(x, y, z)) && level.getBlockEntity(at(x, y, z)) instanceof Fittings.FittingEntity e) {
            for (int k = 0; k < gear.length; k++) {
                if (!gear[k].isEmpty()) {
                    e.items.set(k * 2 % 3, new net.minecraft.world.item.ItemStack(Mountain.items.get(gear[k])));
                }
            }
        }
    }

    void lamp(int x, int y, int z) {
        set(x, y, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    void table(int x, int y, int z) {
        set(x, y, z, Blocks.SPRUCE_FENCE);
        set(x, y + 1, z, Blocks.SPRUCE_PRESSURE_PLATE);
    }

    void shutter(int x, int y, int z, Direction face, Block b) {
        set(x, y, z, b.defaultBlockState().setValue(TrapDoorBlock.FACING, face).setValue(TrapDoorBlock.OPEN, true));
    }

    /** Fire of a real chimney whose smoke comes out above the roof. */
    void hearth(int x, int z, Direction open, int top) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean front = dx == open.getStepX() && dz == open.getStepZ() || dx == 0 && dz == 0;
                boolean along = open.getAxis() == Direction.Axis.Z ? dz == 0 : dx == 0;
                if (front && dx == 0 && dz == 0) {
                    set(x, 0, z, Blocks.HAY_BLOCK);
                    set(x, 1, z, Blocks.CAMPFIRE);
                    for (int y = 2; y < top; y++) {
                        set(x, y, z, Blocks.AIR);
                    }
                } else if (along) {
                    for (int y = 1; y <= 3; y++) {
                        set(x + dx, y, z + dz, Blocks.BRICKS);
                    }
                }
            }
        }
        for (int y = 4; y <= top; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if ((dx == 0) != (dz == 0)) {
                        set(x + dx, y, z + dz, Blocks.BRICKS);
                    }
                }
            }
        }
        set(x, top + 1, z, Mountain.blocks.get("chimney"));
        set(x + open.getStepX(), 3, z + open.getStepZ(), Blocks.BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        for (Direction d : new Direction[] {open.getOpposite()}) {
            for (int y = 1; y < 4; y++) {
                set(x + d.getStepX(), y, z + d.getStepZ(), Blocks.BRICKS);
            }
        }
    }

    void chest(int x, int y, int z, Direction face, String table) {
        BlockPos p = at(x, y, z);
        if (!in(p)) {
            return;
        }
        level.setBlock(p, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, face).rotate(Landmarks.ROT[dir]), 2);
        net.minecraft.world.RandomizableContainer.setBlockEntityLootTable(level, RandomSource.create(seed ^ p.asLong()), p,
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, Mountain.id("chests/" + table)));
    }

    void sign(int x, int y, int z, Direction face, DyeColor color, String... lines) {
        set(x, y, z, Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, face));
        text(at(x, y, z), color, lines);
    }

    void post(int x, int y, int z, int rotation, DyeColor color, String... lines) {
        set(x, y, z, Blocks.SPRUCE_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, rotation));
        text(at(x, y, z), color, lines);
    }

    void text(BlockPos p, DyeColor color, String... lines) {
        if (!in(p) || !(level.getBlockEntity(p) instanceof SignBlockEntity sign)) {
            return;
        }
        var t = SignText.EMPTY.asMutable().setColor(color).setTextGlowing(true);
        for (int i = 0; i < Math.min(4, lines.length); i++) {
            t.setLine(i, T.of(lines[i]));
        }
        // Through NBT: setText would notify a level that does not exist yet during generation.
        var all = level.registryAccess();
        var tag = new net.minecraft.nbt.CompoundTag();
        var encoded = SignText.CODEC.encodeStart(all.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), t.asImmutable()).result();
        if (encoded.isEmpty()) {
            return;
        }
        tag.put("front_text", encoded.get());
        tag.put("back_text", encoded.get().copy());
        tag.putBoolean("is_waxed", true);
        Tags.load(sign, tag, all);
    }

    /** Direction board standing at a world position. */
    void board(BlockPos p, Direction face, int color, String number, String name, String sub, int arrow) {
        if (!in(p)) {
            return;
        }
        var s = Mountain.blocks.get("direction_board").defaultBlockState().setValue(TallSign.FACE, face)
            .setValue(DirectionBoard.COLOR, color).rotate(Landmarks.ROT[dir]);
        if (notes != null) {
            notes.changed(p, level.getBlockState(p), s);
            notes.changed(p.above(), level.getBlockState(p.above()), s);
        }
        level.setBlock(p, s, 2);
        level.setBlock(p.above(), s.setValue(TallSign.HALF, DoubleBlockHalf.UPPER), 2);
        if (level.getBlockEntity(p.above()) instanceof DirectionBoard.BoardText t) {
            Tags.load(t, DirectionBoard.BoardText.tag(number, name, sub, arrow), level.registryAccess());
        }
    }

    void board(int x, int y, int z, Direction face, int color, String number, String name, String sub, int arrow) {
        board(at(x, y, z), face, color, number, name, sub, arrow);
    }

    private boolean spot(BlockPos p) {
        return in(p);
    }

    void mannequin(int x, int y, int z, float turn, String... pieces) {
        BlockPos p = at(x, y, z);
        if (!spot(p)) {
            return;
        }
        var e = EntityTypes.ARMOR_STAND.create(level.getLevel(), net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
        if (e == null) {
            return;
        }
        e.snapTo(p.getX() + .5, p.getY(), p.getZ() + .5, Landmarks.FACE[dir].toYRot() + turn, 0);
        for (String s : pieces) {
            ItemStack k = new ItemStack(Mountain.items.get(s));
            e.setItemSlot(e.getEquipmentSlotForItem(k), k);
        }
        level.addFreshEntity(e);
    }

    /** A mount left there for whoever wants it. */
    void ride(String gear, int x, int y, int z) {
        BlockPos p = at(x, y, z);
        if (!in(p)) {
            return;
        }
        level.addFreshEntity(Ride.create(level.getLevel(), new ItemStack(Mountain.items.get(gear)), p.getX() + .5, p.getY(), p.getZ() + .5,
            Landmarks.FACE[dir].toYRot()));
    }

    void mob(EntityType<? extends Mob> type, int x, int y, int z) {
        animal(type, x, y, z);
    }

    void animal(EntityType<? extends Mob> type, int x, int y, int z) {
        BlockPos p = at(x, y, z);
        if (!spot(p)) {
            return;
        }
        Mob e = type.create(level.getLevel(), net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
        if (e == null) {
            return;
        }
        e.snapTo(p.getX() + .5, p.getY(), p.getZ() + .5, (float) (hash(x, z) * 180), 0);
        e.finalizeSpawn(level, level.getCurrentDifficultyAt(p), net.minecraft.world.entity.EntitySpawnReason.STRUCTURE, null);
        e.setPersistenceRequired();
        level.addFreshEntity(e);
    }

    // ---- Roofs ----------------------------------------------------------------
    private Block tile(Block stair) {
        return snowy ? Mountain.blocks.get((style == null ? "snowy" : style.roof) + "_roof") : stair;
    }

    private Block ridge(Block slab) {
        return snowy ? Mountain.blocks.get((style == null ? "snowy" : style.roof) + "_roof_slab") : slab;
    }

    /** Gable roof, ridge along x. */
    void roof(int x1, int x2, int z1, int z2, int base, Block stair, Block slab, Block gable) {
        stair = tile(stair);
        slab = ridge(slab);
        int half = (z2 - z1 + 2) / 2;
        for (int t = 0; t < half + 1; t++) {
            int a = z1 - 1 + t, c = z2 + 1 - t;
            if (a > c) {
                break;
            }
            for (int x = x1 - 1; x <= x2 + 1; x++) {
                if (a == c) {
                    set(x, base + t, a, slab);
                    continue;
                }
                stairs(x, base + t, a, stair, S);
                stairs(x, base + t, c, stair, N);
            }
            for (int z = a + 1; z < c; z++) {
                set(x1, base + t, z, gable);
                set(x2, base + t, z, gable);
                for (int x = x1 + 1; x < x2; x++) {
                    set(x, base + t, z, Blocks.AIR);
                }
            }
        }
    }

    /** Gable roof, ridge along z: the broad front of an alpine chalet, with deep eaves. */
    void front(int x1, int x2, int z1, int z2, int base, int eaves, Block stair, Block slab, Block gable) {
        stair = tile(stair);
        slab = ridge(slab);
        for (int t = 0;; t++) {
            int a = x1 - 1 + t, c = x2 + 1 - t;
            if (a > c) {
                break;
            }
            for (int z = z1 - 1; z <= z2 + eaves; z++) {
                if (a == c) {
                    set(a, base + t, z, slab);
                    continue;
                }
                stairs(a, base + t, z, stair, E);
                stairs(c, base + t, z, stair, W);
            }
            for (int x = a + 1; x < c; x++) {
                set(x, base + t, z1, gable);
                set(x, base + t, z2, gable);
                for (int z = z1 + 1; z < z2; z++) {
                    set(x, base + t, z, Blocks.AIR);
                }
            }
        }
    }

    // ---- Climbing ---------------------------------------------------------------
    void hold(int x, int y, int z, int color, int size) {
        set(x, y, z, Mountain.blocks.get("climbing_hold").defaultBlockState().setValue(ClimbingHold.FACE, S)
            .setValue(ClimbingHold.COLOR, color).setValue(ClimbingHold.SIZE, size));
    }

    /**
     * Bolts a route on a wall facing +z: belay at its foot, holds every couple of blocks, resting jugs on the
     * easy grades, and gaps to be leapt from 6c up. z is the free cell in front of the wall at each height.
     */
    void route(int x, int foot, int top, int color, int width, java.util.function.IntUnaryOperator z) {
        set(x, foot, z.applyAsInt(foot),
            Mountain.blocks.get("auto_belay").defaultBlockState().setValue(AutoBelay.FACE, S).setValue(AutoBelay.COLOR, color));
        int cx = x + 1, y = foot + 2, n = 0, side = 1;
        hold(cx, y, z.applyAsInt(y), color, 2);
        while (y < top) {
            n++;
            double r = hash(x * 7 + n, color) * .5 + .5;
            // Every fifth move of a hard route is a dyno.
            boolean leap = color >= 3 && n % 5 == 3 && y + 4 <= top;
            int dy = leap ? 3 : r < .55 ? 2 : 1, dx = leap ? side * 2 : dy == 2 ? (int) (r * 4) % 2 * side : side * 2;
            if (Math.abs(cx + dx - x) > width) {
                side = -side;
                dx = -dx;
            }
            if (r > .6) {
                side = -side;
            }
            y = Math.min(top, y + dy);
            cx += dx;
            int size = y == top ? 2 : color <= 1 ? r < .4 ? 2 : 1 : color <= 3 ? (n % 4 == 0 ? 2 : r < .5 ? 1 : 0) : n % 6 == 0 ? 2 : 0;
            hold(cx, y, z.applyAsInt(y), color, size);
        }
    }
}
