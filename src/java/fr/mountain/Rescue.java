package fr.mountain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Ski patrol: the patrollers at their posts, the calls they answer, and the slopes they bring down on purpose. */
final class Rescue {
    /** Ticks between two calls of the same player, and how long the patrol stays once it is there. */
    private static final int AGAIN = 1200, STAY = 2400;
    /** Blocks a tick of a snowmobile hurrying up. */
    private static final double HURRY = .8;
    static EntityType<Patroller> PATROLLER;

    /** Somebody waits for help. */
    private record Call(UUID who, ServerLevel level, long arrival) {
    }

    /** A charge lies on the snow with its fuse burning. */
    private record Fuse(ServerLevel level, Vec3 at, long end, UUID who) {
    }

    private static final List<Call> CALLS = new ArrayList<>();
    private static final List<Fuse> FUSES = new ArrayList<>();
    private static final Map<UUID, Long> LAST = new HashMap<>();

    private Rescue() {
    }

    static void register() {
        PATROLLER = Mountain.entity("patroller", EntityType.Builder.<Patroller>of(Patroller::new, MobCategory.MISC).sized(.6f, 1.95f).clientTrackingRange(8));
    }

    static void clear() {
        CALLS.clear();
        FUSES.clear();
        LAST.clear();
    }

    // ---- Calls ---------------------------------------------------------------------------
    static void call(ServerPlayer p) {
        ServerLevel l = p.level();
        long now = l.getGameTime();
        Resort d = l.dimension() == Mountain.WORLD ? Lattice.at(Terrain.seed, p.getBlockX(), p.getBlockZ()) : null;
        if (d == null) {
            Mountain.info(p, "No ski patrol around here");
            return;
        }
        if (LAST.containsKey(p.getUUID()) && now - LAST.get(p.getUUID()) < AGAIN) {
            Mountain.info(p, "The patrol already knows");
            return;
        }
        LAST.put(p.getUUID(), now);
        double away = 1e9;
        for (int[] v : d.villages) {
            away = Math.min(away, Math.hypot(v[0] - p.getX(), v[1] - p.getZ()));
        }
        int ticks = (int) Math.max(80, Math.min(700, away / HURRY));
        CALLS.add(new Call(p.getUUID(), l, now + ticks));
        p.sendSystemMessage(T.of("Ski patrol: we are on our way, %s s. Stay where you are", ticks / 20).withStyle(net.minecraft.ChatFormatting.RED));
        for (ServerPlayer o : l.players()) {
            if (o != p && o.distanceTo(p) < 400) {
                o.sendSystemMessage(T.of("%s needs help at %s", p.getScoreboardName(), p.blockPosition().toShortString()).withStyle(net.minecraft.ChatFormatting.RED));
            }
        }
    }

    static void tick(ServerLevel l) {
        long now = l.getGameTime();
        for (Iterator<Call> i = CALLS.iterator(); i.hasNext(); ) {
            Call c = i.next();
            if (c.level == l && now >= c.arrival) {
                i.remove();
                if (l.getPlayerByUUID(c.who) instanceof ServerPlayer p && p.isAlive()) {
                    arrive(l, p);
                }
            }
        }
        for (Iterator<Fuse> i = FUSES.iterator(); i.hasNext(); ) {
            Fuse f = i.next();
            if (f.level != l) {
                continue;
            }
            Avalanche.puff(l, ParticleTypes.SMOKE, f.at.add(0, .2, 0), 1, new Vec3(.05, .1, .05), .01);
            if (now >= f.end) {
                i.remove();
                Avalanche.puff(l, ParticleTypes.EXPLOSION, f.at.add(0, .5, 0), 3, new Vec3(.6, .3, .6), 0);
                l.playSound(null, BlockPos.containing(f.at), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 4, .9f);
                boolean gone = Avalanche.start(l, f.at.x, f.at.y, f.at.z);
                if (l.getPlayerByUUID(f.who) instanceof ServerPlayer p) {
                    Mountain.info(p, gone ? "The slope lets go!" : "The slope holds: not steep enough, or too little loose snow");
                }
            }
        }
    }

