package fr.mountain;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.*;

/** Groomed snow in eighths, so runs, kickers and the jump in-run stay smooth. Never melts. */
final class Layer extends SnowLayerBlock {
    Layer() {
        super(Mountain.like(Blocks.SNOW).strength(.4f));
    }

    public boolean isRandomlyTicking(BlockState state) {
        return false;
    }

    /** Natural snow is barred from groomed ground by a tag; this layer is made to lie on it. */
    @SuppressWarnings("deprecation")
    public boolean canSurvive(BlockState s, net.minecraft.world.level.LevelReader l, BlockPos p) {
        BlockPos q = p.below();
        BlockState on = l.getBlockState(q);
        return Block.isFaceFull(on.getCollisionShape(l, q), Direction.UP)
            || on.getBlock() instanceof SnowLayerBlock && on.getValue(LAYERS) == 8;
    }

    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
    }
}

/** Freestyle rail or box, slid on along its axis. */
final class Rail extends Block {
    static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    static final VoxelShape X = box(0, 0, 6, 16, 8, 10), Z = box(6, 0, 0, 10, 8, 16);

    Rail() {
        super(Mountain.like(Blocks.IRON_BARS).strength(1.2f).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(AXIS, Direction.Axis.Z));
    }

    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(AXIS);
    }

    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(AXIS, ctx.getHorizontalDirection().getAxis());
    }

    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return s.getValue(AXIS) == Direction.Axis.X ? X : Z;
    }

    public BlockState rotate(BlockState s, Rotation r) {
        return r == Rotation.CLOCKWISE_90 || r == Rotation.COUNTERCLOCKWISE_90
            ? s.setValue(AXIS, s.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X)
            : s;
    }
}
