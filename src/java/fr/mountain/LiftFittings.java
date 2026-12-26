package fr.mountain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Equipment of the lifts: tubes, electric cabinets, garage rails. */
final class LiftFittings {
    private LiftFittings() {
    }

    // ---- Lifts ---------------------------------------------------------------------------
    /** Tube of a pylon: click one with more of them in hand and the mast grows from the top. */
    static final class Tube extends Block {
        Tube() {
            super(Fittings.metal());
        }

        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return Block.box(4, 0, 4, 12, 16, 12);
        }

        public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            ItemStack in = player.getItemInHand(hand);
            if (!in.is(asItem())) {
                return InteractionResult.PASS;
            }
            BlockPos.MutableBlockPos top = p.mutable();
            while (l.getBlockState(top).is(this)) {
                top.move(Direction.UP);
            }
            if (l.isOutsideBuildHeight(top) || !l.getBlockState(top).canBeReplaced() || !l.mayInteract(player, top)) {
                return InteractionResult.FAIL;
            }
            if (!l.isClientSide()) {
                l.setBlock(top, defaultBlockState(), 3);
                l.playSound(null, top, Noise.of("block.metal.place"), SoundSource.BLOCKS, 1, .9f);
                if (!player.isCreative()) {
                    in.shrink(1);
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** What the nearest lift draws from the grid, and its main switch. */
    static final class Cabinet extends Fittings.Fixed {
        Cabinet() {
            super(Fittings.metal(), true, 1, 0, 0, 15, 16, 8);
        }

        public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (player instanceof ServerPlayer sp && l instanceof ServerLevel sl) {
                Ropeway w = nearest(sl, p, 40);
                if (w == null) {
                    Mountain.info(sp, "No lift around here");
                } else if (sp.isShiftKeyDown() && LiftNetwork.mayRun(sp, w)) {
                    LiftNetwork.change(sl, w, c -> c.service.stopped = !c.service.stopped);
                    Ropeway now = LiftNetwork.of(sl).lifts.get(w.id);
                    Mountain.info(sp, w.name + " • " + (now != null && now.service.stopped ? "Main switch off" : "Main switch on"));
                } else {
                    double rate = w.speed <= 0 ? 0 : w.clock.target() / w.speed;
                    Mountain.info(sp,
                        w.name + " • " + T.pack("%s kW", Math.round(ControlRoom.power(w, LiftNetwork.of(sl).aboard(w), rate))));
                }
            }
            return InteractionResult.SUCCESS;
        }

        static Ropeway nearest(ServerLevel l, BlockPos p, double range) {
            Ropeway best = null;
            double least = range;
            for (Ropeway w : LiftNetwork.around(l, p.getX(), p.getZ(), range)) {
                for (LiftTrack.Head h : w.heads) {
                    double d = Math.sqrt(p.distToCenterSqr(h.x(), h.y(), h.z()));
                    if (h.station() && d < least) {
                        least = d;
                        best = w;
                    }
                }
            }
            return best;
        }
    }

    /** Rail of a garage, with or without a vehicle parked under it. */
    static final class GarageRail extends Fittings.Fixed implements Fittings.Working {
        GarageRail() {
            super(Fittings.metal(), true, 6, 11, 0, 10, 16, 16);
            registerDefaultState(defaultBlockState().setValue(Fittings.ON, false));
        }

        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(Fittings.FACE, Fittings.ON);
        }

        public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (player.getMainHandItem().is(asItem())) {
                return InteractionResult.PASS;
            }
            if (!l.isClientSide()) {
                l.setBlock(p, s.cycle(Fittings.ON), 3);
            }
            return InteractionResult.SUCCESS;
        }

        public void work(Level l, BlockPos p, BlockState s, Fittings.FittingEntity e) {
        }
    }
}
