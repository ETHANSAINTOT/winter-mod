package fr.mountain;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** What the tools of the machines do to the ground: blade, tiller and plough. */
final class Groomer {
    /** Blocks of snow a blade can push ahead of it. */
    private static final int HEAP = 24;

    private Groomer() {
    }

    static boolean snow(BlockState s) {
        return s.is(Blocks.SNOW_BLOCK) || s.is(Mountain.piste) || s.is(Blocks.POWDER_SNOW) || s.getBlock() instanceof SnowLayerBlock;
    }

    /** One pass of the machine where it now stands; returns the snow left in front of the blade. */
    static int work(ServerLevel l, Ride r, int heap) {
        Machine m = Machine.of(r.gear());
        boolean blade = r.flag(Machine.BLADE), tool = r.flag(Machine.WORK);
        if (m == null || !blade && !tool) {
            return heap;
        }
        double a = Math.toRadians(r.getYRot());
        Vec3 nose = new Vec3(-Math.sin(a), 0, Math.cos(a)), right = new Vec3(-Math.cos(a), 0, -Math.sin(a));
        int half = m.grooms() ? 3 : 2;
        for (int k = -half; k <= half; k++) {
            if (m.grooms() && blade) {
                Vec3 q = r.position().add(nose.scale(3.2)).add(right.scale(k));
                heap = level(l, BlockPos.containing(q.x, r.getY() + .5, q.z), heap);
            }
            Vec3 q = r.position().add(nose.scale(m.grooms() ? -2.6 : 2.4)).add(right.scale(k));
            if (tool && m.grooms()) {
                till(l, BlockPos.containing(q.x, r.getY() + .5, q.z));
            } else if (tool) {
                clear(l, BlockPos.containing(q.x, r.getY() + .5, q.z));
            }
        }
        return heap;
    }

    /** Blade: what sticks out is taken, holes are filled from the heap. */
    private static int level(ServerLevel l, BlockPos p, int heap) {
        BlockState here = l.getBlockState(p);
        if (snow(here) && !(here.getBlock() instanceof SnowLayerBlock) && heap < HEAP && l.getBlockState(p.above()).canBeReplaced()) {
            l.setBlock(p.above(), Blocks.AIR.defaultBlockState(), 2);
            l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            return heap + 1;
        }
        BlockPos under = p.below();
        if (heap > 0 && l.getBlockState(under).canBeReplaced() && l.getFluidState(under).isEmpty() && snow(l.getBlockState(under.below()))) {
            l.setBlock(under, Mountain.piste.defaultBlockState(), 2);
            return heap - 1;
        }
        return heap;
    }

    /** Tiller: whatever snow there is comes out as corduroy. */
    private static void till(ServerLevel l, BlockPos p) {
        for (int k = 2; k >= -2; k--) {
            BlockPos q = p.above(k);
            BlockState s = l.getBlockState(q);
            if (s.is(Blocks.SNOW)) {
                l.setBlock(q, Mountain.groomed.defaultBlockState().setValue(SnowLayerBlock.LAYERS, s.getValue(SnowLayerBlock.LAYERS)), 2);
                continue;
            }
            if (s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)) {
                l.setBlock(q, Mountain.piste.defaultBlockState(), 2);
            }
            if (snow(s)) {
                SnowCover.of(l).groom(l, q.getX(), q.getZ());
            }
            if (!s.canBeReplaced()) {
                return;
            }
        }
    }

    /** Plough: the road shows again. */
    private static void clear(ServerLevel l, BlockPos p) {
        for (int k = 1; k >= -1; k--) {
            BlockPos q = p.above(k);
            if (l.getBlockState(q).getBlock() instanceof SnowLayerBlock) {
                l.removeBlock(q, false);
            }
        }
    }
}
