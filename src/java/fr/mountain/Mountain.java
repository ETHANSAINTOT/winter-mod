package fr.mountain;

import net.minecraft.world.level.block.sounds.BlockSoundSets;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.*;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

@Mod("mountain")
public final class Mountain {
    static Identifier id(String key) {
        return Identifier.fromNamespaceAndPath("mountain", key);
    }

    public static final ResourceKey<Level> WORLD = ResourceKey.create(Registries.DIMENSION, id("world"));
    static final Identifier RELIEF = id("relief"), STATE = id("etat"), RULES = id("rules");
    static final Map<String, Item> items = new LinkedHashMap<>();
    static final Map<String, Gate> gates = new LinkedHashMap<>();
    static final Map<String, Block> blocks = new LinkedHashMap<>();
    static Block piste, groomed, inrun, rail, slide, mat;
    static EntityType<Ride> RIDE;
    static EntityType<RopeParty> ROPE_PARTY;
    static EntityType<LiftVehicle> LIFT_VEHICLE;
    static Item sled, harness;
    static BlockEntityType<DirectionBoard.BoardText> boardText;
    /** What one rides, then what one carries, in creative-tab order. */
    static final String[] RIDES = {"skis", "piste_skis", "slalom_skis", "giant_skis", "allmountain_skis", "powder_skis", "touring_skis",
        "nordic_skis", "speed_skis", "jump_skis",
        "park_skis", "snowboard", "slalom_board", "powder_board", "park_board", "sled", "evacuation_sled", "raft", "paraglider", "wingsuit",
        "snowmobile", "rescue_snowmobile", "groomer", "winch_groomer", "snowplough", "maintenance_truck", "shuttle", "quad",
        "downhill_bike", "electric_bike", "helicopter"};
    static final String[] TOOLS = {"pass", "altimeter", "harness", "axes", "wand", "lift_pass", "phone", "transceiver", "probe", "toolbox",
        "jerrycan"};
    /** First height where nothing can be built any more. */
    public static final int LIMIT = 5751;

    /** One block is one metre, and the sea is at zero. */
    static String altitude(int y) {
        return y + " m";
    }

    /** Name of what is being made: blocks and items have to know it from the start. */
    private static String making;

    static BlockBehaviour.Properties named(BlockBehaviour.Properties p) {
        return p.setId(ResourceKey.create(Registries.BLOCK, id(making)));
    }

    static BlockBehaviour.Properties props() {
        return named(BlockBehaviour.Properties.of());
    }

    static BlockBehaviour.Properties like(Block b) {
        return named(BlockBehaviour.Properties.ofFullCopy(b)).overrideDescription("block.mountain." + making);
    }

