package fr.mountain;

import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Equipment of the runs, the lifts and the villages: everything a resort sets down around its slopes. */
final class Fittings {
    static final EnumProperty<Direction> FACE = BlockStateProperties.HORIZONTAL_FACING;
    static final BooleanProperty ON = BooleanProperty.create("on");
    static BlockEntityType<FittingEntity> TYPE;

    private Fittings() {
    }

    // ---- Shapes --------------------------------------------------------------------------
    /** A box given for a block that looks south, turned to face the way it looks. */
    static VoxelShape turned(double[] b, Direction face) {
        return switch (face) {
            case NORTH -> Block.box(16 - b[3], b[1], 16 - b[5], 16 - b[0], b[4], 16 - b[2]);
            case EAST -> Block.box(b[2], b[1], 16 - b[3], b[5], b[4], 16 - b[0]);
            case WEST -> Block.box(16 - b[5], b[1], b[0], 16 - b[2], b[4], b[3]);
            default -> Block.box(b[0], b[1], b[2], b[3], b[4], b[5]);
        };
    }

    static BlockBehaviour.Properties metal() {
        return Mountain.props().strength(2).sound(BlockSoundSets.METAL).noOcclusion();
    }

    static BlockBehaviour.Properties wood() {
        return Mountain.props().strength(1.5f).sound(BlockSoundSets.WOOD).noOcclusion().ignitedByLava();
    }

    // ---- What most of them share ---------------------------------------------------------
    /** Something that looks one way, with a shape of its own. */
    static class Fixed extends Block {
        private final double[] box;
        private final boolean bump;

