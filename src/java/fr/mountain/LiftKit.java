package fr.mountain;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import fr.mountain.LiftTrack.Head;
import fr.mountain.LiftTrack.Role;

/**
 * The simple way to a lift: choose it on a screen, click where it starts, click where it ends. Stations, pylons and cable
 * are built by themselves on any ground of any world, and everything can be taken down again, down to the last blade of grass.
 */
final class LiftKit {
    static final Identifier CHOOSE = Mountain.id("kit"), DISMANTLE = Mountain.id("kit_down");
    static final TicketType TICKET = new TicketType(0, TicketType.FLAG_LOADING);
    /** Opens the choice of the lift; filled in by the client. */
    static Consumer<Player> screen = p -> {
    };
    /** Time spent on a job in one tick, in nanoseconds, and chunks asked for at once. */
    private static final long SHARE = 18_000_000;
    private static final int FLYING = 20;

    private LiftKit() {
    }

    // ---- What is to be built ---------------------------------------------------------------
    /** The five sorts one chooses from, each with its models, the usual one first. */
    enum Sort {
        CARPET("Carpet", 160, .3, LiftKind.CARPET),
        DRAG("Drag lift", 900, .6, LiftKind.PLATTER, LiftKind.T_BAR, LiftKind.ROPE_TOW, LiftKind.DETACHABLE_PLATTER, LiftKind.BUTTON_REEL),
        CHAIR("Chairlift", 2200, .95, LiftKind.CHAIR, LiftKind.FIXED_CHAIR),
        GONDOLA("Gondola", 3000, 1.05, LiftKind.GONDOLA, LiftKind.PULSED, LiftKind.MIXED, LiftKind.FUNITEL, LiftKind.BI_CABLE, LiftKind.TRI_CABLE),
        CABLE_CAR("Cable car", 3000, 1.15, LiftKind.CABLE_CAR);

        final String label;
        final int longest;
        /** Steepest straight line between the two stations. */
        final double steep;
        final LiftKind[] models;

        Sort(String label, int longest, double steep, LiftKind... models) {
            this.label = label;
            this.longest = longest;
            this.steep = steep;
            this.models = models;
        }

        static Sort of(LiftKind k) {
            for (Sort s : values()) {
                for (LiftKind m : s.models) {
                    if (m == k) {
                        return s;
                    }
                }
            }
            return null;
        }
    }

    /** What the screen decides. */
    record Choice(LiftKind kind, int seats, int color, boolean cover) {
        static Choice of(ItemStack s) {
            CompoundTag t = Tags.of(s);
            LiftKind k = LiftKind.of(t.getStringOr("Car", ""));
            k = Sort.of(k) == null ? LiftKind.CHAIR : k;
            return new Choice(k, k.fit(t.getIntOr("Seats", k.usualSeats())), Math.floorMod(t.getIntOr("Color", 14), 16), t.getBooleanOr("Cover", false));
        }

        void write(CompoundTag t) {
            t.putString("Car", kind.name());
            t.putInt("Seats", seats);
            t.putInt("Color", color);
            t.putBoolean("Cover", cover);
        }

        /** Shortest line that leaves room for two stations and some cable. */
        int shortest() {
            return switch (kind.family) {
                case BELT -> 14;
                case TOW -> 40;
                case CHAIR -> 56;
                default -> kind == LiftKind.CABLE_CAR || kind.usualZone() > 12 ? 90 : 66;
            };
        }

        /** Why this lift cannot go from one point to the other, or null. */
        String refuse(BlockPos a, BlockPos b) {
            double flat = Math.hypot(b.getX() - a.getX(), b.getZ() - a.getZ());
            Sort s = Sort.of(kind);
            if (flat < shortest()) {
                return T.pack("Too short: %s m at least for this lift", shortest());
            }
            if (flat > s.longest) {
                return T.pack("Too long: %s m at most for this lift", s.longest);
            }
            return Math.abs(b.getY() - a.getY()) > flat * s.steep ? "Too steep: put the stations further apart, or choose a gondola or a cable car" : null;
        }

        /** The lift alone, without its line, for its measures. */
        Ropeway sample() {
            Ropeway r = new Ropeway(BlockPos.ZERO, new Head[] {new Head(0, 0, 0, Role.END), new Head(0, 0, 200, Role.END)}, false);
            dress(r);
            return r.build();
        }

        private void dress(Ropeway r) {
            r.kit = true;
            r.kind = kind;
            r.seats = seats;
            r.color = color;
            r.cover = cover;
            r.doors = 2;
            r.gap = kind.usualGap();
            r.speed = kind.speed + (kind.limit - kind.speed) * .5;
            r.service.wind = kind.wind;
        }
    }

    // ---- The kit in the hand ---------------------------------------------------------------
    static final class Kit extends Item {
        Kit() {
            super(Mountain.goods().stacksTo(16));
        }

        /** First station already chosen, or null; only in the world it was chosen in. */
        static BlockPos start(ItemStack s, Level l) {
            CompoundTag t = Tags.of(s);
            int[] a = Tags.ints(t, "Start");
            return a.length == 3 && t.getStringOr("World", "").equals(l.dimension().identifier().toString()) ? new BlockPos(a[0], a[1], a[2]) : null;
        }

