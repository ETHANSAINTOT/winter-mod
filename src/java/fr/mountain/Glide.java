package fr.mountain;

import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.particle.ParticleResources;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.renderstate.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Client side: keys of the mounts, dashboard, slides, renderers. */
@Mod(value = "mountain", dist = Dist.CLIENT)
public final class Glide implements Ride.RideDisplay {
    private String info = "", trick = "";
    private long infoAt = -999, trickAt = -999, mountAt = -999, ticks;
    private float shown;
    private Ride riding;
    private CameraType before;
    private boolean watched;
    private int combo;
    private long comboAt;

    /** Client data the game carries from the player to the model that draws them. */
    public static final ContextKey<Player> WHO = new ContextKey<>(Mountain.id("who"));
    public static final ContextKey<Float> PART = new ContextKey<>(Mountain.id("part"));

    public Glide(IEventBus bus) {
        Ride.display = this;
        Settings.loadClient();
        bus.addListener(RegisterEvent.class, e -> {
            e.register(ClientRegistries.ENTITY_RENDERER, r -> {
                r.register(Mountain.id("mount"), (EntityRendererProvider<Ride>) Drawing.RideRenderer::new);
                r.register(Mountain.id("rope_party"), (EntityRendererProvider<RopeParty>) Drawing.RopePartyRenderer::new);
                r.register(Mountain.id("lift_vehicle"), (EntityRendererProvider<LiftVehicle>) LiftRenderer.LiftVehicleRenderer::new);
                r.register(Mountain.id("seat"), (EntityRendererProvider<Seat>) NoopRenderer::new);
                r.register(Mountain.id("patroller"), (EntityRendererProvider<Rescue.Patroller>) FittingRenderer.PatrollerRenderer::new);
            });
            e.register(ClientRegistries.BLOCK_ENTITY_RENDERER, r -> {
                r.register(Mountain.id("direction_board"), (BlockEntityRendererProvider<DirectionBoard.BoardText, Drawing.Kept<DirectionBoard.BoardText>>) Drawing.BoardRenderer::new);
                r.register(Mountain.id("fitting"), (BlockEntityRendererProvider<Fittings.FittingEntity, Drawing.Kept<Fittings.FittingEntity>>) FittingRenderer::new);
            });
            e.register(ClientRegistries.PARTICLE_PROVIDER,
                r -> r.register(Mountain.id("powder"), ParticleResources.instantiateSpriteParticleRegistration(Avalanche.POWDER, PowderPuff.Maker::new)));
        });
        bus.addListener(RegisterRenderStateModifiersEvent.class, e -> e.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            public <T extends Avatar & ClientAvatarEntity> void accept(T who, AvatarRenderState s) {
                if (who instanceof Player p) {
                    s.setRenderData(WHO, p);
                    s.setRenderData(PART, s.partialTick);
                }
            }
        }));
        bus.addListener(RegisterHudLayersEvent.class, e -> e.registerAboveAll(Mountain.id("dashboard"), this::hud));
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener(RegisterClientCommandsEvent.class, e -> ClientGuide.register(e.getDispatcher()));
        game.addListener(ClientTickEvent.Pre.class, e -> keys(Minecraft.getInstance()));
        game.addListener(ClientTickEvent.Post.class, e -> {
            if (Minecraft.getInstance().level != null) {
                SkiPass.today = SkiPass.today(Minecraft.getInstance().level);
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.player != null) {
                Weather.look(mc.level, mc.player.getX(), mc.player.getZ());
            }
            Atmosphere.tick(mc);
            GhostView.tick(mc);
            if (mc.player != null && !mc.isPaused()) {
                walk(mc.player);
            }
        });
        game.addListener(LevelTickEvent.Pre.class, e -> {
            if (e.getLevel().isClientSide()) {
                LiftRenderer.tick(e.getLevel());
            }
        });
        game.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            LiftNetwork.client = new LiftIndex();
            SnowCover.client = new SnowCover();
            Settings.rules = Settings.server;
            if (!Minecraft.getInstance().hasSingleplayerServer()) {
                Weather.forced = null;
                Weather.still = Long.MIN_VALUE;
                Weather.hide();
                Zones.client.orders.clear();
                Zones.version++;
            }
        });
        game.addListener(SubmitCustomGeometryEvent.class, e -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return;
            }
            Paint.frame();
            var camera = e.getLevelRenderState().cameraRenderState;
            View v = new View(e.getPoseStack(), new Paint(), camera.pos, camera.cullFrustum, e.getLevelRenderState().worldPartialTicks);
            long start = System.nanoTime();
            LiftRenderer.draw(v);
            Timings.Stage.LIFTS.since(start);
            start = System.nanoTime();
            CoasterRenderer.draw(v);
            ZipRenderer.draw(v);
            GhostView.draw(v, e.getSubmitNodeCollector(), camera);
            Atmosphere.clouds(v);
            v.buffers.flush(e.getSubmitNodeCollector());
            Timings.Stage.GEAR.since(start);
        });
        game.addListener(ViewportEvent.RenderFog.class, Atmosphere::fog);
        game.addListener(ViewportEvent.ComputeFogColor.class, Atmosphere::colour);
        game.addListener(CalculateDetachedCameraDistanceEvent.class, e -> {
            // From outside, the camera stands far enough back to see the whole vehicle.
            Entity who = e.getCamera().entity();
            if (who != null) {
                e.setDistance((float) Math.max(e.getDistance(), Mountain.distance(who.getVehicle())));
            }
        });
        Phone.open = () -> ResortScreen.open(null);
        ControlDesk.room = ResortScreen::open;
        EventBoard.open = ContestScreen::open;
        SkiPass.shop = p -> show(new TicketScreen(p));
        Plan.Leaflet.open = p -> Poster.open();
        GuideBook.screen = () -> show(new GuideScreen());
        Zones.screen = p -> show(new WeatherScreen());
        LiftKit.screen = p -> show(new KitScreen(p.getMainHandItem().getItem() instanceof LiftKit.Kit ? p.getMainHandItem() : p.getOffhandItem()));
        Support.panel = ControlDesk.open = w -> show(new Panel(w));
        hear();
    }

    static void show(Screen s) {
        Minecraft.getInstance().gui.setScreen(s);
    }

    /** One picture of the world being drawn. */
    record View(PoseStack pose, Paint buffers, Vec3 eye, Frustum frustum, float part) {
    }

    /** What the server says. */
    private static void hear() {
        Wire.onClient(Mountain.RULES, (mc, buf) -> {
            String s = buf.readUtf();
            int sky = buf.readByte();
            long still = buf.readLong();
            mc.execute(() -> {
                if (!mc.hasSingleplayerServer()) {
                    Settings.rules = Settings.decode(s);
                    Weather.forced = sky < 0 ? null : Weather.Sky.values()[sky];
                    Weather.still = still;
                    Zones.version++;
                }
            });
        });
        Wire.onClient(Zones.PACKET, (mc, buf) -> mc.execute(Zones.received(buf)));
        Wire.onClient(SnowCover.PACKET, (mc, buf) -> mc.execute(SnowCover.received(buf)));
        Wire.onClient(ControlRoom.TELL, (mc, buf) -> {
            var t = buf.readNbt();
            mc.execute(() -> {
                ResortScreen.resort = t == null ? new net.minecraft.nbt.CompoundTag() : t;
                if (mc.gui.screen() instanceof ResortScreen s) {
                    s.told();
                }
            });
        });
        Wire.onClient(Mountain.RELIEF, (mc, buf) -> {
            long seed = buf.readLong();
            mc.execute(() -> {
                if (Terrain.seed != seed) {
                    Terrain.seed = seed;
                }
                LiftRenderer.forget();
            });
        });
        Wire.onClient(LiftNetwork.LIST, (mc, buf) -> {
            var t = buf.readNbt();
            mc.execute(() -> LiftNetwork.client = t == null ? new LiftIndex() : LiftNetwork.read(t).lifts);
        });
        Wire.onClient(LiftNetwork.ONE, (mc, buf) -> {
            var t = buf.readNbt();
            if (t != null) {
                mc.execute(() -> LiftNetwork.receive(t));
            }
        });
        Wire.onClient(LiftNetwork.GONE, (mc, buf) -> {
            var id = buf.readBlockPos();
            mc.execute(() -> LiftNetwork.client.remove(id));
        });
        Wire.onClient(Contest.TELL, (mc, buf) -> {
            var t = buf.readNbt();
            mc.execute(() -> {
                ContestScreen.news = t == null ? new net.minecraft.nbt.CompoundTag() : t;
                if (mc.gui.screen() instanceof ContestScreen s) {
                    s.told();
                }
            });
        });
        Wire.onClient(Contest.GHOST, (mc, buf) -> {
            var t = buf.readNbt();
            mc.execute(() -> GhostView.show(t));
        });
    }

    private void keys(Minecraft mc) {
        ticks++;
        LocalPlayer p = mc.player;
        Ride r = p != null && p.getVehicle() instanceof Ride v ? v : null;
        // Look at the ride or the climber from behind, as in any board sport game; give the view back afterwards.
        boolean outside = r != null || p != null && p.getVehicle() instanceof RopeParty;
        if (outside != watched) {
            watched = outside;
            if (outside && mc.options.getCameraType() == CameraType.FIRST_PERSON) {
                before = CameraType.FIRST_PERSON;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            } else if (!outside && before != null) {
                mc.options.setCameraType(before);
                before = null;
            }
        }
        if (r != riding) {
            riding = r;
            info = trick = "";
            combo = 0;
            mountAt = ticks;
        }
        if (r == null || r.motion.legs() < 0) {
            SkiMotion.rest();
        }
        if (r == null) {
            return;
        }
        boolean free = mc.gui.screen() == null;
        var o = mc.options;
        r.left = free && o.keyLeft.isDown();
        r.right = free && o.keyRight.isDown();
        r.forward = free && o.keyUp.isDown();
        r.back = free && o.keyDown.isDown();
        r.jump = free && o.keyJump.isDown();
        r.sprint = free && o.keySprint.isDown();
    }

    public void info(String t) {
        info = t;
        infoAt = ticks;
    }

    public void trick(String t) {
        trick = t;
        trickAt = ticks;
    }

    public void turn(float yaw) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) {
            p.setYRot(p.getYRot() + yaw);
        }
    }

    public void state(Ride r, byte event, int points, String text) {
        if (event == Ride.TRICK) {
            combo = ticks - comboAt < 140 ? combo + points : points;
            comboAt = ticks;
        }
        if (event == Ride.CRASH || event == Ride.CAPSIZE || event == Ride.RELEASE) {
            combo = 0;
        }
        var b = Wire.sheet();
        b.writeVarInt(r.getId());
        b.writeFloat(r.spin);
        b.writeFloat(r.flip);
        b.writeFloat(r.lean);
        b.writeByte(r.visible());
        b.writeByte(event);
        b.writeVarInt(points);
        b.writeUtf(text, 120);
        Wire.ask(Mountain.STATE, b);
    }

    // ---- Dashboard -----------------------------------------------------------------
    private void hud(GuiGraphicsExtractor g) {
        var mc = Minecraft.getInstance();
        if (mc.gui.hud.isHidden() || mc.player == null || riding == null || mc.player.getVehicle() != riding) {
            return;
        }
        int w = g.guiWidth(), h = g.guiHeight();
        Vec3 v = new Vec3(riding.getX() - riding.xo, 0, riding.getZ() - riding.zo);
        shown += (float) ((Units.kmh(v.length()) - shown) * .12);
        int kmh = Math.round(shown), x = w - 104, y = h - 64;
        g.fill(x, y, w - 8, h - 10, 0x90101820);
        g.fill(x, y, x + 2, h - 10, 0xffff6a2a);
        g.pose().pushMatrix();
        g.pose().translate((float) (x + 10), (float) (y + 7));
        g.pose().scale(2.4f, 2.4f);
        Ink.text(g, mc.font, "" + kmh, 0, 0, 0xffffff, true);
        g.pose().popMatrix();
        Ink.text(g, mc.font, "km/h", x + 66, y + 17, 0xa8c4d8, false);
        double top = riding.motion.scale();
        int bar = (int) (82 * Math.clamp(shown / top, 0, 1));
        g.fill(x + 8, y + 31, x + 90, y + 34, 0x60ffffff);
        g.fill(x + 8, y + 31, x + 8 + bar, y + 34, shown / top > .8 ? 0xffff4a3a : shown / top > .5 ? 0xffffb42a : 0xff4ad07a);
        Ink.text(g, mc.font, "▲ " + Mountain.altitude(riding.getBlockY()), x + 8, y + 38, 0xd8e8f4, false);
        if (ticks - infoAt < 50 && !info.isEmpty() && ticks - mountAt > 60) { // the vanilla dismount hint sits there first
            var line = T.of(info);
            int tw = mc.font.width(line);
            g.fill((w - tw) / 2 - 6, h - 76, (w + tw) / 2 + 6, h - 62, 0x80101820);
            Ink.centred(g, mc.font, line, w / 2, h - 73, 0xffffff);
        }
        String under = riding.motion.note();
        double legs = riding.motion.legs(), poise = riding.motion.balance();
        int fuel = riding.fuel();
        if (under != null) {
            g.fill(x, y - 14, w - 8, y - 1, 0x90101820);
            Ink.text(g, mc.font, T.of(under), x + 8, y - 11, 0xffe9a8, false);
        }
        if (legs >= 0) {
            gauge(g, x + 8, h - 15, (float) poise, poise < .35 ? 0xffff4a3a : 0xff9ae0ff);
            gauge(g, x + 51, h - 15, (float) legs, legs < .3 ? 0xffff8a3a : 0xff7ad08a);
        } else if (riding.engine()) {
            gauge(g, x + 8, h - 15, fuel / (float) Machine.of(riding.gear()).fuel(), fuel < 120 ? 0xffff4a3a : 0xffffb42a);
        }
        long age = ticks - trickAt;
        if (age < 56 && !trick.isEmpty()) {
            float k = age < 5 ? 1.9f - .08f * age : 1.5f;
            int alpha = (int) (255 * Math.clamp((56 - age) / 14f, .05f, 1));
            boolean bad = trick.startsWith("Fall") || trick.startsWith("Capsized") || trick.startsWith("Impact");
            var line = T.of(trick);
            k = Math.min(k, (w - 20f) / mc.font.width(line));
            g.pose().pushMatrix();
            g.pose().translate((float) (w / 2f), (float) (h * .26f));
            g.pose().scale(k, k);
            Ink.centred(g, mc.font, line, 0, 0, (alpha << 24) | (bad ? 0xff5a4a : 0xffd24a));
            g.pose().popMatrix();
        }
        if (combo > 0 && ticks - comboAt < 140) {
            var s = T.of("Combo %s", combo);
            Ink.centred(g, mc.font, s, w / 2, (int) (h * .26f) + 20, 0x9ae0ff);
        }
    }

    private static void gauge(GuiGraphicsExtractor g, int x, int y, float v, int colour) {
        g.fill(x, y, x + 39, y + 2, 0x60ffffff);
        g.fill(x, y, x + (int) (39 * Math.clamp(v, 0, 1)), y + 2, colour);
    }

    // ---- On foot -------------------------------------------------------------------------
    private void walk(LocalPlayer p) {
        if (p.isPassenger() || p.getAbilities().flying) {
            return;
        }
        if (p.level().getBlockState(p.blockPosition().below()).is(Mountain.slide) || p.getBlockStateOn().is(Mountain.slide)
            || p.level().getBlockState(p.blockPosition()).is(Mountain.slide)) {
            slide(p);
        }
        if (p.getMainHandItem().is(Mountain.items.get("axes")) && p.horizontalCollision) {
            // Front points and axes: up any wall, sneak to hang.
            Vec3 v = p.getDeltaMovement();
            if (p.input.keyPresses.shift()) {
                p.setDeltaMovement(v.x * .4, Math.max(0, v.y), v.z * .4);
            } else if (p.input.keyPresses.forward()) {
                p.setDeltaMovement(v.x * .4, .14, v.z * .4);
                if (p.tickCount % 9 == 0) {
                    p.playSound(Noise.of("block.glass.hit"), .6f, 1.3f);
                }
            }
            p.fallDistance = 0;
        }
    }

    /** Down the polished chutes of a canyon, following its bed. */
    private void slide(LocalPlayer p) {
        Vec3 v = p.getDeltaMovement(), dir = null;
        if (Terrain.seed != 0 && p.level().dimension() == Mountain.WORLD) {
            Resort d = Lattice.at(Terrain.seed, p.getBlockX(), p.getBlockZ());
            if (d != null) {
                for (var n : d.near(p.getX(), p.getZ())) {
                    if (n.path.type == Resort.Type.CANYON && n.d < 5) {
                        double[] q = n.path.point(n.s + 1);
                        dir = new Vec3(q[3] + q[4] * n.lat * .12, 0, q[4] - q[3] * n.lat * .12);
                    }
                }
            }
        }
        if (dir == null) {
            dir = v.horizontalDistance() > .05 ? new Vec3(v.x, 0, v.z).normalize() : p.getLookAngle().multiply(1, 0, 1);
        }
        double s = Math.min(.82, v.horizontalDistance() + .05);
        p.setDeltaMovement(v.x * .5 + dir.x * s * .5, p.onGround() ? -.45 : v.y, v.z * .5 + dir.z * s * .5);
        for (int k = 0; k < 3; k++) {
            p.level().addParticle(ParticleTypes.SPLASH, p.getX(), p.getY() + .2, p.getZ(), -dir.x * .2, .2, -dir.z * .2);
        }
        if (p.tickCount % 8 == 0) {
            p.playSound(net.minecraft.sounds.SoundEvents.PLAYER_SWIM, .5f, 1.2f);
        }
    }
}