    static Item.Properties goods() {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id(making)));
    }

    static <T extends Item> T item(String name, Supplier<T> make) {
        making = name;
        T item = Registry.register(BuiltInRegistries.ITEM, id(name), make.get());
        items.put(name, item);
        return item;
    }

    private static <T extends Block> T bare(String name, Supplier<T> make) {
        making = name;
        return Registry.register(BuiltInRegistries.BLOCK, id(name), make.get());
    }

    static Block block(String name, Supplier<Block> make) {
        Block b = bare(name, make);
        blocks.put(name, b);
        item(name, () -> new BlockItem(b, goods().useBlockDescriptionPrefix()) {
            public void appendHoverText(ItemStack s, TooltipContext ctx, TooltipDisplay shown, Consumer<Component> out, TooltipFlag f) {
                if (b instanceof Told t) {
                    t.tell(out);
                }
            }
        });
        return b;
    }

    /** A block with a word to say about itself in the inventory. */
    interface Told {
        void tell(Consumer<Component> out);
    }

    static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> b) {
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, id(name), b.build(ResourceKey.create(Registries.ENTITY_TYPE, id(name))));
    }

    private static <T extends Entity> EntityType<T> entity(String name, EntityType.EntityFactory<T> f, float w, float h) {
        return entity(name, EntityType.Builder.of(f, MobCategory.MISC).sized(w, h).clientTrackingRange(10).updateInterval(1).dontTrackDeltas());
    }

    private static boolean done;

    public Mountain(IEventBus bus) {
        bus.addListener(RegisterEvent.class, e -> {
            // All the registries are open during the whole of this stage: everything is made at once, in the order it needs.
            if (!done) {
                done = true;
                make();
            }
        });
        bus.addListener(Wire::register);
        bus.addListener(EntityAttributeCreationEvent.class, e -> e.put(Rescue.PATROLLER, Rescue.Patroller.attributes().build()));
        Settings.loadServer();
        listen(NeoForge.EVENT_BUS);
        hear();
    }

    private static void make() {
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("terrain"), Massif.CODEC);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, id("terrain"), Terrain.CODEC);
        Places.Site.register();
        RIDE = entity("mount", Ride::new, .95f, .45f);
        ROPE_PARTY = entity("rope_party", RopeParty::new, .6f, 1.8f);
        // A vehicle exists only under its riders: nothing of it goes to disk, the network remembers who sat where.
        LIFT_VEHICLE = entity("lift_vehicle", EntityType.Builder.<LiftVehicle>of(LiftVehicle::new, MobCategory.MISC).sized(2.4f, 2.2f)
            .clientTrackingRange(10).updateInterval(1).dontTrackDeltas());
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, id("powder"), Avalanche.POWDER);
        for (String name : TOOLS) {
            item(name, () -> new Gear(name));
        }
        item("avalanche_shovel", () -> new Item(goods().shovel(ToolMaterial.IRON, 2, -2.6f).durability(400)));
        for (String name : RIDES) {
            item(name, () -> new Gear(name));
        }
        // What one sits on in an alpine coaster: it belongs to its rails and is never carried.
        sled = item(Coaster.SLED, () -> new Gear(Coaster.SLED));
        items.remove(Coaster.SLED);
        harness = item(Zipline.HARNESS, () -> new Gear(Zipline.HARNESS));
        items.remove(Zipline.HARNESS);
        item("avalanche_charge", Rescue.Charge::new);
        item("biathlon_rifle", Rifle::new);
        Registry.register(net.neoforged.neoforge.registries.NeoForgeRegistries.ENTITY_DATA_SERIALIZERS, id("tag"), LiftVehicle.TAG);
        Registry.register(BuiltInRegistries.TICKET_TYPE, id("ahead"), Ahead.TICKET);
        Registry.register(BuiltInRegistries.TICKET_TYPE, id("pregen"), Pregen.TICKET);
        Registry.register(BuiltInRegistries.TICKET_TYPE, id("works"), LiftKit.TICKET);
        Rescue.register();
        Outfit.register();
        for (String name : new String[] {"start", "red_gate", "blue_gate", "red_giant", "blue_giant", "finish"}) {
            Gate g = bare(name, () -> Gate.create(name));
            gates.put(name, g);
            item(name, () -> new Gate.Kit(g));
        }
        block("piste_marker", () -> new PisteMarker());
        Block sign = block("direction_board", () -> new DirectionBoard());
        boardText = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("direction_board"), new BlockEntityType<>(DirectionBoard.BoardText::new, sign));
        block("climbing_hold", () -> new ClimbingHold());
        block("auto_belay", () -> new AutoBelay());
        block("abseil_anchor", () -> new AbseilAnchor());
        piste = block("corduroy", () -> new Block(Mountain.like(Blocks.SNOW_BLOCK).strength(.5f)));
        groomed = block("groomed", () -> new Layer());
        inrun = block("inrun", () -> new Layer());
        slide = block("natural_slide", () -> new WaterSlide());
        rail = block("rail", () -> new Rail());
        block("lift_gate", () -> new LiftGate());
        block("bullwheel", () -> new Support(LiftTrack.Role.END));
        block("pylon_head", () -> new Support(LiftTrack.Role.PYLON));
        block("station_wheel", () -> new Support(LiftTrack.Role.STATION));
        block("control_desk", () -> new ControlDesk(false));
        block("control_room", () -> new ControlDesk(true));
        block("ticket_machine", () -> new TicketMachine());
        mat = block("boarding_mat", () -> new Block(Mountain.like(Blocks.STONE).sound(BlockSoundSets.WOOL)));
        item("resort_map", () -> new Plan.Leaflet());
        item("guide_book", () -> new GuideBook());
        item("lift_kit", () -> new LiftKit.Kit());
        item("weather_tablet", () -> new Zones.Tablet());
        item("haul_cable", () -> new Support.Cable());
        block("helipad", () -> new Helipad());
        block("safety_net", () -> new SafetyNet());
        block("cleared_paving", () -> new Block(Mountain.like(Blocks.STONE_BRICKS)));
        block("snowy_roof",
            () -> new StairBlock(Blocks.SPRUCE_PLANKS.defaultBlockState(), Mountain.like(Blocks.SPRUCE_PLANKS)));
        block("snowy_roof_slab", () -> new SlabBlock(Mountain.like(Blocks.SPRUCE_PLANKS)));
        block("slate_roof",
            () -> new StairBlock(Blocks.DEEPSLATE_TILES.defaultBlockState(), Mountain.like(Blocks.DEEPSLATE_TILES)));
        block("slate_roof_slab", () -> new SlabBlock(Mountain.like(Blocks.DEEPSLATE_TILES)));
        block("tile_roof", () -> new StairBlock(Blocks.BRICKS.defaultBlockState(), Mountain.like(Blocks.BRICKS)));
        block("tile_roof_slab", () -> new SlabBlock(Mountain.like(Blocks.BRICKS)));
        Fittings.register();
        block("maker", () -> new Terminal(false));
        block("terminal", () -> new Terminal(true));
        for (String name : new String[] {"boost", "rescue", "beacon"}) {
            block(name, () -> new Block(Mountain.props().strength(1.6f).lightLevel(state -> name.equals("beacon") ? 15 : 5)));
        }
        for (String name : new String[] {"rope", "barrier"}) {
            block(name, () -> new FenceBlock(Mountain.like(Blocks.OAK_FENCE)));
        }
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("world"), CreativeModeTab.builder()
            .title(Component.literal("Mountain"))
            .icon(() -> new ItemStack(items.get("pass")))
            .displayItems((ctx, out) -> items.values().forEach(out::accept)).build());
    }

    /** What the mod does when something happens in the game. */
    private static void listen(IEventBus game) {
        game.addListener(RegisterCommandsEvent.class, e -> {
            SignMaker.register(e.getDispatcher());
            Guide.register(e.getDispatcher());
            e.getDispatcher().register(
                net.minecraft.commands.Commands.literal("logbook").executes(c -> Logbook.show(c.getSource().getPlayerOrException())));
        });
        game.addListener(ServerAboutToStartEvent.class, e -> SaveFormat.check(e.getServer()));
        game.addListener(ServerStartedEvent.class, e -> {
            var alps = e.getServer().getLevel(WORLD);
            if (alps != null) {
                Terrain.seed = Massif.reliefSeed(alps.getChunkSource().randomState());
            }
        });
        game.addListener(ServerTickEvent.Post.class, e -> {
            var server = e.getServer();
            for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
                Race.tick(p);
                LiftRiders.follow(p);
                Stats.tick(p);
                Ahead.tick(p);
            }
            LiftInspector.tick(server);
        });
        game.addListener(LevelTickEvent.Post.class, e -> {
            if (e.getLevel() instanceof ServerLevel l) {
                Pregen.tick(l);
                LiftNetwork.tick(l);
                LiftKit.tick(l);
                Zones.tick(l);
                SnowCover.tick(l);
                Avalanche.tick(l);
                Contest.tick(l);
                Rescue.tick(l);
            }
        });
        game.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                LiftRiders.changedWorld(p);
                ServerLevel left = p.level().getServer().getLevel(e.getFrom());
                if (left != null) {
                    SnowCover.of(left).leave(p.getUUID());
                }
                Zones.of(p.level()).send(p);
                SnowCover.of(p.level()).sendFall(p);
            }
        });
        game.addListener(net.neoforged.neoforge.event.server.ServerStartedEvent.class, e -> Zones.open(e.getServer().overworld()));
        game.addListener(ServerStoppedEvent.class, e -> {
            LiftNetwork.stop();
            LiftKit.stop();
            Avalanche.stop();
            Contest.clear();
            Rescue.clear();
            Weather.forced = null;
            Weather.still = Long.MIN_VALUE;
            Zones.stop();
            Works.stop();
        });
        game.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                // The client rebuilds rivers, lifts and names from the seed of the relief alone.
                var buf = Wire.sheet();
                buf.writeLong(Terrain.seed);
                Wire.send(p, RELIEF, buf);
                LiftRiders.join(p);
                GuideBook.welcome(p);
                SaveFormat.warn(p);
                rules(p);
                Zones.of(p.level()).send(p);
                SnowCover.of(p.level()).sendFall(p);
            }
        });
        game.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                Race.leave(p);
                LiftRiders.leave(p);
                Stats.leave(p);
                p.level().getServer().getAllLevels().forEach(l -> SnowCover.of(l).leave(p.getUUID()));
            }
        });
    }

    /** What the players ask the server. */
    private static void hear() {
        Contest.receive();
        LiftKit.hear();
        Zones.hear();
        Wire.onServer(Plan.PRINT, (server, p, buf) -> {
            int n = buf.readByte();
            server.execute(() -> Plan.give(p, n == 3 ? 3 : 1));
        });
        Wire.onServer(ControlRoom.ASK,
            (server, p, buf) -> server.execute(() -> ControlRoom.tell(p)));
        Wire.onServer(ControlRoom.ORDER, (server, p, buf) -> {
            var t = buf.readNbt();
            if (t != null) {
                server.execute(() -> ControlRoom.order(p, t));
            }
        });
        Wire.onServer(SkiPass.BUY, (server, p, buf) -> {
            var at = buf.readBlockPos();
            int k = buf.readByte();
            server.execute(() -> SkiPass.buy(p, at, k));
        });
        Wire.onServer(LiftNetwork.SET, (server, p, buf) -> {
            var t = buf.readNbt();
            if (t != null) {
                server.execute(() -> LiftNetwork.configure(p, t));
            }
        });
        Wire.onServer(STATE, (server, p, buf) -> {
            int id = buf.readVarInt();
            float spin = buf.readFloat(), flip = buf.readFloat(), lean = buf.readFloat();
            byte flags = buf.readByte(), event = buf.readByte();
            int points = buf.readVarInt();
            String text = buf.readUtf(120);
            server.execute(() -> {
                if (p.getVehicle() instanceof Ride r && r.getId() == id && r.getFirstPassenger() == p) {
                    r.receive(p, spin, flip, lean, flags);
                    if (event != Ride.NONE) {
                        Race.event(p, r, event, Math.max(0, Math.min(6000, points)), text);
                    }
                }
            });
        });
    }

    /** Distance of the outside camera from what somebody rides. */
    public static double distance(Entity vehicle) {
        return vehicle instanceof Ride r && Machine.is(r.gear()) ? Machine.of(r.gear()).distance() : vehicle instanceof LiftVehicle ? 7 : 0;
    }

    /**
     * Temperature the game reckons with at a place of the mountains, below zero for frost; -10 anywhere else. The sea level
     * tells the two apart: ours alone is at one metre.
     */
    public static float frost(BlockPos p, int sea) {
        if (sea != 1 || Terrain.seed == 0) {
            return sea == 63 && Zones.white(p.getX(), p.getZ()) ? -.4f : -10;
        }
        var c = Alps.sample(Terrain.seed, p.getX(), p.getZ());
        // Torrents run too fast to freeze.
        boolean running = c.surface() == Alps.Surface.RIVER || c.surface() == Alps.Surface.BED;
        return !running && (c.ground() >= c.snow() || p.getY() > Climates.HIGHEST) ? -.4f : .8f;
    }

    /** Does it rain or snow over a place? Worlds without zones answer for themselves. */
    public static boolean rains(Level l, int x, int z, boolean usual) {
        return Zones.zoned(l) ? Weather.raining(l, x, z) : usual;
    }

    public static boolean storms(Level l, int x, int z, boolean usual) {
        return Zones.zoned(l) ? Weather.thundering(l, x, z) && l.getRandom().nextFloat() < Weather.at(l, x, z).thunder() : usual;
    }

    /** Rain or thunder a player sees, or -1 to leave it to the game. */
    public static float shown(Level l, boolean storm, float part) {
        return l.isClientSide() ? Weather.shown(storm, part) : -1;
    }

    public static boolean weather(ServerLevel l) {
        return Weather.rule(l);
    }

    /** Rules of the server and weather ordered by an operator, for the computers of the players. */
    static void rules(ServerPlayer p) {
        if (!Wire.hears(p, RULES)) {
            return;
        }
        var b = Wire.sheet();
        b.writeUtf(Settings.encode());
        b.writeByte(Weather.forced == null ? -1 : Weather.forced.ordinal());
        b.writeLong(Weather.still);
        Wire.send(p, RULES, b);
    }

    static void info(ServerPlayer p, String text) {
        p.sendOverlayMessage(T.of(text));
    }

    static void info(ServerPlayer p, Component text) {
        p.sendOverlayMessage(text);
    }

    static String held(Player p) {
        return p.getMainHandItem().getItem() instanceof Gear g ? g.name : "";
    }

    /** What the player is riding, or nothing. */
    public static String active(Player p) {
        return p.getVehicle() instanceof Ride r ? r.gear() : "";
    }

    public static boolean sliding(Player p) {
        return p.getBlockStateOn().is(slide) && p.getDeltaMovement().horizontalDistance() > .2;
    }

    static class Gear extends Item {
        final String name;

        Gear(String name) {
            super(Mountain.goods().stacksTo(1));
            this.name = name;
        }

        boolean ridden() {
            return !List.of(TOOLS).contains(name);
        }

        public void appendHoverText(ItemStack s, TooltipContext ctx, TooltipDisplay shown, Consumer<Component> out, TooltipFlag f) {
            for (String t : switch (name) {
                case "pass" -> new String[] {"Click: travel", "Sneak + click: choose the shuttle"};
                case "altimeter" -> new String[] {"Click: change destination"};
                case "harness" -> new String[] {"Keep it on you to climb and abseil"};
                case "axes" -> new String[] {"In hand: ice falls and walls"};
                case "wand" -> new String[] {"Links start, gates and finish"};
                case "paraglider", "wingsuit" ->
                    new String[] {"Click on the ground: lay out, then click to strap in", "Click in the air: opens at once"};
                case "lift_pass" -> new String[] {"Click: read it • Sneak + click at a desk: renew it"};
                case "phone" -> new String[] {"Click: map, lifts, runs, weather, friends"};
                case "transceiver" -> new String[] {"Keep it on you • In hand: searches for the others"};
                case "probe" -> new String[] {"Click on the snow: is anybody under it?"};
                case "toolbox" -> new String[] {"Click on a lift station: inspect and repair"};
                case "jerrycan" -> new String[] {"Click on a machine: twenty minutes of fuel"};
                default -> new String[] {"Click: lay down • Click it: get on", "Sneak: get off • Sneak + click: put away"};
            }) {
                out.accept(T.of(t).withStyle(net.minecraft.ChatFormatting.GRAY));
            }
            if (Plank.ALL.containsKey(name)) {
                for (Component c : Plank.of(name).sheet()) {
                    out.accept(c.copy().withStyle(net.minecraft.ChatFormatting.DARK_AQUA));
                }
            }
            if (name.equals("lift_pass")) {
                SkiPass.read(s, SkiPass.today, false).forEach(out);
            }
            Machine m = Machine.of(name);
            if (m != null) {
                out.accept(T.of("%s seats • %s km/h", m.seats(), Math.round(Units.kmh(m.top()))).withStyle(net.minecraft.ChatFormatting.DARK_AQUA));
                if (m.grooms()) {
                    out.accept(T.of("Jump: tiller • Sprint: blade").withStyle(net.minecraft.ChatFormatting.GRAY));
                }
                if (name.equals("snowplough")) {
                    out.accept(T.of("Jump: plough").withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            }
        }

        public InteractionResult useOn(UseOnContext ctx) {
            if (name.equals("probe")) {
                if (ctx.getPlayer() instanceof ServerPlayer p) {
                    Avalanche.probe(p, ctx.getClickedPos());
                }
                return InteractionResult.SUCCESS;
            }
            if (name.equals("toolbox")) {
                Ropeway w = ControlDesk.lift(ctx.getLevel(), ctx.getClickedPos());
                if (ctx.getPlayer() instanceof ServerPlayer p) {
                    if (w == null) {
                        Mountain.info(p, "No lift station around here");
                    } else {
                        LiftFaults.work(p, w);
                    }
                }
                return InteractionResult.SUCCESS;
            }
            if (!name.equals("wand")) {
                return InteractionResult.PASS;
            }
            if (ctx.getPlayer() instanceof ServerPlayer p) {
                Race.select(p, ctx.getClickedPos());
            }
            return InteractionResult.SUCCESS;
        }

        public InteractionResult use(Level l, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (ridden()) {
                return deploy(l, player, stack);
            }
            if (name.equals("phone") && l.isClientSide()) {
                Phone.open.run();
            }
            if (name.equals("lift_pass") && l.isClientSide()) {
                for (Component c : SkiPass.read(stack, SkiPass.today(l), true)) {
                    player.sendSystemMessage(c);
                }
            }
            if (player instanceof ServerPlayer p && hand == InteractionHand.MAIN_HAND) {
                switch (name) {
                    case "pass" -> Travel.pass(p, stack);
                    case "altimeter" -> {
                        Tags.edit(stack, tag -> tag.putInt("Waypoint",
                            Math.floorMod(tag.getIntOr("Waypoint", 0) + (p.isShiftKeyDown() ? -1 : 1), Race.STOPS.length)));
                        Race.navigate(p);
                    }
                    case "wand" -> Race.select(p, null);
                    default -> {
                        return InteractionResult.PASS;
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }

        private static boolean cramped(Level l, Ride r) {
            return !l.noCollision(r, r.getBoundingBox().deflate(.05).move(0, .12, 0));
        }

        /** On the ground the gear is laid down to be mounted; in the air a canopy or a suit opens at once. */
        private InteractionResult deploy(Level l, Player p, ItemStack stack) {
            if (p.isPassenger()) {
                return InteractionResult.PASS;
            }
            boolean falling = Ride.flies(name) && !p.onGround() && !p.isInWater() && l.noCollision(p, p.getBoundingBox().move(0, -1.6, 0));
            if (falling) {
                if (!l.isClientSide()) {
                    Ride r = Ride.create(l, stack, p.getX(), p.getY(), p.getZ(), p.getYRot());
                    r.setDeltaMovement(p.getDeltaMovement());
                    l.addFreshEntity(r);
                    if (!p.isCreative()) {
                        stack.shrink(1);
                    }
                    p.startRiding(r, true, true);
                    p.fallDistance = 0;
                }
                return InteractionResult.SUCCESS;
            }
            var hit = getPlayerPOVHitResult(l, p, ClipContext.Fluid.ANY);
            boolean aimed = hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK;
            boolean water = aimed && !l.getFluidState(hit.getBlockPos()).isEmpty();
            if (water && !name.equals("raft")) {
                return InteractionResult.PASS;
            }
            Ride r = aimed
                ? Ride.create(l, stack, hit.getLocation().x, hit.getLocation().y + (water ? .05 : .02), hit.getLocation().z, p.getYRot())
                : null;
            if (r == null || cramped(l, r)) {
                // Nothing in reach, a fence or a wall in the way: lay it at the player's toes instead.
                double a = Math.toRadians(p.getYRot());
                r = null;
                for (double d : new double[] {1.6, 1, 0}) {
                    for (double up : new double[] {.02, .52, 1.02}) {
                        if (r != null || !p.onGround()) {
                            continue;
                        }
                        Ride t = Ride.create(l, stack, p.getX() - Math.sin(a) * d, p.getY() + up, p.getZ() + Math.cos(a) * d, p.getYRot());
                        if (!cramped(l, t)) {
                            r = t;
                        }
                    }
                }
            }
            if (r == null) {
                if (p instanceof ServerPlayer s) {
                    info(s, "Not enough room here");
                }
                return InteractionResult.FAIL;
            }
            if (!l.isClientSide()) {
                l.addFreshEntity(r);
                if (!p.isCreative()) {
                    stack.shrink(1);
                }
                l.playSound(null, r.blockPosition(), Noise.of("block.snow.place"), net.minecraft.sounds.SoundSource.PLAYERS,
                    .8f, 1);
                if (p instanceof ServerPlayer s) {
                    info(s, "Right-click it to get on • Sneak to get off");
                }
            }
            return InteractionResult.SUCCESS;
        }
    }
}
