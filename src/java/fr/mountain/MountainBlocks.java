package fr.mountain;

import net.minecraft.world.level.block.sounds.BlockSoundSets;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

/** Two blocks high: a pole below, the sign itself above. */
abstract class TallSign extends Block {
    static final EnumProperty<Direction> FACE = BlockStateProperties.HORIZONTAL_FACING;
    static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    static final VoxelShape POLE = box(6, 0, 6, 10, 16, 10);

    TallSign() {
        super(Mountain.props().strength(.8f).noCollision().noOcclusion().pushReaction(PushReaction.POPPED).sound(BlockSoundSets.METAL));
    }

    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos p = ctx.getClickedPos();
        if (ctx.getLevel().isOutsideBuildHeight(p.above()) || !ctx.getLevel().getBlockState(p.above()).canBeReplaced(ctx)) {
            return null;
        }
        return defaultBlockState().setValue(FACE, ctx.getHorizontalDirection().getOpposite()).setValue(HALF, DoubleBlockHalf.LOWER);
    }

    public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity e, ItemStack stack) {
        l.setBlock(p.above(), s.setValue(HALF, DoubleBlockHalf.UPPER), 3);
    }

    public BlockState updateShape(BlockState s, LevelReader l, net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos p, Direction d, BlockPos q, BlockState other, net.minecraft.util.RandomSource any) {
        boolean low = s.getValue(HALF) == DoubleBlockHalf.LOWER;
        if (d == (low ? Direction.UP : Direction.DOWN) && !other.is(this)) {
            return Blocks.AIR.defaultBlockState();
        }
        return s;
    }

    public BlockState playerWillDestroy(Level l, BlockPos p, BlockState s, Player player) {
        // The drop belongs to the lower half: take it away silently in creative mode.
        if (!l.isClientSide() && player.isCreative() && s.getValue(HALF) == DoubleBlockHalf.UPPER && l.getBlockState(p.below()).is(this)) {
            l.setBlock(p.below(), Blocks.AIR.defaultBlockState(), 35);
        }
        return super.playerWillDestroy(l, p, s, player);
    }

    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return POLE;
    }

    public BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACE, r.rotate(s.getValue(FACE)));
    }
}

/** Real piste marker: a coloured disc numbered down to the valley, orange-tipped on the skier's right. */
final class PisteMarker extends TallSign {
    static final IntegerProperty COLOR = IntegerProperty.create("color", 0, 3), NUMBER = IntegerProperty.create("number", 1, 12);
    static final BooleanProperty RIGHT = BooleanProperty.create("right");

    PisteMarker() {
        registerDefaultState(defaultBlockState().setValue(FACE, Direction.SOUTH).setValue(HALF, DoubleBlockHalf.LOWER)
            .setValue(COLOR, 1).setValue(NUMBER, 1).setValue(RIGHT, false));
    }

    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACE, HALF, COLOR, NUMBER, RIGHT);
    }

    /** Click to change the number, sneak to change the colour. */
    public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getAbilities().mayBuild || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!l.isClientSide()) {
            boolean side = player.isShiftKeyDown();
            BlockState n = side ? s.cycle(COLOR) : s.cycle(NUMBER);
            BlockPos q = s.getValue(HALF) == DoubleBlockHalf.LOWER ? p.above() : p.below();
            l.setBlock(p, n, 3);
            l.setBlock(q, n.setValue(HALF, s.getValue(HALF) == DoubleBlockHalf.LOWER ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER), 3);
        }
        return InteractionResult.SUCCESS;
    }
}

/** Direction board: coloured arrow with number, name and a second line. Colour 4 is hiking yellow, 5 information. */
final class DirectionBoard extends TallSign implements EntityBlock {
    static final IntegerProperty COLOR = IntegerProperty.create("color", 0, 5);
    static final VoxelShape X = box(6, 0, -4, 10, 16, 20), Z = box(-4, 0, 6, 20, 16, 10);

