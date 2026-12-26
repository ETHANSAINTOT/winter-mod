package fr.mountain;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Building tradition of a domain: the same plans, in the wood, stone, roofing and colours of the valley. */
final class Style {
    private static final String[] ACCENT = {"red", "blue", "lime", "orange", "light_blue", "purple", "yellow", "green"};
    private static final Map<String, Style> ALL = new ConcurrentHashMap<>();
    final String roof;
    private final String[] rules;
    private final String accent;
    private final Map<Block, Block> known = new ConcurrentHashMap<>();

    private Style(String roof, String accent, String... rules) {
        this.roof = roof;
        this.accent = accent;
        this.rules = rules;
    }

    static Style of(Resort d) {
        String colour = ACCENT[(int) (Alps.hash(d.seed + 77, d.i, d.j) * 4096) & 7];
        return ALL.computeIfAbsent(d.kind + colour, k -> make(d.kind, colour));
    }

    /** Pairs of name prefixes, first match wins. */
    private static Style make(Resort.Kind kind, String c) {
        return switch (kind) {
            // Dark timber, slate and bare concrete of a resort built for riders.
            case FREESTYLE -> new Style("slate", c, "spruce_", "dark_oak_", "stripped_spruce_", "stripped_dark_oak_", "dark_oak_",
                "spruce_", "stone_brick", "deepslate_brick", "white_terracotta", "white_concrete");
            // High mountain hamlet: oak on dark rubble.
            case GLACIER -> new Style("snowy", c, "spruce_", "oak_", "stripped_spruce_", "stripped_oak_", "stone_bricks",
                "cobbled_deepslate", "stone_brick_", "cobbled_deepslate_", "white_terracotta", "light_gray_concrete");
            // Red boards and white birch frames.
            case NORDIC -> new Style("slate", c, "spruce_planks", "mangrove_planks", "stripped_spruce_wood", "mangrove_planks", "spruce_",
                "birch_", "stripped_spruce_", "stripped_birch_", "dark_oak_", "birch_", "white_terracotta", "yellow_terracotta");
            // Bright houses with brick footings and tiled roofs.
            case FAMILY, BEGINNER, BIKE_PARK -> new Style("tile", c, "spruce_planks", "birch_planks", "stripped_spruce_wood", "stripped_birch_wood",
                "stone_bricks", "bricks", "stone_brick_", "brick_", "white_terracotta", "orange_terracotta");
            // Trappers' cabins, logs with their bark on mossy stone.
            case FREERIDE -> new Style("snowy", c, "spruce_planks", "spruce_wood", "stripped_spruce_wood", "spruce_wood", "stone_brick",
                "mossy_stone_brick", "white_terracotta", "brown_terracotta");
            // Ochre walls of the southern valleys.
            case WHITE_WATER -> new Style("tile", c, "spruce_planks", "oak_planks", "stripped_spruce_wood", "stripped_oak_wood",
                "stone_brick", "mud_brick", "white_terracotta", "yellow_terracotta");
            default -> new Style("snowy", c);
        };
    }

    BlockState of(BlockState s) {
        Block to = known.computeIfAbsent(s.getBlock(), this::swap);
        if (to == s.getBlock()) {
            return s;
        }
        BlockState n = to.defaultBlockState();
        for (var p : s.getProperties()) {
            n = copy(s, n, p);
        }
        return n;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState a, BlockState b, Property<T> p) {
        return b.hasProperty(p) ? b.setValue(p, a.getValue(p)) : b;
    }

    private Block swap(Block b) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(b);
        String n = id.getPath();
        if (!id.getNamespace().equals("minecraft") || n.endsWith("_leaves")) {
            return b;
        }
        String to = null;
        if (n.equals("red_wool") || n.equals("red_carpet") || n.equals("red_bed")) {
            to = accent + n.substring(3);
        }
        for (int i = 0; i < rules.length && to == null; i += 2) {
            if (n.startsWith(rules[i])) {
                to = rules[i + 1] + n.substring(rules[i].length());
            }
        }
        return to == null ? b : BuiltInRegistries.BLOCK.getOptional(Identifier.parse(to)).orElse(b);
    }
}
