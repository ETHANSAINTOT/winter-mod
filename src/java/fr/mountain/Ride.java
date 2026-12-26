package fr.mountain;

import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;

/**
 * Everything one can ride: skis, boards, sleds, raft, snowmobile, canopy and wingsuit. Mounted and left
 * exactly like a horse. The rider's client owns the motion, as with a vanilla boat.
 */
public final class Ride extends Entity {
    enum Ground {
        GROOMED,
        INRUN,
        FRESH,
        RAIL,
        ROUGH
    }

    /** What the controlling client shows and sends; the server leaves it empty. */
    interface RideDisplay {
        void info(String text);

        void trick(String text);

        void state(Ride r, byte event, int points, String text);

        void turn(float yaw);
    }

    static RideDisplay display;
    static final byte NONE = 0, TRICK = 1, CRASH = 2, CAPSIZE = 3, LANDED = 4, RELEASE = 5;
    static final int THERMAL = 56;
    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(Ride.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Float> SPIN = SynchedEntityData.defineId(Ride.class, EntityDataSerializers.FLOAT),
        FLIP = SynchedEntityData.defineId(Ride.class, EntityDataSerializers.FLOAT),
        LEAN = SynchedEntityData.defineId(Ride.class, EntityDataSerializers.FLOAT);
    /** 1 canopy open, 2 wingsuit flying, 4 grab, 8 tuck, 16 airborne, 32 crashed, 64 engine. */
    private static final EntityDataAccessor<Byte> FLAGS = SynchedEntityData.defineId(Ride.class, EntityDataSerializers.BYTE);
    public static final int CANOPY = 1, SUIT = 2, GRAB = 4, TUCK = 8, AIR = 16, DOWN = 32, ENGINE = 64;

    // Interpolated visuals, on every client.
    float spin, spinO, flip, flipO, lean, leanO, tilt, tiltO;
    /** Way covered by the wheels, turns of the rotor, and how far the tools are down. */
    double way, wayO, rotor, rotorO;
    float blade, tiller;
    private float whirl;
    // Keys of the local rider.
    boolean left, right, forward, back, jump, sprint, wasJump;
    Motion motion = new SkiMotion(this, "skis");
    int mounted;
    float lastLook;
    private String gear = "skis";

    public Ride(EntityType<? extends Ride> type, Level level) {
        super(type, level);
        blocksBuilding = true;
    }

    public float maxUpStep() {
        return 1.05f;
    }

    protected net.minecraft.world.entity.InterpolationHandler createInterpolationHandler() {
        return net.minecraft.world.entity.LinearInterpolationHandler.create(this, 3);
    }

    static Ride create(Level level, ItemStack stack, double x, double y, double z, float yaw) {
        Ride r = new Ride(Mountain.RIDE, level);
        r.entityData.set(ITEM, stack.copyWithCount(1));
        r.equip();
        r.refreshDimensions();
        r.snapTo(x, y, z, yaw, 0);
        return r;
    }

    protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(ITEM, ItemStack.EMPTY);
        data.define(SPIN, 0f);
        data.define(FLIP, 0f);
        data.define(LEAN, 0f);
        data.define(FLAGS, (byte) 0);
    }

    public ItemStack stack() {
        return entityData.get(ITEM);
    }

    private String name() {
        return stack().getItem() instanceof Mountain.Gear g ? g.name : "skis";
    }

    public String gear() {
        return gear;
    }

    /** Does this mount belong to a track or a cable, never to its rider? */
    private boolean fixed() {
        return gear.equals(Coaster.SLED) || gear.equals(Zipline.HARNESS);
    }

    private void equip() {
        gear = name();
        noPhysics = fixed();
        motion = Motion.of(this, gear);
        refreshDimensions();
    }

    public boolean flag(int f) {
        return (entityData.get(FLAGS) & f) != 0;
    }

    int visible() {
        return entityData.get(FLAGS);
    }

    float shownLean() {
        return entityData.get(LEAN);
    }

    void flags(int v) {
        entityData.set(FLAGS, (byte) v);
    }