    DirectionBoard() {
        registerDefaultState(defaultBlockState().setValue(FACE, Direction.SOUTH).setValue(HALF, DoubleBlockHalf.LOWER).setValue(COLOR, 1));
    }

    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACE, HALF, COLOR);
    }

    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return new BoardText(p, s);
    }

    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return s.getValue(HALF) == DoubleBlockHalf.LOWER ? POLE : s.getValue(FACE).getAxis() == Direction.Axis.X ? X : Z;
    }

    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = super.getStateForPlacement(ctx);
        var tag = Tags.of(ctx.getItemInHand());
        return s == null || tag.isEmpty() ? s : s.setValue(COLOR, Math.floorMod(tag.getIntOr("Color", 0), 6));
    }

    public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity e, ItemStack stack) {
        super.setPlacedBy(l, p, s, e, stack);
        if (l.getBlockEntity(p.above()) instanceof BoardText t) {
            var tag = Tags.of(stack);
            if (!tag.isEmpty()) {
                t.set(tag.getStringOr("Number", ""), tag.getStringOr("Name", ""), tag.getStringOr("Sub", ""), tag.getIntOr("Arrow", 0));
            } else {
                t.set("1", "Ski run", "/piste", 1);
            }
        }
    }

    /** Click to turn the arrow. */
    public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getAbilities().mayBuild || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        BlockPos q = s.getValue(HALF) == DoubleBlockHalf.LOWER ? p.above() : p;
        if (!l.isClientSide() && l.getBlockEntity(q) instanceof BoardText t) {
            t.set(t.number, t.name, t.sub, (t.arrow + 2) % 3 - 1);
        }
        return InteractionResult.SUCCESS;
    }

    static final class BoardText extends BlockEntity {
        String number = "", name = "", sub = "";
        int arrow;

        BoardText(BlockPos p, BlockState s) {
            super(Mountain.boardText, p, s);
        }

        void set(String n, String nm, String sb, int a) {
            number = n;
            name = nm;
            sub = sb;
            arrow = a;
            setChanged();
            if (level != null) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }

        static CompoundTag tag(String n, String nm, String sb, int a) {
            var t = new CompoundTag();
            t.putString("Number", n);
            t.putString("Name", nm);
            t.putString("Sub", sb);
            t.putInt("Arrow", a);
            return t;
        }

        protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput t) {
            super.saveAdditional(t);
            t.putString("Number", number);
            t.putString("Name", name);
            t.putString("Sub", sub);
            t.putInt("Arrow", arrow);
        }

        protected void loadAdditional(net.minecraft.world.level.storage.ValueInput t) {
            super.loadAdditional(t);
            number = t.getStringOr("Number", "");
            name = t.getStringOr("Name", "");
            sub = t.getStringOr("Sub", "");
            arrow = t.getIntOr("Arrow", 0);
        }

        public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider all) {
            return saveWithoutMetadata(all);
        }

        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}

/** Climbing hold bolted to a wall. Colour is the route; a big hold (bac) lets the climber rest. */
final class ClimbingHold extends Block {
    static final EnumProperty<Direction> FACE = BlockStateProperties.HORIZONTAL_FACING;
    static final IntegerProperty COLOR = IntegerProperty.create("color", 0, 5);
    static final IntegerProperty SIZE = IntegerProperty.create("size", 0, 2);
    static final String[] GRADES = {"4a", "5b", "6a", "6c", "7b", "8a"};
    static final String[] ROUTE_COLOURS = {"Yellow route", "Green route", "Blue route", "Red route", "Black route", "Pink route"};
    static final Map<Direction, VoxelShape> SHAPE = Map.of(Direction.SOUTH, box(4, 4, 0, 12, 12, 4), Direction.NORTH,
        box(4, 4, 12, 12, 12, 16),
        Direction.EAST, box(0, 4, 4, 4, 12, 12), Direction.WEST, box(12, 4, 4, 16, 12, 12));