        private static void start(ItemStack s, Level l, BlockPos p) {
            Tags.edit(s, t -> {
                if (p == null) {
                    t.remove("Start");
                    return;
                }
                t.putIntArray("Start", new int[] {p.getX(), p.getY(), p.getZ()});
                t.putString("World", l.dimension().identifier().toString());
            });
        }

        public boolean isFoil(ItemStack s) {
            return Tags.of(s).contains("Start");
        }

        public void appendHoverText(ItemStack s, TooltipContext ctx, net.minecraft.world.item.component.TooltipDisplay shown, Consumer<Component> out, TooltipFlag f) {
            Choice c = Choice.of(s);
            out.accept(T.of("%s • %s places", T.of(c.kind.label), c.seats).withStyle(ChatFormatting.AQUA));
            for (String t : new String[] {"Click in the air: choose the lift", "Click the ground twice: first station, second station", "Sneak + click: start again"}) {
                out.accept(T.of(t).withStyle(ChatFormatting.GRAY));
            }
        }

        public InteractionResult use(Level l, Player p, InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            if (p.isShiftKeyDown() && Tags.of(s).contains("Start")) {
                if (p instanceof ServerPlayer sp) {
                    start(s, l, null);
                    Mountain.info(sp, "First station forgotten");
                }
                return InteractionResult.SUCCESS;
            }
            if (l.isClientSide()) {
                screen.accept(p);
            }
            return InteractionResult.SUCCESS;
        }

        public InteractionResult useOn(UseOnContext c) {
            if (!(c.getLevel() instanceof ServerLevel l) || !(c.getPlayer() instanceof ServerPlayer p)) {
                return InteractionResult.SUCCESS;
            }
            ItemStack s = c.getItemInHand();
            if (p.isShiftKeyDown()) {
                start(s, l, null);
                Mountain.info(p, "First station forgotten");
                return InteractionResult.CONSUME;
            }
            BlockPos at = c.getClickedPos();
            BlockPos foot = at.atY(ground(l, at.getX(), at.getZ()));
            if (!p.mayBuild() || !l.mayInteract(p, foot)) {
                Mountain.info(p, "You may not build here");
                return InteractionResult.CONSUME;
            }
            if (Math.abs(foot.getY() - at.getY()) > 4) {
                Mountain.info(p, "A station needs the open sky above it");
                return InteractionResult.CONSUME;
            }
            BlockPos first = start(s, l);
            if (first == null) {
                start(s, l, foot);
                Mountain.info(p, "First station here • now click where the lift ends");
                l.playSound(null, at, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, .6f, 1);
                return InteractionResult.CONSUME;
            }
            Choice choice = Choice.of(s);
            String no = choice.refuse(first, foot);
            if (no == null && JOBS.stream().anyMatch(j -> j instanceof Work w && w.who.equals(p.getUUID()))) {
                no = "Your last lift is still being built";
            }
            if (no != null) {
                Mountain.info(p, no);
                return InteractionResult.CONSUME;
            }
            start(s, l, null);
            JOBS.add(new Work(l, p, choice, first, foot, !p.isCreative()));
            s.consume(1, p);
            Mountain.info(p, "The works begin");
            return InteractionResult.CONSUME;
        }
    }

    static void hear() {
        Wire.onServer(CHOOSE, (server, p, b) -> {
            CompoundTag t = b.readNbt();
            server.execute(() -> {
                for (InteractionHand h : InteractionHand.values()) {
                    ItemStack s = p.getItemInHand(h);
                    if (t != null && s.getItem() instanceof Kit) {
                        ItemStack told = s.copy();
                        Tags.edit(told, k -> k.merge(t.copy()));
                        // Read back and written again: only what makes sense stays.
                        Choice c = Choice.of(told);
                        Tags.edit(s, c::write);
                        return;
                    }
                }
            });
        });
        Wire.onServer(DISMANTLE, (server, p, b) -> {
            BlockPos id = b.readBlockPos();
            server.execute(() -> {
                ServerLevel l = p.level();
                Ropeway w = LiftNetwork.of(l).lifts.get(id);
                if (w == null || !w.kit || !w.near(p.getX(), p.getZ(), 40)) {
                    return;
                }
                if (!LiftNetwork.mayRun(p, w)) {
                    Mountain.info(p, T.pack("This lift belongs to %s", w.service.ownerName));
                } else if (LiftNetwork.of(l).aboard(w) > 0) {
                    Mountain.info(p, "Close the lift first: there are riders on it");
                } else {
                    LiftNetwork.of(l).gone(l, id);
                    takeDown(l, id, p);
                }
            });
        });
    }

