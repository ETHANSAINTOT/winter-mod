package fr.mountain;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

/**
 * The climber on a rope. One entity covers both ways of using it: up, from hold to hold on auto-belay,
 * and down, abseiling from an anchor. Driven by the server from the ordinary movement keys.
 */
public final class RopeParty extends Entity {
    private static final EntityDataAccessor<BlockPos> ANCHOR = SynchedEntityData.defineId(RopeParty.class, EntityDataSerializers.BLOCK_POS);
    /** 0 climbing, 1 abseiling, 2 lowered by the belay, 3 leaping. */
    private static final EntityDataAccessor<Byte> MODE = SynchedEntityData.defineId(RopeParty.class, EntityDataSerializers.BYTE);
    static final double REACH = 2.75, LEAP = 4.7;
    private final List<BlockPos> holds = new ArrayList<>();
    private Direction face = Direction.SOUTH;
    private int color, hold = -1, target = -1, move, moveTime, charge, falls, start, leaps;
    private double stamina = 100, baseY, out, outSpeed, length, wall;
    private Vec3 from = Vec3.ZERO, edge = Vec3.ZERO;
    private boolean charging, miss;

    public RopeParty(EntityType<? extends RopeParty> t, Level l) {
        super(t, l);
        noPhysics = true;
    }

    public boolean hurtServer(ServerLevel l, net.minecraft.world.damagesource.DamageSource s, float amount) {
        return false;
    }

    protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(ANCHOR, BlockPos.ZERO);
        data.define(MODE, (byte) 0);
    }

    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput t) {
    }

    protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput t) {
    }

    public boolean shouldBeSaved() {
        return false;
    }

    public BlockPos anchor() {
        return entityData.get(ANCHOR);
    }

    public int mode() {
        return entityData.get(MODE);
    }

    void mode(int m) {
        entityData.set(MODE, (byte) m);
    }

    public boolean isNoGravity() {
        return true;
    }

    public LivingEntity getControllingPassenger() {
        return null;
    }

    protected void positionRider(Entity e, MoveFunction m) {
        m.accept(e, getX(), getY(), getZ());
        e.setYBodyRot(getYRot());
    }

    public Vec3 getDismountLocationForPassenger(LivingEntity p) {
        return position();
    }

    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 160 * 160;
    }

    static boolean equipped(ServerPlayer p) {
        if (p.isCreative() || p.getInventory().hasAnyMatching(s -> s.is(Mountain.items.get("harness")))) {
            return true;
        }
        Mountain.info(p, "You need a harness in your bag (village shop)");
        return false;
    }

    private static RopeParty rig(ServerPlayer p) {
        if (p.getVehicle() instanceof Ride r) {
            p.stopRiding();
            r.pickup(p);
        }
        if (p.isPassenger()) {
            return null;
        }
        return new RopeParty(Mountain.ROPE_PARTY, p.level());
    }

    // ---- Climbing ------------------------------------------------------------
    static void climb(ServerPlayer p, BlockPos belay, BlockState s) {
        if (!equipped(p)) {
            return;
        }
        RopeParty c = rig(p);
        if (c == null) {
            return;
        }
        c.face = s.getValue(AutoBelay.FACE);
        c.color = s.getValue(AutoBelay.COLOR);
        Level l = p.level();
        Direction side = c.face.getClockWise();
        var pos = new BlockPos.MutableBlockPos();
        for (int y = 0; y < 72 && !l.isOutsideBuildHeight(belay.getY() + y); y++) {
            for (int u = -9; u <= 9; u++) {
                for (int d = -5; d <= 5; d++) {
                    pos.setWithOffset(belay, side.getStepX() * u + c.face.getStepX() * d, y, side.getStepZ() * u + c.face.getStepZ() * d);
                    BlockState h = l.getBlockState(pos);
                    if (h.getBlock() instanceof ClimbingHold && h.getValue(ClimbingHold.COLOR) == c.color
                        && h.getValue(ClimbingHold.FACE) == c.face) {
                        c.holds.add(pos.immutable());
                    }
                }
            }
        }
        if (c.holds.size() < 3) {
            Mountain.info(p, ClimbingHold.ROUTE_COLOURS[c.color] + "  •  Not enough holds above: place some of this colour");
            return;
        }
        c.holds.sort(Comparator.comparingInt(BlockPos::getY));
        double best = 1e9;
        for (int i = 0; i < c.holds.size(); i++) {
            BlockPos h = c.holds.get(i);
            double q = Math.abs(h.getY() - belay.getY() - 1.4) * 1.3 + Math.sqrt(h.distSqr(belay));
            if (q < best) {
                best = q;
                c.hold = i;
            }
        }
        BlockPos top = c.holds.get(c.holds.size() - 1);
        c.entityData.set(ANCHOR, top.above(1));
        c.baseY = p.getY();
        c.start = p.tickCount;
        c.snapTo(c.grip(c.hold));
        c.setYRot(c.face.getOpposite().toYRot());
        l.addFreshEntity(c);
        p.setYRot(c.face.getOpposite().toYRot());
        p.startRiding(c, true, true);
        Mountain.info(p, ClimbingHold.ROUTE_COLOURS[c.color] + " • " + ClimbingHold.GRADES[c.color] + " • " + (top.getY() - belay.getY())
            + " m  •  Movement keys: next hold • Hold jump: leap");
    }

    /** Where the climber hangs when both hands are on a hold. */
    private Vec3 grip(int i) {
        BlockPos h = holds.get(i);
        return new Vec3(h.getX() + .5 + face.getStepX() * .12, h.getY() - 1.45, h.getZ() + .5 + face.getStepZ() * .12);
    }

    private int pick(double u, double v, double reach) {
        Direction right = face.getCounterClockWise();
        BlockPos a = holds.get(hold);
        int best = -1;
        double score = .3;
        for (int i = 0; i < holds.size(); i++) {
            if (i == hold) {
                continue;
            }
            BlockPos b = holds.get(i);
            double du = (b.getX() - a.getX()) * right.getStepX() + (b.getZ() - a.getZ()) * right.getStepZ(), dv = b.getY() - a.getY(),
                dd = (b.getX() - a.getX()) * face.getStepX() + (b.getZ() - a.getZ()) * face.getStepZ();
            double r = Math.sqrt(du * du + dv * dv + dd * dd);
            if (r > reach || r < .1) {
                continue;
            }
            double q = (du * u + dv * v) / r / Math.hypot(u, v) - r * .09;
            if (q > score) {
                score = q;
                best = i;
            }
        }
        return best;
    }

    private void climbing(ServerPlayer p) {
        boolean soft = p.getItemBySlot(EquipmentSlot.FEET).is(Mountain.items.get("climbing_shoes"));
        int size = level().getBlockState(holds.get(hold)).getBlock() instanceof ClimbingHold
            ? level().getBlockState(holds.get(hold)).getValue(ClimbingHold.SIZE)
            : 0;
        double grade = color / 5.0, ease = soft ? .68 : 1;
        if (move > 0) {
            move--;
            double t = 1 - move / (double) moveTime, k = t * t * (3 - 2 * t);
            Vec3 to = grip(target), at = from.lerp(to, k);
            if (mode() == 3) {
                at = at.add(face.getStepX() * .35 * Math.sin(Math.PI * t), .25 * Math.sin(Math.PI * t),
                    face.getStepZ() * .35 * Math.sin(Math.PI * t));
            }
            setPos(at);
            if (miss && t > .7) {
                fall(p, "Leap missed");
                return;
            }
            if (move == 0) {
                hold = target;
                mode(0);
                level().playSound(null, blockPosition(), Noise.of("block.stone.hit"), SoundSource.PLAYERS, .5f, 1.4f);
                if (hold == holds.size() - 1) {
                    top(p);
                }
            }
            return;
        }
        double drain = size == 2 ? -.55 : size == 1 ? .09 + .09 * grade : .2 + .2 * grade;
        stamina = Math.min(100, stamina - drain * (drain > 0 ? ease : 1));
        if (stamina <= 0) {
            fall(p, "No strength left in your arms");
            return;
        }
        double u = -p.xxa, v = p.zza;
        boolean dir = Math.abs(u) > .1 || Math.abs(v) > .1;
        boolean leap = isJumping(p);
        if (leap) {
            charging = true;
            charge++;
        } else if (charging) {
            // Released: the needle swings back and forth, green is between 60 and 90.
            charging = false;
            int power = power();
            charge = 0;
            if (!dir) {
                v = 1;
            }
            int i = pick(dir ? u : 0, v, LEAP);
            if (i < 0) {
                Mountain.info(p, "No hold that way");
                return;
            }
            go(i, 9);
            mode(3);
            leaps++;
            stamina -= 9 * ease;
            miss = power < 58 || power > 92;
            level().playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, .4f, 1.5f);
            return;
        } else if (dir) {
            int i = pick(u, v, REACH);
            if (i >= 0) {
                double d = Math.sqrt(holds.get(i).distSqr(holds.get(hold)));
                int sz = level().getBlockState(holds.get(i)).getBlock() instanceof ClimbingHold
                    ? level().getBlockState(holds.get(i)).getValue(ClimbingHold.SIZE)
                    : 0;
                stamina -= d * (1.5 + 2.2 * grade) * (sz == 0 ? 1.4 : 1) * ease;
                go(i, (int) (4 + d * 3));
                miss = false;
            } else if (tickCount % 10 == 0) {
                hint(p, u, v);
            }
        }
        if (tickCount % 3 == 0) {
            String bar = charging ? gauge(power(), 58, 92) : gauge((int) stamina, 0, -1);
            String height = "  •  " + (int) (getY() - baseY) + "/" + (int) (holds.get(holds.size() - 1).getY() - baseY) + " m";
            Mountain.info(p,
                charging ? T.of("Leap %s let go in the green", bar).append(height)
                    : T.of(size == 2 ? "Strength %s  resting" : "Strength %s", bar).append("  •  " + ClimbingHold.GRADES[color] + "  •  ")
                        .append(way()).append(height));
        }
        if (tickCount % 12 == 0 && level() instanceof ServerLevel l) {
            for (int i = 0; i < holds.size(); i++) {
                double d = holds.get(i).distSqr(holds.get(hold));
                if (d > .1 && d < REACH * REACH && holds.get(i).getY() >= holds.get(hold).getY()) {
                    l.sendParticles(p, ParticleTypes.END_ROD, true, true, holds.get(i).getX() + .5 + face.getStepX() * -.2,
                        holds.get(i).getY() + .5, holds.get(i).getZ() + .5 + face.getStepZ() * -.2, 1, .02, .02, .02, 0);
                }
            }
        }
    }

    /** Arrow to the best hold above: within reach, or only by a leap. */
    private net.minecraft.network.chat.Component way() {
        Direction right = face.getCounterClockWise();
        BlockPos a = holds.get(hold);
        for (double reach : new double[] {REACH, LEAP}) {
            int best = -1;
            double q = 0;
            for (int i = 0; i < holds.size(); i++) {
                BlockPos b = holds.get(i);
                double r = Math.sqrt(b.distSqr(a));
                if (i == hold || r > reach || b.getY() <= a.getY() && i <= hold) {
                    continue;
                }
                double k = (b.getY() - a.getY() + .5) / r - (reach == LEAP ? r * .05 : 0);
                if (best < 0 || k > q) {
                    q = k;
                    best = i;
                }
            }
            if (best < 0) {
                continue;
            }
            BlockPos b = holds.get(best);
            double u = (b.getX() - a.getX()) * right.getStepX() + (b.getZ() - a.getZ()) * right.getStepZ(), v = b.getY() - a.getY();
            String s = Math.abs(u) < .45 * v ? "↑" : v < .35 * Math.abs(u) ? u > 0 ? "→" : "←" : u > 0 ? "↗" : "↖";
            return reach == LEAP ? T.of("§6leap %s (jump)§r", s) : net.minecraft.network.chat.Component.literal("§b" + s + "§r");
        }
        return net.minecraft.network.chat.Component.empty();
    }

    static boolean isJumping(ServerPlayer p) {
        return p.isJumping();
    }

    private int power() {
        int c = charge * 5 % 200;
        return c > 100 ? 200 - c : c;
    }

    static String gauge(int v, int lo, int hi) {
        StringBuilder b = new StringBuilder("§8[");
        for (int i = 0; i < 20; i++) {
            int q = i * 5;
            boolean on = q < v, green = q >= lo && q <= hi;
            b.append(hi < 0 ? on ? v < 25 ? "§c" : v < 55 ? "§e" : "§a" : "§8" : on ? green ? "§a" : "§6" : green ? "§2" : "§8")
                .append('|');
        }
        return b.append("§8]§r").toString();
    }

    private void hint(ServerPlayer p, double u, double v) {
        if (pick(u, v, LEAP) >= 0) {
            Mountain.info(p, "Too far: hold jump and let go in the green to leap");
        }
    }

    private void go(int i, int time) {
        target = i;
        from = position();
        move = moveTime = time;
    }

    private void fall(ServerPlayer p, String why) {
        falls++;
        move = 0;
        miss = false;
        charging = false;
        charge = 0;
        mode(2);
        level().playSound(null, blockPosition(), Noise.of("block.leash_knot.break"), SoundSource.PLAYERS, .8f, .7f);
        Mountain.info(p, why + " • Your belayer holds you");
    }

    private void top(ServerPlayer p) {
        int time = (p.tickCount - start) * 5, height = (int) (getY() - baseY);
        int pts = (int) ((height * 8 + color * 140) * (falls == 0 ? 1.5 : 1));
        Records data = Records.of(p.level());
        String key = p.getUUID() + "_voie_" + holds.get(0).asLong();
        int best = data.best.getOrDefault(key, Integer.MAX_VALUE);
        if (time < best) {
            data.best.put(key, time);
            data.setDirty();
        }
        String t = "★ " + T.pack(falls == 0 ? "Route %s climbed on sight" : "Route %s climbed", ClimbingHold.GRADES[color]) + "  •  "
            + height + " m  •  " + Race.seconds(time) + (time < best ? "  •  Personal best!" : "");
        p.sendSystemMessage(T.of(t + "  •  +" + pts + " pts"));
        Logbook.score(p, "climbing", pts);
        if (color >= 3) {
            Logbook.grant(p, "climber");
        }
        Race.signal(p, 1.9f);
        p.level().sendParticles(ParticleTypes.FIREWORK, getX(), getY() + 2, getZ(), 20, .6, .6, .6, .1);
        // Mantel onto the top when there is one, otherwise the belay lowers the climber.
        BlockPos h = holds.get(hold);
        for (int y = 0; y <= 4; y++) {
            for (int d = 1; d <= 3; d++) {
                BlockPos q = h.offset(-face.getStepX() * d, y, -face.getStepZ() * d);
                if (level().getBlockState(q.below()).isFaceSturdy(level(), q.below(), Direction.UP)
                    && level().getBlockState(q).getCollisionShape(level(), q).isEmpty()
                    && level().getBlockState(q.above()).getCollisionShape(level(), q.above()).isEmpty() && level().canSeeSky(q)) {
                    p.stopRiding();
                    p.teleportTo(q.getX() + .5, q.getY(), q.getZ() + .5);
                    p.fallDistance = 0;
                    discard();
                    return;
                }
            }
        }
        mode(2);
    }

    // ---- Abseiling -------------------------------------------------------------
    static void abseil(ServerPlayer p, BlockPos anchor, Direction dir) {
        if (!equipped(p)) {
            return;
        }
        // Walk out over the edge until the ground falls away.
        Level l = p.level();
        BlockPos e = null;
        for (int d = 1; d <= 7 && e == null; d++) {
            for (int side : new int[] {0, 1, -1}) {
                BlockPos q = anchor.relative(dir, d).relative(dir.getClockWise(), side);
                int free = 0;
                while (free < 4 && l.getBlockState(q.below(free)).getCollisionShape(l, q.below(free)).isEmpty()
                    && l.getFluidState(q.below(free)).isEmpty()) {
                    free++;
                }
                if (free >= 4 && l.getBlockState(q.above()).getCollisionShape(l, q.above()).isEmpty()) {
                    e = q;
                    break;
                }
            }
        }
        if (e == null) {
            Mountain.info(p, "No drop in front of this anchor");
            return;
        }
        RopeParty c = rig(p);
        if (c == null) {
            return;
        }
        c.face = dir;
        c.mode(1);
        c.entityData.set(ANCHOR, anchor);
        c.edge = Vec3.atBottomCenterOf(e);
        c.length = .6;
        c.start = p.tickCount;
        c.baseY = e.getY();
        c.snapTo(c.edge.add(0, -.6, 0));
        c.setYRot(dir.getOpposite().toYRot());
        l.addFreshEntity(c);
        p.setYRot(dir.getOpposite().toYRot());
        p.startRiding(c, true, true);
        l.playSound(null, anchor, Noise.of("block.chain.place"), SoundSource.PLAYERS, 1, 1.2f);
        Mountain.info(p, "Abseil • Back: go down • Forward: climb up • Jump: bounce off the wall • Sneak: unclip");
    }

    private boolean free(double x, double y, double z) {
        return level().noCollision(this, new AABB(x - .3, y + .02, z - .3, x + .3, y + 1.8, z + .3));
    }

    private void abseiling(ServerPlayer p) {
        boolean push = isJumping(p);
        double down = p.zza < -.1 ? .17 : p.zza > .1 ? -.08 : 0;
        if (push && out < .04) {
            outSpeed = .3;
            level().playSound(null, blockPosition(), Noise.of("block.stone.step"), SoundSource.PLAYERS, .8f, .8f);
        }
        out += outSpeed;
        outSpeed -= .024;
        if (out <= 0) {
            if (outSpeed < -.12) {
                level().playSound(null, blockPosition(), Noise.of("block.stone.step"), SoundSource.PLAYERS, .6f, 1);
            }
            out = 0;
            outSpeed = 0;
        } else if (down >= 0) {
            down = Math.max(down * 2.6, .12);
        }
        if (length + down > 64) {
            down = 0;
            if (tickCount % 20 == 0) {
                Mountain.info(p, "End of the rope! Climb up or unclip");
            }
        }
        double y = edge.y - length - down;
        wall = Math.max(0, wall - .05);
        double x = edge.x + face.getStepX() * (out + wall), z = edge.z + face.getStepZ() * (out + wall);
        for (int i = 0; i < 30 && !free(x, y, z); i++) {
            // Feet on the rock: slabs push the rope outwards.
            if (i >= 22) {
                if (length > 2 && down > 0) {
                    land(p);
                    return;
                }
                down = 0;
                y = getY();
                break;
            }
            wall += .1;
            x = edge.x + face.getStepX() * (out + wall);
            z = edge.z + face.getStepZ() * (out + wall);
        }
        length = Math.max(.3, length + down);
        setPos(x, edge.y - length, z);
        if (!level().getFluidState(blockPosition()).isEmpty()) {
            land(p);
            return;
        }
        if (down > 0 && !free(x, getY() - .3, z) && !free(x + face.getStepX() * .6, getY() - .3, z + face.getStepZ() * .6)) {
            land(p);
            return;
        }
        if (tickCount % 4 == 0) {
            Mountain.info(p, "Abseil  •  " + T.pack("%s m of rope", (int) length) + "  •  " + T.pack("%s m below you", depth()));
        }
    }

    private int depth() {
        int d = 0;
        while (d < 70 && level().getBlockState(blockPosition().below(d + 1)).isAir()) {
            d++;
        }
        return d;
    }

    private void land(ServerPlayer p) {
        int m = (int) length;
        p.stopRiding();
        p.fallDistance = 0;
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 20, 0, false, false));
        if (m > 8) {
            Logbook.score(p, "abseil", m * 4);
            Logbook.grant(p, "abseil");
            Mountain.info(p, T.pack("%s m abseil", m) + " • +" + m * 4 + " pts");
            Race.signal(p, 1.5f);
        }
        discard();
    }

    protected net.minecraft.world.entity.InterpolationHandler createInterpolationHandler() {
        return net.minecraft.world.entity.LinearInterpolationHandler.create(this, 3);
    }

    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            getInterpolation().interpolate();
            return;
        }
        if (!(getFirstPassenger() instanceof ServerPlayer p) || !p.isAlive()) {
            discard();
            return;
        }
        p.fallDistance = 0;
        switch (mode()) {
            case 1 -> abseiling(p);
            case 2 -> {
                double y = getY() - .2;
                boolean ground = y <= baseY + .1
                    || !level().noCollision(this, new AABB(getX() - .25, y, getZ() - .25, getX() + .25, y + .2, getZ() + .25))
                        && y < baseY + 3;
                setPos(getX() + (out < 1 ? face.getStepX() * .05 : 0), y, getZ() + (out < 1 ? face.getStepZ() * .05 : 0));
                out += .05;
                if (ground) {
                    p.stopRiding();
                    p.teleportTo(getX() + face.getStepX() * .3, Math.max(baseY, y) + .1, getZ() + face.getStepZ() * .3);
                    p.fallDistance = 0;
                    discard();
                }
            }
            default -> climbing(p);
        }
    }

    protected void removePassenger(Entity e) {
        super.removePassenger(e);
        // Unclipped in mid-air: the belay still brakes the fall.
        if (!level().isClientSide() && e instanceof ServerPlayer p && p.isAlive() && !isRemoved()) {
            p.fallDistance = 0;
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, mode() == 1 ? 60 : 240, 0, false, false));
        }
    }
}
