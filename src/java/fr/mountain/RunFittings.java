package fr.mountain;

import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Equipment of the runs: padding, signs, gates, snow guns, wind gauges, targets, avalanche exploders. */
final class RunFittings {
    private RunFittings() {
    }

    // ---- Runs ----------------------------------------------------------------------------
    static final IntegerProperty PADDING = IntegerProperty.create("color", 0, 3), WARNING = IntegerProperty.create("kind", 0, 7),
        KILOMETRE = IntegerProperty.create("number", 0, 20);
    static final String[] WARNINGS = {"Runs crossing", "Danger", "Slow down", "Run closed", "Avalanche danger", "Lift line overhead",
        "Cliff", "First aid"};

    /** Thick foam round a pylon or a wall: whoever runs into it, or falls on it, gets off lightly. */
    static final class Mattress extends Fittings.Choice {
        Mattress() {
            super(Mountain.props().strength(.6f).sound(BlockSoundSets.WOOL).noOcclusion(), true, PADDING, null, 0, 0, 0, 16, 16,
                6);
        }

        public void fallOn(Level l, BlockState s, BlockPos p, Entity e, double d) {
            e.causeFallDamage(d, .15f, l.damageSources().fall());
        }
    }

    /** Is there something soft where a rider went down? */
    static boolean soft(Level l, BlockPos p) {
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 1, 1))) {
            Block b = l.getBlockState(q).getBlock();
            if (b instanceof Mattress || b instanceof SafetyNet) {
                return true;
            }
        }
        return false;
    }

    /** Numbered plate beside a run: how many hundreds of metres are left to the bottom. */
    static final class Marker extends Fittings.Choice implements Fittings.Working {
        Marker() {
            super(Fittings.metal(), false, KILOMETRE, null, 4, 0, 6, 12, 16, 10);
        }

        public void work(Level l, BlockPos p, BlockState s, Fittings.FittingEntity e) {
        }
    }

    /** Swing gate across a run: opens for whoever comes, stays shut as long as the run is closed. */
    static final class RunGate extends Fittings.Fixed implements Fittings.Working {
        RunGate() {
            super(Fittings.metal(), true, 0, 0, 6, 16, 16, 10);
            registerDefaultState(defaultBlockState().setValue(Fittings.ON, false));
        }

        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(Fittings.FACE, Fittings.ON);
        }

        public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return s.getValue(Fittings.ON) ? Shapes.empty() : super.getCollisionShape(s, l, p, c);
        }

        public void work(Level l, BlockPos p, BlockState s, Fittings.FittingEntity e) {
            if (!(l instanceof ServerLevel sl) || l.getGameTime() % 5 != 0) {
                return;
            }
            boolean open = !l.hasNeighborSignal(p)
                && !l.getEntitiesOfClass(Player.class, new AABB(p).inflate(5, 2, 5), q -> !q.isSpectator()).isEmpty() && !shut(sl, p);
            if (open != s.getValue(Fittings.ON)) {
                l.setBlock(p, s.setValue(Fittings.ON, open), 3);
                l.playSound(null, p, open ? SoundEvents.FENCE_GATE_OPEN : SoundEvents.FENCE_GATE_CLOSE, SoundSource.BLOCKS, .5f, 1.4f);
            }
        }

        private static boolean shut(ServerLevel l, BlockPos p) {
            Resort d = l.dimension() == Mountain.WORLD ? Lattice.at(Terrain.seed, p.getX(), p.getZ()) : null;
            if (d != null) {
                for (Resort.Near n : d.near(p.getX() + .5, p.getZ() + .5)) {
                    if (n.path.type == Resort.Type.RUN && n.d < n.path.half + 4 && ControlRoom.closed(l, d, n.path)) {
                        return true;
                    }
                }
            }
            return false;
        }
    }

    /** Snow gun, or lance on its mast: with water, power and cold air, it covers the run in front of it. */
    static final class SnowGun extends Fittings.Fixed implements Fittings.Working {
        /** Warmest air it can still turn water into snow in, in degrees. */
        static final double COLD = -1.5;
        private final double height, range;

        SnowGun(boolean lance) {
            super(Fittings.metal().lightLevel(s -> s.getValue(Fittings.ON) ? 6 : 0), true,
                lance ? new double[] {5, 0, 5, 11, 16, 11} : new double[] {2, 0, 2, 14, 16, 14});
            height = lance ? 3 : 1;
            range = lance ? 9 : 16;
            registerDefaultState(defaultBlockState().setValue(Fittings.ON, false));
        }

        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(Fittings.FACE, Fittings.ON);
        }

        public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (player instanceof ServerPlayer sp) {
                boolean on = !s.getValue(Fittings.ON);
                l.setBlock(p, s.setValue(Fittings.ON, on), 3);
                double t = Weather.temperature(l, p);
                Mountain.info(sp,
                    !on ? "Snow gun stopped"
                        : t > COLD ? T.pack("Snow gun ready • Too warm: %s °C, it starts below %s °C", Math.round(t), COLD)
                            : T.pack("Snow gun running • %s °C", Math.round(t)));
            }
            return InteractionResult.SUCCESS;
        }

        public void neighborChanged(BlockState s, Level l, BlockPos p, Block b, net.minecraft.world.level.redstone.Orientation from, boolean moved) {
            boolean power = l.hasNeighborSignal(p);
            if (!l.isClientSide() && power && !s.getValue(Fittings.ON)) {
                l.setBlock(p, s.setValue(Fittings.ON, true), 3);
            }
        }

        public void work(Level l, BlockPos p, BlockState s, Fittings.FittingEntity e) {
            if (!s.getValue(Fittings.ON) || (l.getGameTime() & 1) != 0 || Weather.temperature(l, p) > COLD) {
                return;
            }
            Direction f = s.getValue(Fittings.FACE);
            RandomSource r = l.getRandom();
            if (l.isClientSide()) {
                double v = range * .03;
                for (int k = 0; k < 3; k++) {
                    l.addParticle(k == 0 ? ParticleTypes.CLOUD : ParticleTypes.SNOWFLAKE, p.getX() + .5 + f.getStepX() * .8,
                        p.getY() + height, p.getZ() + .5 + f.getStepZ() * .8,
                        f.getStepX() * v + r.nextGaussian() * .05, .16 + r.nextGaussian() * .03, f.getStepZ() * v + r.nextGaussian() * .05);
                }
                return;
            }
            if (l.getGameTime() % 40 != 0) {
                return;
            }
            double away = 3 + r.nextDouble() * range, side = r.nextGaussian() * away * .22;
            int x = p.getX() + (int) Math.round(f.getStepX() * away - f.getStepZ() * side),
                z = p.getZ() + (int) Math.round(f.getStepZ() * away + f.getStepX() * side);
            if (Weather.ours(l)) {
                SnowCover.of(l).add((ServerLevel) l, x, z, 1.2);
            }
            pile(l, x, p.getY() + 4, z);
            if (l.getGameTime() % 80 == 0) {
                l.playSound(null, p, SoundEvents.ELYTRA_FLYING, SoundSource.BLOCKS, .12f, 1.8f);
            }
        }

        /** One more layer of snow on the ground, up to half a block. */
        private static void pile(Level l, int x, int top, int z) {
            BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos(x, top, z);
            for (int k = 0; k < 14; k++, q.move(Direction.DOWN)) {
                BlockState s = l.getBlockState(q);
                if (s.is(Blocks.SNOW)) {
                    if (s.getValue(SnowLayerBlock.LAYERS) < 4) {
                        l.setBlock(q, s.cycle(SnowLayerBlock.LAYERS), 3);
                    }
                    return;
                }
                if (!s.isAir()) {
                    BlockPos up = q.above();
                    if (l.getBlockState(up).isAir() && s.getBlock() != Mountain.piste && !(s.getBlock() instanceof Layer)
                        && Blocks.SNOW.defaultBlockState().canSurvive(l, up)) {
                        l.setBlock(up, Blocks.SNOW.defaultBlockState(), 3);
                    }
                    return;
                }
            }
        }
    }

    /** Windsock and anemometer: they turn with the wind of the weather, and the second one says how hard it blows. */
    static final class WindGauge extends Block implements Fittings.Working {
        final boolean sock;

        WindGauge(boolean sock) {
            super(Fittings.metal());
            this.sock = sock;
        }

        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return Block.box(6, 0, 6, 10, 16, 10);
        }

        public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (player instanceof ServerPlayer sp) {
                Mountain.info(sp, T.pack("Wind %s km/h", Math.round(Weather.gust(l, p.getY(), l.getGameTime()))));
            }
            return InteractionResult.SUCCESS;
        }

        public void work(Level l, BlockPos p, BlockState s, Fittings.FittingEntity e) {
            if (l.isClientSide()) {
                e.turnO = e.turn;
                e.turn += sock ? 0 : (float) Weather.gust(l, p.getY(), l.getGameTime()) * .5f;
            } else if (!sock && l.getGameTime() % 40 == 0) {
                l.updateNeighbourForOutputSignal(p, this);
            }
        }

        public boolean hasAnalogOutputSignal(BlockState s) {
            return !sock;
        }

        /** One step every seven km/h: a comparator can stop a lift, or light a warning. */
        public int getAnalogOutputSignal(BlockState s, Level l, BlockPos p, net.minecraft.core.Direction side) {
            return (int) Math.min(15, Weather.gust(l, p.getY(), l.getGameTime()) / 7);
        }
    }

    /** Five black discs which turn white when they are hit. */
    static final class Target extends Fittings.Fixed {
        static final IntegerProperty HITS = IntegerProperty.create("hits", 0, 5);

        Target() {
            super(Fittings.metal(), true, 0, 2, 5, 16, 14, 11);
            registerDefaultState(defaultBlockState().setValue(HITS, 0));
        }

        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(Fittings.FACE, HITS);
        }

        public void onProjectileHit(Level l, BlockState s, BlockHitResult hit, Projectile shot) {
            if (!l.isClientSide()) {
                hit(l, hit.getBlockPos(), s);
            }
        }

        /** True when a disc was still standing. */
        static boolean hit(Level l, BlockPos p, BlockState s) {
            if (s.getValue(HITS) >= 5) {
                return false;
            }
            l.setBlock(p, s.setValue(HITS, s.getValue(HITS) + 1), 3);
            l.playSound(null, p, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.4f, 1.6f);
            l.scheduleTick(p, s.getBlock(), 600);
            return true;
        }

        public void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
            l.setBlock(p, s.setValue(HITS, 0), 3);
        }

        public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (!l.isClientSide()) {
                l.setBlock(p, s.setValue(HITS, 0), 3);
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Fixed exploder on a slope: it lets the snow come down while nobody is below. */
    static final class Exploder extends Fittings.Fixed {
        Exploder() {
            super(Fittings.metal(), true, 4, 0, 4, 12, 16, 12);
        }

        public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (player instanceof ServerPlayer sp && l instanceof ServerLevel sl) {
                Mountain.info(sp, fire(sl, p, s) ? "Fired: keep away from the slope below" : "The snow holds: nothing to bring down");
            }
            return InteractionResult.SUCCESS;
        }

        public void neighborChanged(BlockState s, Level l, BlockPos p, Block b, net.minecraft.world.level.redstone.Orientation from, boolean moved) {
            if (l instanceof ServerLevel sl && l.hasNeighborSignal(p)) {
                fire(sl, p, s);
            }
        }

        private static boolean fire(ServerLevel l, BlockPos p, BlockState s) {
            Direction f = s.getValue(Fittings.FACE);
            l.sendParticles(ParticleTypes.EXPLOSION, p.getX() + .5 + f.getStepX(), p.getY() + 1, p.getZ() + .5 + f.getStepZ(), 2, .2, .2,
                .2, 0);
            l.playSound(null, p, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 4, .8f);
            return Avalanche.start(l, p.getX() + .5 + f.getStepX() * 8, p.getY(), p.getZ() + .5 + f.getStepZ() * 8);
        }
    }
}