    // ---- The ground, whoever made it ---------------------------------------------------------
    private static final Set<Block> EARTH = Set.of(Blocks.GRAVEL, Blocks.CLAY, Blocks.CALCITE, Blocks.DRIPSTONE_BLOCK, Blocks.SANDSTONE, Blocks.RED_SANDSTONE,
        Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE, Blocks.MAGMA_BLOCK, Blocks.PACKED_MUD, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE,
        Blocks.COBBLED_DEEPSLATE, Blocks.DIRT_PATH, Blocks.CACTUS, Blocks.SUGAR_CANE, Blocks.BAMBOO, Blocks.PUMPKIN, Blocks.MELON, Blocks.MOSS_CARPET,
        Blocks.SWEET_BERRY_BUSH, Blocks.AZALEA, Blocks.FLOWERING_AZALEA, Blocks.BROWN_MUSHROOM, Blocks.RED_MUSHROOM, Blocks.BROWN_MUSHROOM_BLOCK,
        Blocks.RED_MUSHROOM_BLOCK, Blocks.MUSHROOM_STEM, Blocks.POWDER_SNOW, Blocks.NETHERRACK, Blocks.END_STONE, Blocks.SOUL_SAND, Blocks.SOUL_SOIL);

    /** Nobody put it there: works may take its place. */
    static boolean natural(BlockState s) {
        return s.isAir() || s.canBeReplaced() || tree(s) || s.is(BlockTags.DIRT) || s.is(BlockTags.SUBSTRATE_OVERWORLD) || s.is(BlockTags.GRASS_BLOCKS)
            || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SNOW) || s.is(BlockTags.ICE) || s.is(BlockTags.TERRACOTTA)
            || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS) || s.is(BlockTags.ORES) || s.is(BlockTags.MOSS_BLOCKS) || s.is(BlockTags.MUD)
            || s.is(Mountain.piste) || s.is(Mountain.groomed) || EARTH.contains(s.getBlock());
    }

    private static boolean tree(BlockState s) {
        return s.is(BlockTags.LEAVES) || s.is(BlockTags.OVERWORLD_NATURAL_LOGS);
    }

    /** Highest block of a column that is neither a tree nor something lying on the ground. Water counts. */
    static int ground(Level l, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int y = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        for (; y > l.getMinY(); y--) {
            BlockState s = l.getBlockState(p.set(x, y, z));
            if (!s.getFluidState().isEmpty() || !tree(s) && !s.is(Blocks.SNOW) && !s.getCollisionShape(l, p).isEmpty() && !s.is(Blocks.BAMBOO)) {
                break;
            }
        }
        return y;
    }

    // ---- What was done, so that it can be undone ---------------------------------------------
    /** Every block a lift has changed: what was there, and what was put. */
    static final class Sheet implements Building.Notes {
        private final Long2IntOpenHashMap at = new Long2IntOpenHashMap();
        private final List<Long> where = new ArrayList<>();
        private final List<int[]> what = new ArrayList<>();
        private final List<BlockState> palette = new ArrayList<>();
        private final Map<BlockState, Integer> index = new HashMap<>();
        /** The lift runs; otherwise the works were interrupted, and are cleared away. */
        boolean finished;
        /** Whether a kit is given back when it is taken down. */
        boolean paid;

        private int colour(BlockState s) {
            return index.computeIfAbsent(s, k -> {
                palette.add(k);
                return palette.size() - 1;
            });
        }

        public void changed(BlockPos p, BlockState was, BlockState now) {
            long k = p.asLong();
            if (at.containsKey(k)) {
                what.get(at.get(k))[1] = colour(now);
                return;
            }
            at.put(k, where.size());
            where.add(k);
            what.add(new int[] {colour(was), colour(now)});
        }

        int size() {
            return where.size();
        }

        static Sheet read(CompoundTag t) {
            Sheet s = new Sheet();
            s.finished = t.getBooleanOr("Finished", false);
            s.paid = t.getBooleanOr("Paid", false);
            for (var n : t.getListOrEmpty("Palette")) {
                BlockState b = BlockState.CODEC.parse(NbtOps.INSTANCE, n).result().orElse(Blocks.AIR.defaultBlockState());
                s.palette.add(b);
                s.index.putIfAbsent(b, s.palette.size() - 1);
            }
            long[] at = t.getLongArray("At").orElse(new long[0]);
            int[] was = Tags.ints(t, "Was"), now = Tags.ints(t, "Now");
            for (int k = 0; k < Math.min(at.length, Math.min(was.length, now.length)); k++) {
                s.at.put(at[k], k);
                s.where.add(at[k]);
                s.what.add(new int[] {was[k], now[k]});
            }
            return s;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putBoolean("Finished", finished);
            t.putBoolean("Paid", paid);
            ListTag p = new ListTag();
            for (BlockState b : palette) {
                p.add(BlockState.CODEC.encodeStart(NbtOps.INSTANCE, b).result().orElseGet(CompoundTag::new));
            }
            t.put("Palette", p);
            t.putLongArray("At", where.stream().mapToLong(Long::longValue).toArray());
            t.putIntArray("Was", what.stream().mapToInt(w -> w[0]).toArray());
            t.putIntArray("Now", what.stream().mapToInt(w -> w[1]).toArray());
            return t;
        }
    }

    /** The sheets of one world, by the name of their lift. */
    static final class Archive extends SavedData {
        private static final SavedDataType<Archive> TYPE = Tags.saved("works", Archive::new, Archive::read, Archive::save);
        final Map<BlockPos, Sheet> sheets = new HashMap<>();
        /** Works cut short by the end of the last game have been looked for. */
        private boolean checked;

        static Archive of(ServerLevel l) {
            return l.getDataStorage().computeIfAbsent(TYPE);
        }

        static Archive read(CompoundTag t) {
            Archive a = new Archive();
            for (String k : t.keySet()) {
                a.sheets.put(BlockPos.of(Long.parseLong(k)), Sheet.read(t.getCompoundOrEmpty(k)));
            }
            return a;
        }

        CompoundTag save(CompoundTag t) {
            sheets.forEach((k, s) -> t.put(Long.toString(k.asLong()), s.save()));
            return t;
        }
    }

    // ---- Works, a little every tick -----------------------------------------------------------
    private static final List<Job> JOBS = new ArrayList<>();

    static void tick(ServerLevel l) {
        Archive a = Archive.of(l);
        if (!a.checked) {
            a.checked = true;
            a.sheets.forEach((id, s) -> {
                if (!s.finished) {
                    takeDown(l, id, null);
                }
            });
        }
        for (Job j : List.copyOf(JOBS)) {
            if (j.level == l && j.step()) {
                j.release();
                JOBS.remove(j);
            }
        }
    }

    static void stop() {
        JOBS.clear();
    }

    /** Takes down a lift that no longer runs. */
    static void takeDown(ServerLevel l, BlockPos id, ServerPlayer p) {
        Archive a = Archive.of(l);
        Sheet s = a.sheets.get(id);
        if (s == null || JOBS.stream().anyMatch(j -> j instanceof Undo u && u.id.equals(id))) {
            return;
        }
        s.finished = false;
        a.setDirty();
        JOBS.add(new Undo(l, id, s, p == null ? null : p.getUUID()));
    }

    private static void give(ServerLevel l, ServerPlayer p, BlockPos at, ItemStack kit) {
        if (p == null) {
            Block.popResource(l, at.above(2), kit);
        } else if (!p.getInventory().add(kit)) {
            p.drop(kit, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }

    /** Something done over many ticks, on chunks kept loaded meanwhile. */
    private abstract static class Job {
        final ServerLevel level;
        private final ArrayDeque<ChunkPos> todo = new ArrayDeque<>();
        private final Set<ChunkPos> flying = new HashSet<>(), held = new LinkedHashSet<>();
        private int asked;

        Job(ServerLevel level) {
            this.level = level;
        }

        final void need(Set<ChunkPos> chunks) {
            todo.addAll(chunks);
            asked = chunks.size();
        }

        /** Are all the chunks there? Asks for the next ones meanwhile. */
        final boolean loaded() {
            var cache = level.getChunkSource();
            flying.removeIf(q -> cache.getChunkNow(q.x(), q.z()) != null);
            while (flying.size() < FLYING && !todo.isEmpty()) {
                ChunkPos q = todo.poll();
                cache.addTicketWithRadius(TICKET, q, 0);
                held.add(q);
                flying.add(q);
            }
            return flying.isEmpty() && todo.isEmpty();
        }

        final double progress() {
            return asked == 0 ? 1 : (held.size() - flying.size()) / (double) asked;
        }

        final void release() {
            for (ChunkPos q : held) {
                level.getChunkSource().removeTicketWithRadius(TICKET, q, 0);
            }
            held.clear();
        }

        /** One tick of work; true when all is done. */
        abstract boolean step();
    }

    private static final class Undo extends Job {
        final BlockPos id;
        private final Sheet sheet;
        private final UUID who;
        private int left, kept;

        Undo(ServerLevel l, BlockPos id, Sheet s, UUID who) {
            super(l);
            this.id = id;
            sheet = s;
            this.who = who;
            left = s.size();
            Set<ChunkPos> chunks = new LinkedHashSet<>();
            for (long p : s.where) {
                chunks.add(new ChunkPos(BlockPos.getX(p) >> 4, BlockPos.getZ(p) >> 4));
            }
            need(chunks);
        }

        boolean step() {
            if (!loaded()) {
                return false;
            }
            long until = System.nanoTime() + SHARE;
            while (left > 0) {
                left--;
                BlockPos p = BlockPos.of(sheet.where.get(left));
                int[] w = sheet.what.get(left);
                BlockState now = level.getBlockState(p), put = sheet.palette.get(w[1]);
                boolean ours = now.is(put.getBlock());
                kept += ours ? 1 : 0;
                // What somebody has built there since stays.
                if (ours || now.isAir() || now.is(Blocks.SNOW)) {
                    level.setBlock(p, sheet.palette.get(w[0]), 2);
                }
                if ((left & 63) == 0 && System.nanoTime() > until) {
                    return false;
                }
            }
            Archive a = Archive.of(level);
            a.sheets.remove(id);
            a.setDirty();
            ServerPlayer p = who == null ? null : level.getServer().getPlayerList().getPlayer(who);
            if (p != null) {
                Mountain.info(p, "The lift is taken down");
            } else if (who == null) {
                // The game was closed in the middle of the works.
                for (ServerPlayer q : level.players()) {
                    if (q.blockPosition().distSqr(id) < 600 * 600) {
                        q.sendSystemMessage(T.of(sheet.paid ? "The works were interrupted: the ground is as before, the lift kit lies at the first station"
                            : "The works were interrupted: the ground is as before"));
                    }
                }
            }
            // The kit goes back into its box, unless the stations were plundered.
            if (sheet.paid && kept > sheet.size() * .9) {
                ItemStack kit = new ItemStack(Mountain.items.get("lift_kit"));
                give(level, p, id, kit);
            }
            return true;
        }
    }

    private enum Phase { LOADING, PLANNING, FELLING, GRADING, STATIONS, PYLONS, CLEARING }

    private static final class Work extends Job {
        final UUID who;
        private final Choice choice;
        /** Lower and upper station: the ground block in the middle of each. */
        private final BlockPos low, high;
        private final BlockPos id;
        private final Sheet sheet = new Sheet();
        private final Resort.Lift line;
        private final boolean straight;
        private final Map<Long, Integer> grounds = new HashMap<>();
        private Phase phase = Phase.LOADING;
        private Ropeway lift;
        private int at, ticks, rounds;

        Work(ServerLevel l, ServerPlayer p, Choice c, BlockPos a, BlockPos b, boolean paid) {
            super(l);
            who = p.getUUID();
            choice = c;
            low = a.getY() <= b.getY() ? a : b;
            high = low == a ? b : a;
            id = low;
            sheet.paid = paid;
            line = new Resort.Lift("", c.kind, c.seats, c.color, low.getX(), low.getY(), low.getZ(), high.getX(), high.getY(), high.getZ());
            straight = LiftPlanner.axis(line) != null;
            Set<ChunkPos> chunks = new LinkedHashSet<>();
            double n = line.length(), dx = (line.x2() - line.x1()) / n, dz = (line.z2() - line.z1()) / n;
            for (double s = -40; s <= n + 40; s += 8) {
                int half = s < 48 || s > n - 48 ? 40 : 16;
                for (int k = -half; k <= half; k += 8) {
                    chunks.add(new ChunkPos((int) Math.floor(line.x1() + dx * s - dz * k) >> 4, (int) Math.floor(line.z1() + dz * s + dx * k) >> 4));
                }
            }
            need(chunks);
        }

        private ServerPlayer player() {
            return level.getServer().getPlayerList().getPlayer(who);
        }

        /** Ground as it was before the works. */
        private int land(int x, int z) {
            return grounds.computeIfAbsent(BlockPos.asLong(x, 0, z), k -> ground(level, x, z));
        }

        private boolean say(String text) {
            ServerPlayer p = player();
            if (p != null && ticks % 10 == 0) {
                Mountain.info(p, text);
            }
            return false;
        }

        /** Nothing has been built yet: the kit is given back with the reason. */
        private boolean refuse(String why) {
            ServerPlayer p = player();
            if (p != null) {
                p.sendSystemMessage(T.of(why).withStyle(ChatFormatting.RED));
            }
            if (sheet.paid) {
                ItemStack kit = new ItemStack(Mountain.items.get("lift_kit"));
                Tags.edit(kit, choice::write);
                give(level, p, low, kit);
            }
            return true;
        }

        boolean step() {
            ticks++;
            return switch (phase) {
                case LOADING -> {
                    if (!loaded()) {
                        yield say(T.pack("Surveying the line: %s %%", (int) (progress() * 100)));
                    }
                    phase = Phase.PLANNING;
                    yield false;
                }
                case PLANNING -> plan();
                case FELLING -> fell();
                case GRADING -> grade();
                case STATIONS -> stations();
                case PYLONS -> pylons();
                case CLEARING -> finish();
            };
        }

        /** Height of the ground wanted under those who go up on it, metre after metre; null when they fly. */
        private double[] lane;
        /** Half width of that way, and how much it may be dug or raised. */
        private double wide;
        private static final int DEEP = 14;

        /** Skiers are pulled, and belts are laid, on a way as even as the ground allows; null when it would take a real earthwork. */
        private String level() {
            boolean belt = choice.kind.family == LiftKind.Family.BELT;
            int n = (int) Math.ceil(line.length());
            double[] raw = new double[n + 1], p = new double[n + 1];
            double steep = belt ? .32 : .7, dx = (line.x2() - line.x1()) / line.length(), dz = (line.z2() - line.z1()) / line.length();
            for (int s = 0; s <= n; s++) {
                raw[s] = land((int) Math.floor(line.x1() + .5 + dx * s), (int) Math.floor(line.z1() + .5 + dz * s));
            }
            for (int s = 0; s <= n; s++) {
                double sum = 0, count = 0;
                for (int k = Math.max(0, s - 9); k <= Math.min(n, s + 9); k++) {
                    sum += raw[k];
                    count++;
                }
                // Level at both ends, where the stations are.
                double in = Math.max(0, s - 7), out = Math.max(0, n - 7 - s);
                double lo = Math.max(line.y1() - steep * in, line.y2() - steep * out), hi = Math.min(line.y1() + steep * in, line.y2() + steep * out);
                p[s] = lo > hi ? (lo + hi) / 2 : Math.max(lo, Math.min(hi, sum / count));
            }
            for (int s = 1; s <= n; s++) {
                p[s] = Math.max(p[s - 1] - steep, Math.min(p[s - 1] + steep, p[s]));
            }
            for (int s = n - 1; s >= 0; s--) {
                p[s] = Math.max(p[s + 1] - steep, Math.min(p[s + 1] + steep, p[s]));
            }
            for (int s = 0; s <= n; s++) {
                if (Math.abs(p[s] - raw[s]) > DEEP) {
                    return "The ground is too rough for this lift: a chairlift or a gondola would fly over it";
                }
            }
            lane = p;
            wide = belt ? 2.5 : lift(null).gauge + 1.8;
            return null;
        }

        private Ropeway lift(Head[] heads) {
            return heads == null ? choice.sample() : new Ropeway(id, heads, false);
        }

        /** Height of the prepared way at a place, or NaN beside it; the first number is the distance to its edge. */
        private double[] way(double x, double z) {
            double n = line.length(), dx = (line.x2() - line.x1()) / n, dz = (line.z2() - line.z1()) / n;
            double s = (x - line.x1() - .5) * dx + (z - line.z1() - .5) * dz, off = Math.abs((x - line.x1() - .5) * dz - (z - line.z1() - .5) * dx) - wide;
            return s < 0 || s > n ? null : new double[] {Math.max(0, off), lane[(int) Math.round(Math.min(lane.length - 1, s))]};
        }

        /** Digs and fills the way, with banks on both sides. */
        private boolean grade() {
            int m = (int) wide + DEEP, x1 = Math.min(line.x1(), line.x2()) - m, x2 = Math.max(line.x1(), line.x2()) + m;
            int z1 = Math.min(line.z1(), line.z2()) - m, z2 = Math.max(line.z1(), line.z2()) + m;
            long until = System.nanoTime() + SHARE;
            Building b = builder(BlockPos.ZERO, 0);
            for (; at <= x2 - x1; at++) {
                int x = x1 + at;
                for (int z = z1; z <= z2; z++) {
                    double[] w = way(x + .5, z + .5);
                    if (w == null || w[0] > DEEP) {
                        continue;
                    }
                    int g = land(x, z), y = (int) Math.floor(Math.max(w[1] - w[0], Math.min(w[1] + w[0], g)) + .5);
                    BlockPos top = new BlockPos(x, g, z);
                    if (w[0] > 0 && (y == g || !natural(level.getBlockState(top)))) {
                        continue;
                    }
                    BlockState skin = level.getBlockState(top);
                    boolean white = level.getBlockState(top.above()).is(Blocks.SNOW) && w[0] > 0;
                    if (!skin.getFluidState().isEmpty() || skin.is(BlockTags.ICE)) {
                        skin = Blocks.GRAVEL.defaultBlockState();
                    }
                    for (int q = g + 1; q < y; q++) {
                        b.raw(top.atY(q), (skin.is(BlockTags.SAND) ? Blocks.SANDSTONE : Blocks.DIRT).defaultBlockState());
                    }
                    for (int q = y + 1; q <= Math.max(g + 1, y + 2); q++) {
                        b.raw(top.atY(q), Blocks.AIR.defaultBlockState());
                    }
                    b.raw(top.atY(y), w[0] == 0 && b.snowy ? Mountain.piste.defaultBlockState() : skin);
                    if (white) {
                        b.raw(top.atY(y + 1), Blocks.SNOW.defaultBlockState());
                    }
                    grounds.put(BlockPos.asLong(x, 0, z), y);
                }
                if (System.nanoTime() > until) {
                    at++;
                    return say("Levelling the way up");
                }
            }
            at = 0;
            phase = Phase.STATIONS;
            return false;
        }

        private boolean plan() {
            boolean belt = choice.kind.family == LiftKind.Family.BELT;
            if (belt || choice.kind.family == LiftKind.Family.TOW) {
                String rough = level();
                if (rough != null) {
                    return refuse(rough);
                }
            }
            Head[] heads = LiftPlanner.plan(new LiftPlanner.Land() {
                public double top(double x, double z) {
                    double[] w = lane == null ? null : way(x, z);
                    return w != null && w[0] < 1 ? w[1] + (belt ? 1 : 1.5) : land((int) Math.floor(x), (int) Math.floor(z)) + 1;
                }

                public boolean free(int x, int z) {
                    for (int i = -1; i <= 1; i++) {
                        for (int j = -1; j <= 1; j++) {
                            if (!natural(level.getBlockState(new BlockPos(x + i, land(x + i, z + j), z + j)))) {
                                return false;
                            }
                        }
                    }
                    return true;
                }
            }, line);
            String no = LiftBuilder.unfit(choice.kind, heads);
            if (heads.length > LiftNetwork.MAX_HEADS) {
                no = "This cable has enough supports";
            }
            for (Head h : heads) {
                if (h.y() + 4 > level.getMaxY()) {
                    no = "Too high for this world: choose a lower upper station";
                }
            }
            if (no != null) {
                return refuse(no);
            }
            lift = lift(heads);
            choice.dress(lift);
            lift.clock = new LiftClock(level.getGameTime(), 0);
            lift.name = T.pack("%s %s", choice.kind.label, LiftNetwork.of(level).lifts.all().size() + 1);
            ServerPlayer p = player();
            if (p != null) {
                lift.service.owner = who;
                lift.service.ownerName = p.getGameProfile().name();
            }
            lift.build();
            for (Ropeway o : LiftNetwork.around(level, heads[0].x(), heads[0].z(), 4000)) {
                if (LiftClearance.crosses(lift, o)) {
                    return refuse(T.pack("Meets another lift: %s", o.name));
                }
            }
            for (int end = 0; end < 2; end++) {
                BlockPos built = built(end == 0);
                if (built != null) {
                    return refuse(T.pack("Something is already built where a station would stand: %s", built.getX() + " " + built.getY() + " " + built.getZ()));
                }
            }
            if (!belt) {
                for (Head h : heads) {
                    int x = (int) Math.floor(h.x()), z = (int) Math.floor(h.z());
                    BlockPos g = new BlockPos(x, land(x, z), z);
                    if (!h.station() && !natural(level.getBlockState(g))) {
                        return refuse(T.pack("Something is already built where a pylon would stand: %s", g.getX() + " " + g.getY() + " " + g.getZ()));
                    }
                }
            }
            Archive a = Archive.of(level);
            a.sheets.put(id, sheet);
            a.setDirty();
            phase = Phase.FELLING;
            return false;
        }

        /** Direction in which the line leaves a station. */
        private int facing(boolean lower) {
            int f = ResortDraft.facing(line.x2() - line.x1(), line.z2() - line.z1());
            return lower ? f : f + 2 & 3;
        }

        /** Work of men in the place of a station, or null. */
        private BlockPos built(boolean lower) {
            int[] e = Stations.extent(lift);
            Building b = Building.live(level, lower ? low : high, facing(lower), false, this::land, null);
            for (int x = -e[0]; x <= e[0]; x++) {
                for (int z = -e[1]; z <= e[2]; z++) {
                    BlockPos p = b.at(x, 0, z);
                    for (int y = 0; y <= e[3]; y++) {
                        BlockPos q = p.above(y);
                        if (!natural(level.getBlockState(q))) {
                            return q;
                        }
                    }
                }
            }
            return null;
        }

        /** Trees go first, whole: along the cable, as wide as the vehicles, and where the stations will stand. */
        private boolean fell() {
            long until = System.nanoTime() + SHARE;
            double n = line.length(), dx = (line.x2() - line.x1()) / n, dz = (line.z2() - line.z1()) / n;
            int reach = Math.max(Stations.extent(lift)[0], 18) + Building.BANK + 4;
            for (; at < n + 2 * reach; at++) {
                double s = at - reach;
                boolean end = s < reach || s > n - reach;
                int half = end ? reach : (int) Math.ceil(lift.gauge + lift.width() / 2 + 1.6);
                for (double k = -half; k <= half; k += .7) {
                    int x = (int) Math.floor(line.x1() + .5 + dx * s - dz * k), z = (int) Math.floor(line.z1() + .5 + dz * s + dx * k);
                    int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), g = land(x, z);
                    for (int y = top; y > g; y--) {
                        BlockPos p = new BlockPos(x, y, z);
                        BlockState b = level.getBlockState(p);
                        if (b.is(BlockTags.OVERWORLD_NATURAL_LOGS)) {
                            cut(p);
                        } else if (b.is(BlockTags.LEAVES) && trunk(p) != null) {
                            cut(trunk(p));
                            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                        } else if (tree(b) || b.is(Blocks.SNOW) && level.getBlockState(p.below()).isAir()) {
                            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
                if (System.nanoTime() > until) {
                    return say(T.pack("Clearing the way: %s %%", (int) (100 * at / (n + 2 * reach))));
                }
            }
            at = 0;
            phase = lane == null ? Phase.STATIONS : Phase.GRADING;
            return false;
        }

        /** The log a leaf hangs from, or null. */
        private BlockPos trunk(BlockPos leaf) {
            for (BlockPos q : BlockPos.betweenClosed(leaf.offset(-2, -2, -2), leaf.offset(2, 0, 2))) {
                if (level.isLoaded(q) && level.getBlockState(q).is(BlockTags.OVERWORLD_NATURAL_LOGS)) {
                    return q.immutable();
                }
            }
            return null;
        }

        /** Cuts one tree down with its crown, so that no half of it is left standing on air. */
        private void cut(BlockPos from) {
            ArrayDeque<BlockPos> next = new ArrayDeque<>(List.of(from));
            Set<BlockPos> logs = new HashSet<>(Set.of(from));
            while (!next.isEmpty() && logs.size() < 260) {
                BlockPos p = next.poll();
                for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
                    if (level.isLoaded(q) && level.getBlockState(q).is(BlockTags.OVERWORLD_NATURAL_LOGS) && logs.add(q.immutable())) {
                        next.add(q.immutable());
                    }
                }
            }
            Set<BlockPos> crown = new LinkedHashSet<>(logs);
            for (BlockPos p : logs) {
                for (BlockPos q : BlockPos.betweenClosed(p.offset(-3, -1, -3), p.offset(3, 3, 3))) {
                    if (level.isLoaded(q) && level.getBlockState(q).is(BlockTags.LEAVES)) {
                        crown.add(q.immutable());
                    }
                }
            }
            for (BlockPos p : crown) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                if (level.getBlockState(p.above()).is(Blocks.SNOW)) {
                    level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }

        private boolean snowy(BlockPos p) {
            BlockState top = level.getBlockState(p), over = level.getBlockState(p.above());
            return top.is(BlockTags.SNOW) || over.is(BlockTags.SNOW) || top.is(Mountain.piste) || over.is(Mountain.groomed)
                || level.getBiome(p).value().coldEnoughToSnow(p, level.getSeaLevel()) && level.dimension() != Mountain.WORLD;
        }

        private Building builder(BlockPos p, int dir) {
            return Building.live(level, p, dir, snowy(low) || snowy(high), this::land, sheet);
        }

        private boolean stations() {
            boolean lower = at == 0;
            BlockPos p = lower ? low : high;
            // The banks read the ground around: it has to be known before anything moves.
            int r = Stations.extent(lift)[0] + 30;
            for (int x = -r; x <= r && at < 2; x++) {
                for (int z = -r; z <= r; z++) {
                    if (level.isLoaded(p.offset(x, 0, z))) {
                        land(p.getX() + x, p.getZ() + z);
                    }
                }
            }
            Building b = Building.live(level, p, facing(lower), snowy(p), this::land, sheet);
            Stations.station(b, lift, lower, straight);
            b.finish();
            if (choice.kind.family != LiftKind.Family.BELT) {
                head(lift.heads[lower ? 0 : lift.heads.length - 1], "bullwheel");
            }
            Archive.of(level).setDirty();
            level.playSound(null, p, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 1, .8f);
            say("Building the stations");
            if (++at == 2) {
                at = 1;
                phase = Phase.PYLONS;
            }
            return false;
        }

        private void head(Head h, String block) {
            BlockPos p = BlockPos.containing(h.x(), h.y(), h.z());
            BlockState s = Mountain.blocks.get(block).defaultBlockState();
            sheet.changed(p, level.getBlockState(p), s);
            level.setBlock(p, s, 2);
        }

        private boolean pylons() {
            if (choice.kind.family == LiftKind.Family.BELT) {
                int m = 16;
                Building b = builder(BlockPos.ZERO, 0);
                Stations.cutting(this::land, level, b::raw, Math.min(line.x1(), line.x2()) - m, Math.min(line.z1(), line.z2()) - m,
                    Math.max(line.x1(), line.x2()) + m, Math.max(line.z1(), line.z2()) + m, line, lift);
                phase = Phase.CLEARING;
                return false;
            }
            for (int k = 0; k < 2 && at < lift.heads.length - 1; k++, at++) {
                Head h = lift.heads[at];
                int x = (int) Math.floor(h.x()), z = (int) Math.floor(h.z()), g = land(x, z);
                // In a lake the mast stands on the bottom.
                while (g > level.getMinY() + 4 && !level.getBlockState(new BlockPos(x, g, z)).getFluidState().isEmpty()) {
                    g--;
                }
                Building b = builder(BlockPos.ZERO, 0);
                Stations.pylon(b, lift, x, z, h.y(), g);
                b.finish();
                head(h, h.role() == Role.COMPRESSION ? "compression_head" : "pylon_head");
            }
            say(T.pack("Raising the pylons: %s of %s", Math.min(at, lift.heads.length - 2), lift.heads.length - 2));
            if (at >= lift.heads.length - 1) {
                phase = Phase.CLEARING;
            }
            return false;
        }

        /** Whatever still stands in the way of the vehicles is dug out, then the lift starts. */
        private boolean finish() {
            List<BlockPos> found = new ArrayList<>();
            LiftClearance.sweep(level, lift, 0, lift.track.length, found);
            boolean dug = false;
            for (BlockPos p : found) {
                BlockState s = level.getBlockState(p);
                if (natural(s)) {
                    sheet.changed(p, s, Blocks.AIR.defaultBlockState());
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                    dug = true;
                }
            }
            if (dug && ++rounds < 60) {
                return say("Testing the line");
            }
            sheet.finished = true;
            Archive.of(level).setDirty();
            LiftNetwork r = LiftNetwork.of(level);
            r.inspect(level, lift);
            lift.powered = r.signal(level, lift);
            r.regulate(level, lift);
            r.changed(level, lift);
            ServerPlayer p = player();
            if (p != null) {
                Logbook.grant(p, "engineer");
                p.sendSystemMessage(T.of("%s is open: %s m long, %s m of climb, %s vehicles", T.of(lift.name), (int) lift.track.top, (int) lift.drop(), lift.count).withStyle(ChatFormatting.GREEN));
                p.sendSystemMessage(T.of("Click a wheel or the desk in the cabin to set it up or to take it down").withStyle(ChatFormatting.GRAY));
                if (lift.obstructed) {
                    Support.obstacles(level, p, lift);
                }
                level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, .8f, 1.2f);
            }
            return true;
        }
    }
}
