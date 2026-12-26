package fr.mountain;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Equipment of the villages: shutters, chimneys, icicles, shop signs, lockers, racks, benches. */
final class VillageFittings {
    private VillageFittings() {
    }

    // ---- Villages ------------------------------------------------------------------------
    /** Shutters: two leaves that fold against the wall. */
    static final class Shutters extends Fittings.Fixed {
        Shutters() {
            super(Fittings.wood(), true, 0, 0, 0, 16, 16, 2);
            registerDefaultState(defaultBlockState().setValue(Fittings.ON, true));
        }

        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(Fittings.FACE, Fittings.ON);
        }

        public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            BlockState n = s.cycle(Fittings.ON);
            // The leaves of a tall window move together.
            for (int k = -2; k <= 2; k++) {
                BlockState o = l.getBlockState(p.above(k));
                if (o.is(this) && o.getValue(Fittings.FACE) == s.getValue(Fittings.FACE)) {
                    l.setBlock(p.above(k), o.setValue(Fittings.ON, n.getValue(Fittings.ON)), 3);
                }
            }
            l.playSound(player, p, n.getValue(Fittings.ON) ? SoundEvents.WOODEN_TRAPDOOR_OPEN : SoundEvents.WOODEN_TRAPDOOR_CLOSE,
                SoundSource.BLOCKS, .8f, 1);
            return InteractionResult.SUCCESS;
        }
    }

    /** Chimney pot, smoking as soon as it gets cold. */
    static final class Chimney extends Block {
        Chimney() {
            super(Mountain.like(Blocks.STONE_BRICKS).noOcclusion());
        }

        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return Block.box(3, 0, 3, 13, 16, 13);
        }

        public void animateTick(BlockState s, Level l, BlockPos p, RandomSource r) {
            if (Weather.temperature(l, p) < 12) {
                double g = Weather.wind(l, p.getY()) * .0008, a = Weather.heading(l);
                l.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, p.getX() + .5, p.getY() + 1.1, p.getZ() + .5,
                    Math.cos(a) * g, .05, Math.sin(a) * g);
            }
        }
    }

    /** Icicles under a roof edge: they drip when it thaws and fall when touched. */
    static final class Icicles extends Block {
        Icicles() {
            super(Mountain.props().instabreak().sound(BlockSoundSets.GLASS).noOcclusion().noCollision());
        }

        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return Block.box(1, 4, 1, 15, 16, 15);
        }

        public boolean canSurvive(BlockState s, LevelReader l, BlockPos p) {
            return !l.getBlockState(p.above()).getCollisionShape(l, p.above()).isEmpty();
        }

        public BlockState updateShape(BlockState s, LevelReader l, net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos p, Direction d, BlockPos q, BlockState o, net.minecraft.util.RandomSource any) {
            return canSurvive(s, l, p) ? s : Blocks.AIR.defaultBlockState();
        }

        public void animateTick(BlockState s, Level l, BlockPos p, RandomSource r) {
            if (r.nextInt(6) == 0 && Weather.temperature(l, p) > 0) {
                l.addParticle(ParticleTypes.DRIPPING_WATER, p.getX() + r.nextDouble(), p.getY() + .4, p.getZ() + r.nextDouble(), 0, 0, 0);
            }
        }
    }

    /** Wrought-iron shop sign; its text is the name given to it on an anvil, or that of any renamed thing it is touched with. */
    static final class ShopSign extends Fittings.Fixed implements Fittings.Working, Mountain.Told {
        ShopSign() {
            super(Fittings.wood(), false, 1, 1, 6, 15, 15, 10);
        }

        public void work(Level l, BlockPos p, BlockState s, Fittings.FittingEntity e) {
        }

        public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity who, ItemStack in) {
            write(l, p, in);
        }

        public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            ItemStack in = player.getItemInHand(hand);
            if (!in.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME) || !player.getAbilities().mayBuild) {
                return InteractionResult.PASS;
            }
            write(l, p, in);
            return InteractionResult.SUCCESS;
        }

        private static void write(Level l, BlockPos p, ItemStack in) {
            if (!l.isClientSide() && in.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME) && l.getBlockEntity(p) instanceof Fittings.FittingEntity e) {
                String t = in.getHoverName().getString();
                e.text = t.substring(0, Math.min(24, t.length()));
                e.changed();
            }
        }

        public void tell(java.util.function.Consumer<Component> out) {
            out.accept(T.of("Name it on an anvil to write on it").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }

    /** One's own locker, the same in every resort. */
    static final class Locker extends Fittings.Fixed {
        Locker() {
            super(Fittings.metal(), true, 0, 0, 0, 16, 16, 14);
        }

        public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (!l.isClientSide()) {
                player.openMenu(new SimpleMenuProvider((id, bag, who) -> ChestMenu.threeRows(id, bag, who.getEnderChestInventory()),
                    T.of("My ski locker")));
                l.playSound(null, p, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, .5f, 1.3f);
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Rack in front of a restaurant: three pairs of skis or boards stand in it. */
    static final class Rack extends Fittings.Fixed implements Fittings.Working {
        Rack() {
            super(Fittings.wood(), true, 0, 0, 4, 16, 14, 12);
        }

        public void work(Level l, BlockPos p, BlockState s, Fittings.FittingEntity e) {
        }

        public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (!(l.getBlockEntity(p) instanceof Fittings.FittingEntity e)) {
                return InteractionResult.PASS;
            }
            ItemStack in = player.getItemInHand(hand);
            boolean gear = in.getItem() instanceof Mountain.Gear g && Ride.slides(g.name);
            if (!gear && !in.isEmpty()) {
                return InteractionResult.PASS;
            }
            if (!l.isClientSide()) {
                for (int k = 0; k < 3; k++) {
                    int at = gear ? k : 2 - k;
                    if (gear == e.items.get(at).isEmpty()) {
                        if (gear) {
                            e.items.set(at, in.split(1));
                        } else {
                            player.setItemInHand(hand, e.items.get(at));
                            e.items.set(at, ItemStack.EMPTY);
                        }
                        e.changed();
                        l.playSound(null, p, Noise.of("block.wood.place"), SoundSource.BLOCKS, .8f, 1.2f);
                        break;
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Bench, deck chair: sit down and look at the summits. */
    static final class Bench extends Fittings.Fixed {
        private final double height;

        Bench(double height, double... box) {
            super(Fittings.wood(), true, box);
            this.height = height;
        }

        public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (player.isShiftKeyDown() || player.isPassenger()) {
                return InteractionResult.PASS;
            }
            if (l instanceof ServerLevel sl) {
                Seat.sit(sl, player, new Vec3(p.getX() + .5, p.getY() + height, p.getZ() + .5), s.getValue(Fittings.FACE));
            }
            return InteractionResult.SUCCESS;
        }
    }
}