    public void onSyncedDataUpdated(EntityDataAccessor<?> k) {
        super.onSyncedDataUpdated(k);
        if (ITEM.equals(k) && !name().equals(gear)) {
            equip();
        }
    }

    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput t) {
        entityData.set(ITEM, t.read("Item", ItemStack.CODEC).orElse(ItemStack.EMPTY));
        equip();
    }

    protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput t) {
        if (!stack().isEmpty()) {
            t.store("Item", ItemStack.CODEC, stack());
        }
    }

    protected Component getTypeName() {
        return stack().isEmpty() ? super.getTypeName() : stack().getHoverName();
    }

    // ---- Shape and seats ---------------------------------------------------
    static boolean flies(String g) {
        return g.equals("paraglider") || g.equals("wingsuit");
    }

    /** Gear worn on the feet, which stays on in a chairlift. */
    static boolean slides(String g) {
        return g.endsWith("skis") || g.endsWith("board");
    }

    static boolean board(String g) {
        return g.endsWith("board");
    }

    /** Vehicles steered with the keys rather than by looking. */
    static boolean steered(String g) {
        return g.equals("raft") || g.equals("paraglider") || g.equals("sled") || Machine.is(g) && Machine.of(g).kind() != Machine.Kind.BIKE;
    }

    boolean canopy() {
        return flies(gear) && flag(CANOPY);
    }

    boolean suit() {
        return flies(gear) && flag(SUIT);
    }

    boolean engine() {
        return Machine.is(gear) && Machine.of(gear).engine();
    }

    int seats() {
        return switch (gear) {
            case "raft" -> 4;
            case "sled", "evacuation_sled", "paraglider" -> 2;
            default -> Machine.is(gear) ? Machine.of(gear).seats() : 1;
        };
    }

    public EntityDimensions getDimensions(Pose pose) {
        boolean up = isVehicle();
        return switch (gear) {
            case "raft" -> EntityDimensions.scalable(1.9f, up ? 1.5f : .7f);
            case "sled" -> EntityDimensions.scalable(.9f, up ? 1.4f : .45f);
            default -> {
                Machine m = Machine.of(gear);
                yield m == null ? EntityDimensions.scalable(up ? .6f : .95f, up ? 1.85f : .45f)
                    : EntityDimensions.scalable((float) m.width(), (float) (m.height() - (up || m.width() > 2 ? 0 : .7)));
            }
        };
    }

    protected void addPassenger(Entity e) {
        super.addPassenger(e);
        refreshDimensions();
        mounted = tickCount;
        if (e == getFirstPassenger()) {
            setYRot(e.getYRot());
            yRotO = getYRot();
            lastLook = e.getYRot();
        }
    }

    protected void removePassenger(Entity e) {
        super.removePassenger(e);
        refreshDimensions();
        if (level().isClientSide()) {
            return;
        }
        entityData.set(SPIN, 0f);
        entityData.set(FLIP, 0f);
        entityData.set(LEAN, 0f);
        flags(0);
        // A canopy or a suit goes back in the bag with its pilot, never left hanging in the sky.
        if (flies(gear) && !isVehicle() && e instanceof Player p && !isRemoved() && p.isAlive() && !p.isRemoved()) {
            pickup(p);
        }
    }

    /** Somebody hurt, strapped on the stretcher of a rescue sled. */
    public boolean lying(Entity e) {
        int i = getPassengers().indexOf(e);
        return gear.equals("rescue_snowmobile") && i == 2 || gear.equals("evacuation_sled") && i == 1;
    }

    public boolean machine() {
        return Machine.is(gear);
    }

    public boolean bike() {
        return machine() && Machine.of(gear).kind() == Machine.Kind.BIKE;
    }

    protected boolean canAddPassenger(Entity e) {
        return getPassengers().size() < seats();
    }

    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p ? p : null;
    }

    protected void positionRider(Entity e, MoveFunction move) {
        if (!hasPassenger(e)) {
            return;
        }
        int i = getPassengers().indexOf(e);
        double x = 0, y = .1, z = 0;
        switch (gear) {
            case "raft" -> {
                x = i % 2 == 0 ? -.5 : .5;
                z = i < 2 ? -.35 : .55;
                y = -.12;
            }
            case "sled" -> {
                z = i == 0 ? .12 : -.5;
                y = -.3;
            }
            case Coaster.SLED -> {
                y = -.42;
                z = -.1;
            }
            case Zipline.HARNESS -> y = .05;
            case "evacuation_sled" -> {
                if (i > 0) {
                    z = -3.6;
                    y = .22;
                }
            }
            case "paraglider" -> {
                z = i == 0 ? 0 : .45;
                y = i == 0 ? 0 : -.15;
            }
            default -> {
                if (Machine.is(gear)) {
                    double[] q = Machine.of(gear).seat(i);
                    x = q[0];
                    y = q[1];
                    z = q[2];
                }
            }
        }
        double a = toRadians(getYRot());
        move.accept(e, getX() + x * cos(a) * -1 - z * sin(a), getY() + y, getZ() - x * sin(a) + z * cos(a));
        e.setYBodyRot(getYRot());
        if (i > 0 && e instanceof LivingEntity) {
            e.setYHeadRot(e.getYRot());
        }
    }

    public Vec3 getDismountLocationForPassenger(LivingEntity p) {
        double a = toRadians(getYRot());
        for (double d : new double[] {.9, -.9, 0}) {
            Vec3 v = new Vec3(getX() + cos(a) * d, getY() + .1, getZ() + sin(a) * d);
            if (level().noCollision(p, p.getDimensions(Pose.STANDING).makeBoundingBox(v))) {
                return v;
            }
        }
        return position();
    }

    // ---- Interaction ---------------------------------------------------------
    /** Flat gear on the ground is as easy to click as a horse. */
    @Override
    public float getPickRadius() {
        return isVehicle() ? 0 : .6f;
    }

    public boolean isPickable() {
        return !isRemoved();
    }

    public boolean isPushable() {
        return !isVehicle();
    }

    public boolean canBeCollidedWith(Entity other) {
        return false;
    }

    public boolean isNoGravity() {
        return true;
    }

    public ItemStack getPickResult() {
        return stack().copy();
    }

    protected MovementEmission getMovementEmission() {
        return MovementEmission.EVENTS;
    }

    public boolean causeFallDamage(double f, float m, DamageSource s) {
        return false;
    }

    public InteractionResult interact(Player p, InteractionHand hand, net.minecraft.world.phys.Vec3 at) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (refuel(p, p.getItemInHand(hand))) {
            return InteractionResult.CONSUME;
        }
        if (p.isSecondaryUseActive()) {
            if (!isVehicle()) {
                pickup(p);
                return InteractionResult.CONSUME;
            }
            return InteractionResult.PASS;
        }
        return p.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    void pickup(Player p) {
        if (fixed()) {
            discard();
            return;
        }
        ItemStack s = stack().copy();
        discard();
        if (p.isCreative() && p.getInventory().contains(s)) {
            return;
        }
        if (!p.getInventory().add(s)) {
            p.drop(s, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }

    public boolean hurtServer(ServerLevel l, DamageSource s, float amount) {
        if (isRemoved() || isInvulnerableToBase(s)) {
            return false;
        }
        if (s.getEntity() instanceof Player p && !hasPassenger(p) && !isVehicle()) {
            if (!p.isCreative()) {
                spawnAtLocation(l, stack().copy());
            }
            level().playSound(null, blockPosition(), Noise.of("block.wood.break"), SoundSource.PLAYERS, .6f, 1.3f);
            discard();
            return true;
        }
        return false;
    }

    // ---- Fuel and work, on the server ----------------------------------------
    private int heap;
    private BlockPos square = BlockPos.ZERO;

    /** Seconds of driving left in the tank. */
    int fuel() {
        Machine m = Machine.of(gear);
        if (m == null || m.fuel() == 0) {
            return 0;
        }
        return Tags.of(stack()).getIntOr("Fuel", m.fuel());
    }

    private void fill(int seconds) {
        ItemStack s = stack().copy();
        int left = max(0, min(Machine.of(gear).fuel(), seconds));
        Tags.edit(s, t -> t.putInt("Fuel", left));
        entityData.set(ITEM, s);
    }

    private boolean refuel(Player p, ItemStack s) {
        Machine m = Machine.of(gear);
        if (m == null || m.fuel() == 0 || fuel() >= m.fuel()) {
            return false;
        }
        int gives = s.is(Mountain.items.get("jerrycan")) ? 1200 : s.is(net.minecraft.tags.ItemTags.COALS) ? 120 : 0;
        if (gives == 0) {
            return false;
        }
        fill(fuel() + gives);
        if (!p.isCreative()) {
            boolean can = gives > 120;
            s.shrink(1);
            if (can) {
                ItemStack empty = new ItemStack(net.minecraft.world.item.Items.BUCKET);
                if (!p.addItem(empty)) {
                    p.drop(empty, false, net.minecraft.util.Prediction.SERVER_ONLY);
                }
            }
        }
        level().playSound(null, blockPosition(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, .8f, .9f);
        if (p instanceof ServerPlayer q) {
            Mountain.info(q, T.pack("Fuel for %s minutes", fuel() / 60));
        }
        return true;
    }

    private void work(ServerLevel l) {
        if (!isVehicle() || flag(AIR) || getFirstPassenger() == null) {
            return;
        }
        Machine m = Machine.of(gear);
        double moved = hypot(getX() - xo, getZ() - zo);
        if (m != null && m.fuel() > 0 && Settings.server.fuel && tickCount % 20 == 0 && fuel() > 0
            && (moved > .02 || gear.equals("helicopter"))) {
            fill(fuel() - 1);
        }
        if (m != null && moved > .02) {
            heap = Groomer.work(l, this, heap);
        }
        if (gear.equals("raft") || gear.equals("helicopter") || flies(gear) || SnowCover.squareOf(square, blockPosition())) {
            return;
        }
        square = blockPosition();
        if (l.dimension() != Mountain.WORLD || !Settings.server.livingSnow || m != null && m.grooms() && flag(Machine.WORK)) {
            return;
        }
        if (Groomer.snow(l.getBlockState(getOnPos())) || Groomer.snow(l.getBlockState(square))) {
            SnowCover.of(l).pass(l, square.getX(), square.getZ(), m == null ? 1.8 : m.kind() == Machine.Kind.BIKE ? 2 : 6);
        }
    }

    // ---- Tick ------------------------------------------------------------------
    public void tick() {
        super.tick();
        spinO = spin;
        flipO = flip;
        leanO = lean;
        tiltO = tilt;
        boolean mine = isLocalInstanceAuthoritative();
        if (mine) {
            getInterpolation().cancel();
            syncPacketPositionCodec(getX(), getY(), getZ());
            if (level().isClientSide()) {
                drive();
            } else {
                idle();
            }
            move(MoverType.SELF, getDeltaMovement());
        } else {
            getInterpolation().interpolate();
        }
        if (!mine) {
            spin = approach(spin, entityData.get(SPIN));
            flip = approach(flip, entityData.get(FLIP));
            lean += (entityData.get(LEAN) - lean) * .4f;
        }
        if (level().isClientSide()) {
            double run = hypot(getX() - xo, getZ() - zo), dy = getY() - yo;
            float want = run > .05 && !canopy() && !suit() && !gear.equals("helicopter") ? (float) toDegrees(atan2(dy, run)) : 0;
            tilt += (max(-50, min(50, want)) - tilt) * .3f;
            Machine m = Machine.of(gear);
            if (m != null) {
                Vec3 nose = heading(getYRot(), 0);
                wayO = way;
                way += (getX() - xo) * nose.x + (getZ() - zo) * nose.z;
                blade += ((flag(Machine.BLADE) ? 1 : 0) - blade) * .12f;
                tiller += ((flag(Machine.WORK) ? 1 : 0) - tiller) * .12f;
                whirl += ((isVehicle() && flag(ENGINE) ? 1.1f : 0) - whirl) * .03f;
                rotorO = rotor;
                rotor += whirl;
            }
            effects(run);
        }
        applyEffectsFromBlocks();
        if (level() instanceof ServerLevel l) {
            if (gear.equals(Coaster.SLED)) {
                Coaster.watch(l, this);
            } else if (gear.equals(Zipline.HARNESS)) {
                Zipline.watch(l, this);
            } else {
                work(l);
            }
        }
        if (!level().isClientSide() && !isVehicle() && level().getGameTime() % 20 == 0 && getY() < level().getMinY() - 30) {
            discard();
        }
    }

    private static float approach(float a, float b) {
        return abs(b - a) > 200 ? b : a + (b - a) * .5f;
    }

    /** Left alone: slide to a stop, float on water. */
    private void idle() {
        Vec3 v = getDeltaMovement();
        double vy = v.y - .06;
        if (gear.equals("raft") && isInWater()) {
            vy = max(-.1, min(.12, (getFluidHeight(FluidTags.WATER) - .15) * .3));
        }
        setDeltaMovement(v.x * .8, vy, v.z * .8);
    }

    private void effects(double run) {
        var r = random;
        if (engine() && isVehicle()) {
            double a = toRadians(getYRot());
            if (r.nextInt(2) == 0) {
                level().addParticle(ParticleTypes.SMOKE, getX() + sin(a) * 1.1, getY() + .35, getZ() - cos(a) * 1.1, 0, .02, 0);
            }
            if (tickCount % 4 == 0) {
                level().playLocalSound(getX(), getY(), getZ(), SoundEvents.MINECART_RIDING, SoundSource.PLAYERS, .16f,
                    (float) (.7 + run * .9), false);
            }
        }
        if (isVehicle() && run > .35 && onGroundNow() && !gear.equals("raft") && !gear.equals("helicopter")) {
            var b = level().getBlockState(blockPosition().below());
            boolean snow = b.is(Blocks.SNOW_BLOCK) || b.getBlock() instanceof SnowLayerBlock || b.is(Mountain.piste)
                || b.is(Mountain.inrun);
            if (snow) {
                int n = (int) (run * 4 * (1 + abs(lean) / 18) * Settings.client.spray());
                for (int i = 0; i < n; i++) {
                    level().addParticle(r.nextInt(3) == 0 ? ParticleTypes.CLOUD : ParticleTypes.SNOWFLAKE,
                        getX() + r.nextGaussian() * .25, getY() + .08, getZ() + r.nextGaussian() * .25, (xo - getX()) * .12,
                        .06 + r.nextDouble() * .06 * run, (zo - getZ()) * .12);
                }
                if (tickCount % 6 == 0) {
                    level().playLocalSound(getX(), getY(), getZ(), Noise.of("block.snow.step"), SoundSource.PLAYERS, (float) min(.7, run * .4),
                        (float) (.6 + run * .3), false);
                }
            }
        }
        if (gear.equals("raft") && isInWater() && run > .3) {
            for (int i = 0; i < 3; i++) {
                level().addParticle(ParticleTypes.SPLASH, getX() + r.nextGaussian() * .8, getY() + .3, getZ() + r.nextGaussian() * .8, 0,
                    .1, 0);
            }
        }
    }

    private boolean onGroundNow() {
        return !flag(AIR) && !level().getBlockState(BlockPos.containing(getX(), getY() - .6, getZ())).isAir();
    }

    static Vec3 heading(float yaw, double turn) {
        double a = toRadians(yaw + turn);
        return new Vec3(-sin(a), 0, cos(a));
    }

    void share(byte event, int points, String text) {
        if (display != null) {
            display.state(this, event, points, text);
        }
    }

    void trick(String t) {
        if (display != null) {
            display.trick(t);
        }
    }

    void info(String t) {
        if (display != null) {
            display.info(t);
        }
    }

    // ---- Physics of the rider's client --------------------------------------
    private void drive() {
        Entity pilot = getFirstPassenger();
        if (pilot == null) {
            return;
        }
        fallDistance = 0;
        pilot.fallDistance = 0;
        int f = motion.drive(pilot);
        if (motion.air > 2) {
            f |= AIR;
        }
        flags(f);
        wasJump = jump;
        lastLook = pilot.getYRot();
        if (entityData.get(SPIN) != spin || entityData.get(FLIP) != flip || abs(entityData.get(LEAN) - lean) > 1 || flagsSent != f) {
            entityData.set(SPIN, spin);
            entityData.set(FLIP, flip);
            entityData.set(LEAN, lean);
            flagsSent = f;
            share(NONE, 0, "");
        }
    }

    private int flagsSent = -1;
    int poleTick = -1;

    void steer(Entity pilot, float turn) {
        setYRot(getYRot() + turn);
        if (display != null) {
            display.turn(turn);
        }
    }

    /** Touching a slalom pole or a net costs a little speed. */
    void brush(double keep) {
        motion.brush(keep);
    }

    net.minecraft.util.RandomSource random() {
        return random;
    }

    Ground surface() {
        BlockPos on = getOnPos();
        Block b = level().getBlockState(on).getBlock(), feet = level().getBlockState(blockPosition()).getBlock();
        if (feet instanceof SnowLayerBlock && !(b instanceof SnowLayerBlock)) {
            b = feet;
            on = blockPosition();
        }
        if (b == Mountain.rail) {
            return Ground.RAIL;
        }
        if (b == Mountain.inrun || b == Blocks.BLUE_ICE) {
            return Ground.INRUN;
        }
        if (b == Blocks.SNOW) {
            // A dusting of fresh snow does not hide the grooming underneath.
            Block under = level().getBlockState(on.below()).getBlock();
            if (under == Mountain.inrun) {
                return Ground.INRUN;
            }
            if (under == Mountain.piste || under == Mountain.groomed || under == Blocks.PACKED_ICE) {
                return Ground.GROOMED;
            }
            return Ground.FRESH;
        }
        if (b == Mountain.groomed || b == Mountain.piste || b == Blocks.ICE || b == Blocks.PACKED_ICE || b == Blocks.CONCRETE.red() ||
            b == Blocks.CONCRETE.blue() || b instanceof Gate || b == Mountain.blocks.get("boost")) {
            return Ground.GROOMED;
        }
        if (b == Blocks.SNOW_BLOCK || b == Blocks.POWDER_SNOW) {
            return Ground.FRESH;
        }
        return Ground.ROUGH;
    }

    /** Server side of the rider's packet. */
    void receive(ServerPlayer p, float s, float f, float l, int fl) {
        entityData.set(SPIN, s);
        entityData.set(FLIP, f);
        entityData.set(LEAN, l);
        flags(fl);
    }
}