        Fixed(Properties p, boolean bump, double... box) {
            super(p);
            this.box = box;
            this.bump = bump;
            registerDefaultState(defaultBlockState().setValue(FACE, Direction.SOUTH));
        }

        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACE);
        }

        public BlockState getStateForPlacement(BlockPlaceContext c) {
            return defaultBlockState().setValue(FACE, c.getHorizontalDirection().getOpposite());
        }

        public BlockState rotate(BlockState s, Rotation r) {
            return s.setValue(FACE, r.rotate(s.getValue(FACE)));
        }

        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return turned(box, s.getValue(FACE));
        }

        public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return bump ? getShape(s, l, p, c) : Shapes.empty();
        }
    }

    /** A sign or a pad that exists in several versions: an empty hand goes from one to the next. */
    static class Choice extends Fixed {
        final IntegerProperty kind;
        private final String[] labels;

        Choice(Properties p, boolean bump, IntegerProperty kind, String[] labels, double... box) {
            super(hold(p, kind), bump, box);
            this.kind = kind;
            this.labels = labels;
            registerDefaultState(defaultBlockState().setValue(kind, kind.getPossibleValues().iterator().next()));
        }

        /** The state is described while the block is still being built: the property waits here. */
        private static IntegerProperty waiting;

        private static Properties hold(Properties p, IntegerProperty kind) {
            waiting = kind;
            return p;
        }

        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACE, waiting);
        }

        public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (!player.getAbilities().mayBuild || !player.getMainHandItem().isEmpty()) {
                return InteractionResult.PASS;
            }
            if (player instanceof ServerPlayer sp) {
                BlockState n = s.cycle(kind);
                l.setBlock(p, n, 3);
                if (labels != null) {
                    Mountain.info(sp, labels[n.getValue(kind)]);
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Works by itself, on either side. */
    interface Working extends EntityBlock {
        void work(Level l, BlockPos p, BlockState s, FittingEntity e);

        default BlockEntity newBlockEntity(BlockPos p, BlockState s) {
            return new FittingEntity(p, s);
        }

        default <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
            return t == TYPE ? (level, p, state, e) -> work(level, p, state, (FittingEntity) e) : null;
        }
    }

    /** A text, a few things put down, a turning part. */
    static final class FittingEntity extends BlockEntity {
        final NonNullList<ItemStack> items = NonNullList.withSize(3, ItemStack.EMPTY);
        String text = "";
        /** Turning part, in degrees, on the client. */
        float turn, turnO;

        FittingEntity(BlockPos p, BlockState s) {
            super(TYPE, p, s);
        }

        void changed() {
            setChanged();
            if (level != null) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }

        public void preRemoveSideEffects(BlockPos p, BlockState s) {
            if (level != null) {
                net.minecraft.world.Containers.dropContents(level, p, items);
            }
        }

        protected void saveAdditional(ValueOutput t) {
            super.saveAdditional(t);
            ContainerHelper.saveAllItems(t, items);
            t.putString("Text", text);
        }

        protected void loadAdditional(ValueInput t) {
            super.loadAdditional(t);
            items.clear();
            ContainerHelper.loadAllItems(t, items);
            text = t.getStringOr("Text", "");
        }

        public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider all) {
            return saveWithoutMetadata(all);
        }

        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }

    // ---- Registering ---------------------------------------------------------------------
    static void register() {
        Mountain.block("protection_mattress", () -> new RunFittings.Mattress());
        for (String side : new String[] {"red_stake", "blue_stake"}) {
            Mountain.block(side,
                () -> new Fixed(Mountain.props().instabreak().sound(BlockSoundSets.BAMBOO).noOcclusion(), false, 7, 0, 7, 9, 16, 9));
        }
        Mountain.block("warning_sign", () -> new Choice(metal(), false, RunFittings.WARNING, RunFittings.WARNINGS, 1, 0, 7, 15, 16, 9));
        Mountain.block("kilometre_marker", () -> new RunFittings.Marker());
        Mountain.block("light_beacon", () -> new Fixed(metal().lightLevel(s -> 13), false, 6, 0, 6, 10, 16, 10));
        Mountain.block("run_gate", () -> new RunFittings.RunGate());
        Mountain.block("queue_barrier", () -> new FenceBlock(metal()));
        Mountain.block("snow_gun", () -> new RunFittings.SnowGun(false));
        Mountain.block("snow_lance", () -> new RunFittings.SnowGun(true));
        Mountain.block("windsock", () -> new RunFittings.WindGauge(true));
        Mountain.block("biathlon_target", () -> new RunFittings.Target());
        Mountain.block("avalanche_exploder", () -> new RunFittings.Exploder());
        Mountain.block("pylon_tube", () -> new LiftFittings.Tube());
        Mountain.block("inclined_tube", () -> new Fixed(metal(), true, 3, 0, 3, 13, 16, 13));
        Mountain.block("compression_head", () -> new Support(LiftTrack.Role.COMPRESSION));
        Mountain.block("roller_assembly", () -> new Fixed(metal(), true, 5, 4, 0, 11, 12, 16));
        Mountain.block("drive_unit", () -> new Fixed(metal(), true, 0, 0, 0, 16, 16, 16));
        Mountain.block("tension_unit", () -> new Fixed(metal(), true, 0, 0, 0, 16, 16, 16));
        Mountain.block("garage_rail", () -> new LiftFittings.GarageRail());
        Mountain.block("electric_cabinet", () -> new LiftFittings.Cabinet());
        Mountain.block("anemometer", () -> new RunFittings.WindGauge(false));
        Mountain.block("maintenance_stairs", () -> new StairBlock(Blocks.IRON_BLOCK.defaultBlockState(), metal()));
        Mountain.block("metal_walkway", () -> new SlabBlock(metal()));
        Mountain.block("metal_railing", () -> new FenceBlock(metal()));
        Mountain.block("savoyard_balcony", () -> new Fixed(wood(), true, 0, 0, 12, 16, 16, 16));
        Mountain.block("lauze_roof", () -> new StairBlock(Blocks.STONE.defaultBlockState(), Mountain.like(Blocks.STONE)));
        Mountain.block("lauze_roof_slab", () -> new SlabBlock(Mountain.like(Blocks.STONE)));
        Mountain.block("wooden_shutters", () -> new VillageFittings.Shutters());
        Mountain.block("chalet_cladding", () -> new Block(Mountain.like(Blocks.SPRUCE_PLANKS)));
        Mountain.block("ornate_railing", () -> new FenceBlock(wood()));
        Mountain.block("chimney", () -> new VillageFittings.Chimney());
        Mountain.block("icicles", () -> new VillageFittings.Icicles());
        Mountain.block("shop_sign", () -> new VillageFittings.ShopSign());
        Mountain.block("ski_locker", () -> new VillageFittings.Locker());
        Mountain.block("ski_rack", () -> new VillageFittings.Rack());
        Mountain.block("terrace_table", () -> new Fixed(wood(), true, 0, 12, 0, 16, 16, 16));
        Mountain.block("deck_chair", () -> new VillageFittings.Bench(.25, 2, 0, 0, 14, 8, 16));
        Mountain.block("bench", () -> new VillageFittings.Bench(.32, 0, 0, 3, 16, 8, 13));
        Mountain.block("parasol", () -> new Fixed(wood(), false, 7, 0, 7, 9, 16, 9));
        Mountain.block("brazier", () -> new Fixed(metal().lightLevel(s -> 14), true, 3, 0, 3, 13, 12, 13));
        Mountain.block("waste_bin", () -> new Fixed(metal(), true, 3, 0, 3, 13, 14, 13));
        Mountain.block("street_lamp", () -> new Fixed(metal().lightLevel(s -> 15), true, 6, 0, 6, 10, 16, 10));
        Mountain.block("event_board", () -> new EventBoard());
        Mountain.block("coaster_desk", () -> new Coaster.Desk());
        Block[] living = Mountain.blocks.values().stream().filter(b -> b instanceof Working)
            .sorted(Comparator.comparing(Block::getDescriptionId)).toArray(Block[]::new);
        TYPE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Mountain.id("fitting"), new BlockEntityType<>(FittingEntity::new, living));
        Seat.register();
    }
}
