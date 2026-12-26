package fr.mountain;

import net.minecraft.world.level.block.sounds.BlockSoundSets;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.*;

class Gate extends Block {
    static final EnumProperty<Direction> FACE = BlockStateProperties.HORIZONTAL_FACING;
    static final IntegerProperty PART = IntegerProperty.create("part", 0, 15);
    final String name;
    final boolean arch;
    // Local X increases towards the skier's right, the mat is part 0.
    static final int[][] ARCH = {{0, 0}, {-3, 0}, {-3, 1}, {-3, 2}, {-3, 3}, {3, 0}, {3, 1}, {3, 2}, {3, 3},
        {-3, 4}, {-2, 4}, {-1, 4}, {0, 4}, {1, 4}, {2, 4}, {3, 4}};
    /** Slalom: one hinged pole, an I. Giant: two poles and a panel, an H. */
    static final int[][] POLE_BLOCK = {{0, 0}, {0, 1}}, PANNEAU = {{0, 0}, {1, 0}, {0, 1}, {1, 1}};

    static Gate create(String name) {
        return name.equals("start") || name.equals("finish") ? new Gate(name) : new SlalomGate(name);
    }

    boolean giant() {
        return name.endsWith("_giant");
    }

    /** Red is passed on its right, blue on its left. */
    int side() {
        return name.startsWith("red") ? 1 : -1;
    }

    Gate(String name) {
        super(Mountain.props().strength(.6f).noCollision().noOcclusion().pushReaction(PushReaction.IMMOVEABLE).sound(BlockSoundSets.METAL));
        this.name = name;
        arch = name.equals("start") || name.equals("finish");
        registerDefaultState(defaultBlockState().setValue(FACE, Direction.SOUTH).setValue(PART, 0));
    }

    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE, PART);
    }

    int[][] layout() {
        return arch ? ARCH : giant() ? PANNEAU : POLE_BLOCK;
    }

    BlockPos position(BlockPos base, Direction dir, int index, int sign) {
        int[] p = layout()[index];
        return base.relative(dir.getClockWise(), p[0] * sign).above(sign * p[1]);
    }

    BlockState piece(Direction dir, int i) {
        return defaultBlockState().setValue(FACE, dir).setValue(PART, i);
    }

    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        int i = state.getValue(PART);
        if (!arch) {
            return giant() ? box(2, 0, 2, 14, 16, 14) : box(5, 0, 5, 11, 16, 11);
        }
        if (i == 0) {
            return box(0, 0, 0, 16, 2, 16);
        }
        boolean wide = i >= 9;
        if (!wide) {
            return box(4, 0, 4, 12, 16, 12);
        }
        return state.getValue(FACE).getAxis() == Direction.Axis.Z ? box(0, 1, 6, 16, 16, 10) : box(6, 1, 0, 10, 16, 16);
    }

    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean data) {
        return new ItemStack(Mountain.items.get(name));
    }

    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player p) {
        int idx = state.getValue(PART);
        if (!level.isClientSide() && idx < layout().length) {
            Direction dir = state.getValue(FACE);
            BlockPos center = position(pos, dir, idx, -1);
            for (int i = 0; i < layout().length; i++) {
                BlockPos other = position(center, dir, i, 1);
                var o = level.getBlockState(other);
                if (i != idx && o.is(this) && o.getValue(PART) == i && o.getValue(FACE) == dir) {
                    level.removeBlock(other, false);
                }
            }
            if (!p.isCreative()) {
                popResource(level, pos, new ItemStack(Mountain.items.get(name)));
            }
        }
        return super.playerWillDestroy(level, pos, state, p);
    }

    static final class Kit extends Item {
        final Gate gate;

        Kit(Gate gate) {
            super(Mountain.goods());
            this.gate = gate;
        }

        public InteractionResult useOn(UseOnContext ctx) {
            var player = ctx.getPlayer();
            if (player == null || ctx.getClickedFace() != Direction.UP) {
                return InteractionResult.PASS;
            }
            Level level = ctx.getLevel();
            Direction dir = ctx.getHorizontalDirection();
            BlockPos base = ctx.getClickedPos().above();
            for (int i = 0; i < gate.layout().length; i++) {
                BlockPos pos = gate.position(base, dir, i, 1);
                if (level.isOutsideBuildHeight(pos) || !level.mayInteract(player, pos) ||
                    !player.mayUseItemAt(pos, Direction.UP, ctx.getItemInHand()) ||
                    !level.getBlockState(pos).canBeReplaced() || !level.getFluidState(pos).isEmpty()) {
                    if (player instanceof ServerPlayer p) {
                        Mountain.info(p, "Not enough room for this gate");
                    }
                    return InteractionResult.FAIL;
                }
            }
            if (!level.isClientSide()) {
                for (int i = 0; i < gate.layout().length; i++) {
                    level.setBlock(gate.position(base, dir, i, 1), gate.piece(dir, i), 3);
                }
                if (!player.isCreative()) {
                    ctx.getItemInHand().shrink(1);
                }
            }
            return InteractionResult.SUCCESS;
        }
    }
}

/** Slalom gate on a hinge: hit it and it lies down, stealing some speed, then springs back. */
final class SlalomGate extends Gate {
    static final BooleanProperty BENT = BooleanProperty.create("bent");

    SlalomGate(String name) {
        super(name);
        registerDefaultState(defaultBlockState().setValue(BENT, false));
    }

    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(BENT);
    }

    @SuppressWarnings("deprecation")
    public void entityInside(BlockState s, Level l, BlockPos p, net.minecraft.world.entity.Entity e, net.minecraft.world.entity.InsideBlockEffectApplier effects, boolean exact) {
        if (s.getValue(PART) >= layout().length) {
            return;
        }
        Ride ride = e instanceof Ride r ? r : null;
        if (ride == null && !(e instanceof Player q && !q.isPassenger())) {
            return;
        }
        if (s.getValue(BENT)) {
            return;
        }
        if (l.isClientSide()) {
            if (ride != null && ride.isLocalInstanceAuthoritative() && ride.poleTick != ride.tickCount / 12) {
                ride.poleTick = ride.tickCount / 12;
                ride.brush(giant() ? .72 : .93);
                l.playLocalSound(p.getX(), p.getY(), p.getZ(), net.minecraft.sounds.SoundEvents.SHIELD_BLOCK.value(),
                    net.minecraft.sounds.SoundSource.PLAYERS, .6f, giant() ? 1f : 1.6f, false);
            }
            return;
        }
        bend(s, l, p, true);
        l.scheduleTick(p, this, 14);
    }

    private void bend(BlockState s, Level l, BlockPos p, boolean bent) {
        Direction dir = s.getValue(FACE);
        BlockPos c = position(p, dir, s.getValue(PART), -1);
        for (int i = 0; i < layout().length; i++) {
            BlockPos q = position(c, dir, i, 1);
            var o = l.getBlockState(q);
            if (o.is(this) && o.getValue(BENT) != bent) {
                l.setBlock(q, o.setValue(BENT, bent), 2);
            }
        }
    }

    @SuppressWarnings("deprecation")
    public void tick(BlockState s, ServerLevel l, BlockPos p, net.minecraft.util.RandomSource r) {
        if (s.getValue(PART) < layout().length) {
            bend(s, l, p, false);
        }
    }
}