    /** A patroller and a rescue snowmobile, a few steps from who called. */
    private static void arrive(ServerLevel l, ServerPlayer p) {
        BlockPos at = place(l, p.blockPosition(), 5), park = place(l, p.blockPosition(), 9);
        Patroller m = PATROLLER.create(l, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        if (m == null) {
            return;
        }
        m.snapTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
        m.leave = l.getGameTime() + STAY;
        m.patient = p.getUUID();
        l.addFreshEntity(m);
        Ride r = Ride.create(l, new ItemStack(Mountain.items.get("rescue_snowmobile")), park.getX() + .5, park.getY() + .1, park.getZ() + .5, p.getYRot());
        l.addFreshEntity(r);
        m.mount = r.getUUID();
        l.playSound(null, at, SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 1.5f, 1.2f);
        p.sendSystemMessage(T.of("Ski patrol: here we are. The snowmobile will take you down").withStyle(net.minecraft.ChatFormatting.RED));
    }

    /** Free ground around a point, as close to its level as can be. */
    private static BlockPos place(ServerLevel l, BlockPos p, int away) {
        BlockPos best = p.above();
        int least = 999;
        for (int k = 0; k < 16; k++) {
            int x = p.getX() + (int) Math.round(Math.cos(k * Math.PI / 8) * away), z = p.getZ() + (int) Math.round(Math.sin(k * Math.PI / 8) * away);
            int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos q = new BlockPos(x, y, z);
            if (Math.abs(y - p.getY()) < least && l.getFluidState(q.below()).isEmpty()) {
                least = Math.abs(y - p.getY());
                best = q;
            }
        }
        return best;
    }

    // ---- Patrollers ----------------------------------------------------------------------
    /** Red jacket, white cross: treats whoever is hurt or cold, and digs out whoever is buried. */
    static final class Patroller extends PathfinderMob {
        /** Game time at which a patroller who was called goes home, 0 for those who live at a post. */
        private long leave;
        private UUID patient, mount;

        Patroller(EntityType<? extends Patroller> t, Level l) {
            super(t, l);
            setPersistenceRequired();
        }

        static AttributeSupplier.Builder attributes() {
            return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, .34).add(Attributes.FOLLOW_RANGE, 40);
        }

        protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, .8));
            goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8));
            goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, .6));
        }

        public boolean hurtServer(ServerLevel l, DamageSource s, float amount) {
            return !(s.getEntity() instanceof Player) && super.hurtServer(l, s, amount);
        }

        public boolean canFreeze() {
            return false;
        }

        private static boolean needs(Player p) {
            return p.isAlive() && !p.isSpectator() && (Avalanche.BURIED.containsKey(p.getUUID()) || p.getHealth() < p.getMaxHealth() * .7 || p.getTicksFrozen() > 60);
        }

        protected void customServerAiStep(ServerLevel l) {
            super.customServerAiStep(l);
            if (!hasHome() && leave == 0) {
                setHomeTo(blockPosition(), 14);
            }
            if (tickCount % 10 != 0) {
                return;
            }
            if (leave > 0 && l.getGameTime() > leave && l.getNearestPlayer(this, 40) == null || leave > 0 && l.getGameTime() > leave + STAY * 2L) {
                if (mount != null && l.getEntity(mount) instanceof Ride r && !r.isVehicle()) {
                    r.discard();
                }
                discard();
                return;
            }
            Player best = null;
            double near = 32;
            for (ServerPlayer p : l.players()) {
                double d = p.distanceTo(this);
                if (d < near && (needs(p) || p.getUUID().equals(patient) && d > 6)) {
                    best = p;
                    near = d;
                }
            }
            if (best == null) {
                return;
            }
            getNavigation().moveTo(best, 1.15);
            getLookControl().setLookAt(best);
            if (near < 3.5) {
                treat(l, best);
            } else if (near < 6 && getNavigation().isDone()) {
                // Deep snow between the two: a way is dug.
                dig(l, best.blockPosition());
            }
        }

        private void treat(ServerLevel l, Player p) {
            swingForAttack(InteractionHand.MAIN_HAND);
            if (Avalanche.BURIED.containsKey(p.getUUID())) {
                dig(l, p.blockPosition());
            }
            if (needs(p)) {
                p.heal(1.5f);
                p.setTicksFrozen(Math.max(0, p.getTicksFrozen() - 60));
                l.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 2, p.getZ(), 1, .2, .1, .2, 0);
            }
        }

        private void dig(ServerLevel l, BlockPos at) {
            int done = 0;
            for (int h = 4; h >= 0 && done < 4; h--) {
                for (BlockPos q : BlockPos.betweenClosed(at.offset(-1, h, -1), at.offset(1, h, 1))) {
                    if (done < 4 && (l.getBlockState(q).is(Blocks.POWDER_SNOW) || l.getBlockState(q).is(Blocks.SNOW_BLOCK) || l.getBlockState(q).is(Blocks.SNOW))) {
                        l.destroyBlock(q, false);
                        done++;
                    }
                }
            }
        }

        protected InteractionResult mobInteract(Player p, InteractionHand hand) {
            if (hand != InteractionHand.MAIN_HAND) {
                return InteractionResult.PASS;
            }
            if (p instanceof ServerPlayer s && level() instanceof ServerLevel l) {
                if (needs(p)) {
                    treat(l, p);
                    Mountain.info(s, "Let me have a look at that");
                } else {
                    int risk = Weather.avalanche(l, blockPosition());
                    Mountain.info(s, T.pack("Avalanche danger today: %s", Weather.DANGER[Math.max(0, Math.min(4, risk - 1))]) + (risk >= 3 ? " • Stay on the open runs" : ""));
                }
            }
            return InteractionResult.SUCCESS;
        }

        public void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput t) {
            super.addAdditionalSaveData(t);
            t.putLong("Leave", leave);
            if (hasHome()) {
                t.putLong("Post", getHomePosition().asLong());
                t.putInt("PostY", getHomePosition().getY());
            }
            if (mount != null) {
                t.store("Snowmobile", net.minecraft.core.UUIDUtil.CODEC, mount);
            }
        }

        public void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput t) {
            super.readAdditionalSaveData(t);
            leave = t.getLongOr("Leave", 0);
            if (t.getLongOr("Post", Long.MIN_VALUE) != Long.MIN_VALUE) {
                // Packed positions lose the heights above 2047: the height is kept beside it.
                setHomeTo(BlockPos.of(t.getLongOr("Post", 0)).atY(t.getIntOr("PostY", 0)), 14);
            }
            mount = t.read("Snowmobile", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        }
    }

    // ---- Preventive triggering -----------------------------------------------------------
    /** Thrown on a slope from a safe place, it lets the snow go before the skiers do. */
    static final class Charge extends Item {
        Charge() {
            super(Mountain.goods().stacksTo(16));
        }

        public InteractionResult use(Level l, Player p, InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            Vec3 eye = p.getEyePosition(), to = eye.add(p.getLookAngle().scale(70));
            HitResult hit = l.clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
            if (hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceTo(eye) < 12) {
                if (p instanceof ServerPlayer sp) {
                    Mountain.info(sp, hit.getType() == HitResult.Type.MISS ? "Too far: aim at the slope" : "Too close: at least twelve metres");
                }
                return InteractionResult.FAIL;
            }
            if (l instanceof ServerLevel sl) {
                FUSES.add(new Fuse(sl, hit.getLocation(), sl.getGameTime() + 70, p.getUUID()));
                sl.playSound(null, p.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 1, .6f);
                if (!p.isCreative()) {
                    s.shrink(1);
                }
                p.getCooldowns().addCooldown(s, 60);
            }
            return InteractionResult.SUCCESS;
        }

        public void appendHoverText(ItemStack s, net.minecraft.world.item.Item.TooltipContext ctx, net.minecraft.world.item.component.TooltipDisplay shown, java.util.function.Consumer<net.minecraft.network.chat.Component> out, net.minecraft.world.item.TooltipFlag f) {
            out.accept(T.of("Click: throw it on a slope, away from everybody").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }
}