    ClimbingHold() {
        super(Mountain.props().strength(.5f).noCollision().noOcclusion().pushReaction(PushReaction.POPPED).sound(BlockSoundSets.STONE));
        registerDefaultState(defaultBlockState().setValue(FACE, Direction.SOUTH).setValue(COLOR, 0).setValue(SIZE, 1));
    }

    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACE, COLOR, SIZE);
    }

    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE.get(s.getValue(FACE));
    }

    public boolean canSurvive(BlockState s, LevelReader l, BlockPos p) {
        BlockPos q = p.relative(s.getValue(FACE).getOpposite());
        return l.getBlockState(q).isFaceSturdy(l, q, s.getValue(FACE));
    }

    public BlockState updateShape(BlockState s, LevelReader l, net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos p, Direction d, BlockPos q, BlockState o, net.minecraft.util.RandomSource any) {
        return d == s.getValue(FACE).getOpposite() && !canSurvive(s, l, p) ? Blocks.AIR.defaultBlockState() : s;
    }

    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction d = ctx.getClickedFace();
        if (d.getAxis().isVertical()) {
            return null;
        }
        // Continue the route already on the wall.
        int color = 0;
        double best = 99;
        for (BlockPos q : BlockPos.betweenClosed(ctx.getClickedPos().offset(-3, -4, -3), ctx.getClickedPos().offset(3, 3, 3))) {
            BlockState o = ctx.getLevel().getBlockState(q);
            if ((o.is(this) || o.getBlock() instanceof AutoBelay) && q.distSqr(ctx.getClickedPos()) < best) {
                best = q.distSqr(ctx.getClickedPos());
                color = o.getValue(COLOR);
            }
        }
        BlockState s = defaultBlockState().setValue(FACE, d).setValue(COLOR, color);
        return s.canSurvive(ctx.getLevel(), ctx.getClickedPos()) ? s : null;
    }

    /** Bare hand: next size, sneaking: next colour. */
    public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getAbilities().mayBuild || !player.getMainHandItem().isEmpty() || !player.isCreative() && !player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (!l.isClientSide()) {
            l.setBlock(p, player.isShiftKeyDown() ? s.cycle(COLOR) : s.cycle(SIZE), 3);
        }
        return InteractionResult.SUCCESS;
    }

    public BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACE, r.rotate(s.getValue(FACE)));
    }
}

/** Auto-belay at the foot of a route: right click to clip in and climb the holds of its colour. */
final class AutoBelay extends Block {
    static final EnumProperty<Direction> FACE = BlockStateProperties.HORIZONTAL_FACING;
    static final IntegerProperty COLOR = ClimbingHold.COLOR;
    static final Map<Direction, VoxelShape> SHAPE = Map.of(Direction.SOUTH, box(3, 2, 0, 13, 14, 5), Direction.NORTH,
        box(3, 2, 11, 13, 14, 16),
        Direction.EAST, box(0, 2, 3, 5, 14, 13), Direction.WEST, box(11, 2, 3, 16, 14, 13));

    AutoBelay() {
        super(Mountain.props().strength(1.2f).noCollision().noOcclusion().sound(BlockSoundSets.METAL).lightLevel(s -> 6));
        registerDefaultState(defaultBlockState().setValue(FACE, Direction.SOUTH).setValue(COLOR, 0));
    }

    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACE, COLOR);
    }

    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE.get(s.getValue(FACE));
    }

    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction d = ctx.getClickedFace();
        return d.getAxis().isVertical() ? null : defaultBlockState().setValue(FACE, d);
    }

    public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown() && player.isCreative() && player.getMainHandItem().isEmpty()) {
            if (!l.isClientSide()) {
                l.setBlock(p, s.cycle(COLOR), 3);
            }
        } else if (player instanceof ServerPlayer sp) {
            RopeParty.climb(sp, p, s);
        }
        return InteractionResult.SUCCESS;
    }

    public BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACE, r.rotate(s.getValue(FACE)));
    }
}

/** Double-bolt anchor on a ledge. Right click to rig the rope and abseil over the edge it faces. */
final class AbseilAnchor extends Block {
    static final EnumProperty<Direction> FACE = BlockStateProperties.HORIZONTAL_FACING;
    static final VoxelShape SHAPE = box(4, 0, 4, 12, 14, 12);

