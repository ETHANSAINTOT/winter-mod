package fr.mountain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/** Puts one of the buildings of the mountains up in front of a player, in any world, and takes the last one down again. */
final class Works {
    /** What stood in the place of a building. */
    private record Was(ServerLevel level, Map<BlockPos, BlockState> blocks, List<Entity> guests) {
    }

    private static final int AHEAD = 14;
    private static final Map<UUID, Was> LAST = new HashMap<>();
    static final Map<String, Consumer<Building>> KINDS = new TreeMap<>();
    static {
        for (var k : new Landmarks.Kind[] {Landmarks.Kind.HUT, Landmarks.Kind.CHALET, Landmarks.Kind.BIVOUAC, Landmarks.Kind.CROSS_SITE, Landmarks.Kind.TAKEOFF_SITE,
            Landmarks.Kind.CHAPEL, Landmarks.Kind.IGLOO, Landmarks.Kind.SHELTER, Landmarks.Kind.OBSERVATORY, Landmarks.Kind.CAIRN, Landmarks.Kind.TREEHOUSE,
            Landmarks.Kind.BATHS, Landmarks.Kind.SHEEPFOLD, Landmarks.Kind.LIGHTHOUSE, Landmarks.Kind.MONASTERY, Landmarks.Kind.WINERY, Landmarks.Kind.SALT_HOTEL,
            Landmarks.Kind.STUPA, Landmarks.Kind.SAUNA, Landmarks.Kind.BEEKEEPER, Landmarks.Kind.FISHERMAN, Landmarks.Kind.CASTLE}) {
            KINDS.put(k.id, b -> Landmarks.raise(b, k, Math.abs(b.ox * 31L + b.oz * 17L), b.oy, 0));
        }
        KINDS.put("helipad", b -> SportSites.helipad(b, false));
        KINDS.put("first_aid", Outbuildings::firstAid);
        KINDS.put("garage", Outbuildings::garage);
        KINDS.put("village_chalet", b -> {
            Houses.chalet(b, 5, 5, (b.ox + b.oz) & 3, true);
            Houses.garden(b, b.snowy);
        });
    }

    private Works() {
    }

    /** Level of the ground, without its trees, its grass or its snow. */
    private static int land(ServerLevel l, int x, int z) {
        var p = new BlockPos.MutableBlockPos(x, l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
        for (BlockState s = l.getBlockState(p); p.getY() > l.getMinY() && s.getFluidState().isEmpty() && (s.isAir() || s.canBeReplaced() || s.is(BlockTags.LEAVES) || s.is(BlockTags.OVERWORLD_NATURAL_LOGS)); s = l.getBlockState(p)) {
            p.move(0, -1, 0);
        }
        return p.getY();
    }

    /** Whatever came into being with the last blocks: animals, machines, and what fell to the ground. */
    private static List<Entity> born(ServerLevel l, Map<BlockPos, BlockState> blocks) {
        if (blocks.isEmpty()) {
            return List.of();
        }
        var box = BoundingBox.encapsulatingPositions(blocks.keySet()).orElseThrow();
        return l.getEntities((Entity) null, AABB.of(box).inflate(3), e -> e.tickCount == 0 && !(e instanceof Player));
    }

    /** Null when it is done, or what prevents it. */
    static String build(ServerPlayer p, String kind) {
        var how = KINDS.get(kind);
        if (how == null) {
            return "No building of this name";
        }
        ServerLevel l = p.level();
        Direction f = p.getDirection();
        BlockPos at = p.blockPosition().relative(f, AHEAD);
        at = at.atY(land(l, at.getX(), at.getZ()));
        if (!l.getBlockState(at).getFluidState().isEmpty()) {
            return "Not on water: face solid ground";
        }
        BlockState over = l.getBlockState(at.above());
        boolean snowy = over.is(BlockTags.SNOW) || l.getBlockState(at).is(BlockTags.SNOW) || Weather.white(l, at);
        Map<BlockPos, BlockState> was = new HashMap<>();
        Map<Long, Integer> ground = new HashMap<>();
        // The door looks at the player, and the ground is read before anything moves.
        Building b = Building.live(l, at, f.getOpposite().get2DDataValue(), snowy, (x, z) -> ground.computeIfAbsent(Zones.key(x, z), k -> land(l, x, z)),
            (q, old, now) -> was.putIfAbsent(q.immutable(), old));
        how.accept(b);
        b.finish();
        List<Entity> born = new ArrayList<>(born(l, was));
        born.removeIf(e -> {
            if (e instanceof ItemEntity) {
                e.discard();
                return true;
            }
            return false;
        });
        LAST.put(p.getUUID(), new Was(l, was, born));
        return null;
    }

    /** False when there is nothing left to take down. */
    static boolean undo(ServerPlayer p) {
        Was w = LAST.remove(p.getUUID());
        if (w == null) {
            return false;
        }
        List<BlockPos> top = new ArrayList<>(w.blocks.keySet());
        top.sort(java.util.Comparator.comparingInt((BlockPos q) -> -q.getY()));
        for (BlockPos q : top) {
            w.level.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
        }
        for (int k = top.size() - 1; k >= 0; k--) {
            w.level.setBlock(top.get(k), w.blocks.get(top.get(k)), Block.UPDATE_CLIENTS);
        }
        w.guests.forEach(Entity::discard);
        born(w.level, w.blocks).stream().filter(e -> e instanceof ItemEntity).forEach(Entity::discard);
        return true;
    }

    static void stop() {
        LAST.clear();
    }
}
