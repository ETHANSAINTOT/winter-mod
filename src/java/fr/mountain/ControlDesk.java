package fr.mountain;

import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.item.ItemStack;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Desk of the attendant: opens the controls of the lift whose station stands around it. */
final class ControlDesk extends Block {
    static final int REACH = 26;
    static final EnumProperty<Direction> FACE = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape SHAPE = box(1, 0, 1, 15, 15, 15);
    /** Opens the screen; filled in by the client. */
    static Consumer<Ropeway> open = w -> {
    };
    /** Opens the screens of the whole resort. */
    static Consumer<BlockPos> room = p -> {
    };
    private final boolean whole;

    /** A desk runs one lift; the wall of screens of a control room, the whole resort. */
    ControlDesk(boolean whole) {
        super(Mountain.props().strength(2).sound(BlockSoundSets.METAL).noOcclusion().lightLevel(s -> 6));
        this.whole = whole;
        registerDefaultState(defaultBlockState().setValue(FACE, Direction.SOUTH));
    }

    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACE);
    }

    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACE, ctx.getHorizontalDirection().getOpposite());
    }

    public BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACE, r.rotate(s.getValue(FACE)));
    }

    /** The lift with the nearest station, built or generated. */
    static Ropeway lift(Level l, BlockPos p) {
        Ropeway best = null;
        double near = REACH;
        for (Ropeway w : LiftNetwork.around(l, p.getX() + .5, p.getZ() + .5, REACH)) {
            for (LiftTrack.Head h : w.heads) {
                double d = Math.hypot(h.x() - p.getX() - .5, h.z() - p.getZ() - .5);
                if (h.station() && d < near && Math.abs(h.y() - p.getY()) < 20) {
                    near = d;
                    best = w;
                }
            }
        }
        return best;
    }

    public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (whole || player.isShiftKeyDown()) {
            if (l.isClientSide()) {
                room.accept(p);
            }
            return InteractionResult.SUCCESS;
        }
        Ropeway w = lift(l, p);
        if (l.isClientSide() && w != null) {
            open.accept(w);
        } else if (w == null && player instanceof ServerPlayer sp) {
            Mountain.info(sp, "No lift station around this desk");
        }
        return InteractionResult.SUCCESS;
    }
}