    AbseilAnchor() {
        super(Mountain.props().strength(1.5f).noCollision().noOcclusion().sound(BlockSoundSets.CHAIN).lightLevel(s -> 5));
        registerDefaultState(defaultBlockState().setValue(FACE, Direction.SOUTH));
    }

    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACE);
    }

    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACE, ctx.getHorizontalDirection());
    }

    public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            RopeParty.abseil(sp, p, s.getValue(FACE));
        }
        return InteractionResult.SUCCESS;
    }

    public BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACE, r.rotate(s.getValue(FACE)));
    }
}

/** Boarding gate of a lift station. */
final class LiftGate extends Block {
    static final EnumProperty<Direction> FACE = BlockStateProperties.HORIZONTAL_FACING;
    static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    static final VoxelShape SHAPE = box(2, 0, 2, 14, 16, 14);

    LiftGate() {
        super(Mountain.props().strength(2).noOcclusion().sound(BlockSoundSets.METAL).lightLevel(s -> 10));
        registerDefaultState(defaultBlockState().setValue(FACE, Direction.SOUTH).setValue(OPEN, false));
    }

    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACE, OPEN);
    }

    /** The card was read: the arms fold away for two seconds. */
    static void swing(Level l, BlockPos p) {
        BlockState s = l.getBlockState(p);
        if (s.getBlock() instanceof LiftGate g && !s.getValue(OPEN)) {
            l.setBlock(p, s.setValue(OPEN, true), 2);
            l.scheduleTick(p, g, 40);
        }
    }

    public void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
        if (s.getValue(OPEN)) {
            l.setBlock(p, s.setValue(OPEN, false), 2);
        }
    }

    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACE, ctx.getHorizontalDirection().getOpposite());
    }

    public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            LiftGates.ask(sp, p);
        }
        return InteractionResult.SUCCESS;
    }

    public BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACE, r.rotate(s.getValue(FACE)));
    }
}

/** Ticket machine: sells the passes. */
final class TicketMachine extends Block {
    static final EnumProperty<Direction> FACE = BlockStateProperties.HORIZONTAL_FACING;

    TicketMachine() {
        super(Mountain.props().strength(2).noOcclusion().sound(BlockSoundSets.METAL).lightLevel(s -> 9));
        registerDefaultState(defaultBlockState().setValue(FACE, Direction.SOUTH));
    }

    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACE);
    }

    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return box(1, 0, 1, 15, 16, 15);
    }

    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACE, ctx.getHorizontalDirection().getOpposite());
    }

    public BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACE, r.rotate(s.getValue(FACE)));
    }

    public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (l.isClientSide()) {
            SkiPass.shop.accept(p);
        }
        return InteractionResult.SUCCESS;
    }
}

/** Helipad: drops the skier on the top of the nearest big mountain. */
final class Helipad extends Block {
    Helipad() {
        super(Mountain.like(Blocks.CONCRETE.yellow()).lightLevel(s -> 8));
    }

    public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            Travel.heliski(sp);
        }
        return InteractionResult.SUCCESS;
    }
}

/** Water-polished rock: canyoneers sit down and slide. */
final class WaterSlide extends SnowLayerBlock {
    WaterSlide() {
        super(Mountain.like(Blocks.PRISMARINE).friction(.989f).noOcclusion().sound(BlockSoundSets.WET_GRASS));
    }

    public boolean isRandomlyTicking(BlockState s) {
        return false;
    }

    public void randomTick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
    }

    public boolean canSurvive(BlockState s, LevelReader l, BlockPos p) {
        return true;
    }

    public void animateTick(BlockState s, Level l, BlockPos p, RandomSource r) {
        if (r.nextInt(3) == 0) {
            l.addParticle(net.minecraft.core.particles.ParticleTypes.SPLASH, p.getX() + r.nextDouble(),
                p.getY() + s.getValue(LAYERS) / 8.0 + .05, p.getZ() + r.nextDouble(), 0, .05, 0);
        }
    }
}

/** Safety net along the courses: stops a fall without hurting. */
final class SafetyNet extends FenceBlock {
    SafetyNet() {
        super(Mountain.like(Blocks.OAK_FENCE).sound(BlockSoundSets.WOOL).noOcclusion());
    }
}
