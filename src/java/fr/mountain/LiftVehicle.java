package fr.mountain;

import net.minecraft.server.level.ServerLevel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import fr.mountain.LiftTrack.Spot;
import fr.mountain.LiftTrack.Stop;

/** The occupied vehicle of a lift: carries its riders along the line and sets them down in the stations. */
public final class LiftVehicle extends Entity {
    /** The game no longer sends plain tags with its entities: this is how ours travel. */
    static final net.minecraft.network.syncher.EntityDataSerializer<CompoundTag> TAG =
        net.minecraft.network.syncher.EntityDataSerializer.forValueType(net.minecraft.network.codec.ByteBufCodecs.TRUSTED_COMPOUND_TAG);
    private static final EntityDataAccessor<BlockPos> LINE = SynchedEntityData.defineId(LiftVehicle.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> INDEX = SynchedEntityData.defineId(LiftVehicle.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FLEET = SynchedEntityData.defineId(LiftVehicle.class, EntityDataSerializers.INT);
    /** Who sits where, and the skis on each pair of feet: seat numbers as keys. */
    private static final EntityDataAccessor<CompoundTag> SEATS = SynchedEntityData.defineId(LiftVehicle.class, TAG);

    /** One rider's journey: from which station, on which side, and the skis to put back on. */
    private record Trip(int seat, int from, boolean up, ItemStack skis) {
    }

    private final Map<Integer, Trip> trips = new HashMap<>();
    private int empty;

    public LiftVehicle(EntityType<? extends LiftVehicle> t, Level l) {
        super(t, l);
        noPhysics = true;
    }

    public boolean hurtServer(ServerLevel l, net.minecraft.world.damagesource.DamageSource s, float amount) {
        return false;
    }

    protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(LINE, BlockPos.ZERO);
        data.define(INDEX, 0);
        data.define(FLEET, 0);
        data.define(SEATS, new CompoundTag());
    }

    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput t) {
    }

    protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput t) {
    }

    public boolean shouldBeSaved() {
        return false;
    }

    public boolean isNoGravity() {
        return true;
    }

    public boolean isPickable() {
        return !isRemoved();
    }

    public LivingEntity getControllingPassenger() {
        return null;
    }

    BlockPos lift() {
        return entityData.get(LINE);
    }

    int index() {
        return entityData.get(INDEX);
    }

    /** The line with the fleet this vehicle belongs to, or null when it is gone. */
    Ropeway line() {
        Ropeway w = LiftNetwork.find(level(), lift());
        return w == null ? null : w.carrying(entityData.get(FLEET));
    }

    // ---- Seats ---------------------------------------------------------------------------
    int seat(Entity e) {
        CompoundTag t = entityData.get(SEATS);
        for (String k : t.keySet()) {
            if (t.getCompoundOrEmpty(k).getIntOr("Who", 0) == e.getId()) {
                return Integer.parseInt(k);
            }
        }
        return Math.max(0, getPassengers().indexOf(e));
    }

    /** The skis somebody wears while sitting here, or nothing. */
    ItemStack skis(Entity e) {
        return Tags.stack(entityData.get(SEATS).getCompoundOrEmpty(String.valueOf(seat(e))).getCompoundOrEmpty("Skis"), registryAccess());
    }

    private void seats() {
        CompoundTag t = new CompoundTag();
        trips.forEach((who, trip) -> {
            CompoundTag c = new CompoundTag();
            c.putInt("Who", who);
            if (!trip.skis.isEmpty()) {
                c.put("Skis", Tags.stack(trip.skis, registryAccess()));
            }
            t.put(String.valueOf(trip.seat), c);
        });
        entityData.set(SEATS, t);
    }

    /** The free seat nearest to where somebody stands, -1 when the vehicle is full. */
    private int free(Ropeway w, Spot at, Entity e, int offered) {
        if (trips.size() >= offered) {
            return -1;
        }
        boolean[] taken = new boolean[w.places()];
        for (Trip t : trips.values()) {
            taken[Math.min(taken.length - 1, t.seat)] = true;
        }
        int best = -1;
        double near = 1e9;
        for (int k = 0; k < taken.length; k++) {
            if (!taken[k]) {
                Vec3 v = place(w, at, w.seat(index(), k));
                double d = v.distanceToSqr(e.getX(), v.y, e.getZ());
                if (d < near - 1e-6) {
                    near = d;
                    best = k;
                }
            }
        }
        return best;
    }

    private static Vec3 place(Ropeway w, Spot at, Ropeway.Seat s) {
        double a = Math.toRadians(at.yaw()), lift = w.kind.family == LiftKind.Family.RAIL ? s.forward() * at.slope() : 0;
        return new Vec3(at.x() - s.right() * Math.cos(a) - s.forward() * Math.sin(a), at.y() + s.up() + lift, at.z() - s.right() * Math.sin(a) + s.forward() * Math.cos(a));
    }

    /** Never written to disk. The type may not say so itself: the game lets nobody ride a type that cannot be saved. */
    @Override
    public boolean saveAsPassenger(net.minecraft.world.level.storage.ValueOutput out) {
        return false;
    }

    protected boolean canAddPassenger(Entity e) {
        Ropeway w = line();
        return w != null && getPassengers().size() < w.places();
    }

    protected void positionRider(Entity e, MoveFunction m) {
        Ropeway w = line();
        if (w == null) {
            m.accept(e, getX(), getY(), getZ());
            return;
        }
        Ropeway.Seat s = w.seat(index(), Math.min(w.places() - 1, seat(e)));
        Spot at = new Spot(getX(), getY(), getZ(), getYRot(), slope(w), 0);
        if (LiftSwing.free(w)) {
            s = swung(w, s);
        }
        Vec3 v = place(w, at, s);
        m.accept(e, v.x, v.y, v.z);
        if (!w.standing(index()) || w.kind.family == LiftKind.Family.TOW) {
            // Riders in the front row of a gondola look back at the others.
            e.setYBodyRot(getYRot() + (s.backwards() ? 180 : 0));
        }
    }

    /** The seat once the vehicle leans on its hanger: turned about the cable, like the drawing. */
    private Ropeway.Seat swung(Ropeway w, Ropeway.Seat s) {
        double now = level().getGameTime(), q = w.distance(index(), now);
        double p = Math.toRadians(LiftSwing.pitch(w, q, now)), r = Math.toRadians(LiftSwing.roll(level(), w, index(), w.floor(index(), q), now));
        double x = -s.right(), y = s.up() - w.hang(), z = s.forward();
        double across = x * Math.cos(r) - y * Math.sin(r), down = x * Math.sin(r) + y * Math.cos(r);
        return new Ropeway.Seat(-across, down * Math.cos(p) - z * Math.sin(p) + w.hang(), down * Math.sin(p) + z * Math.cos(p), s.backwards());
    }

    private double slope(Ropeway w) {
        return w.kind.family == LiftKind.Family.RAIL ? w.at(index(), level().getGameTime()).slope() : 0;
    }

    /** Riders of a cable car stand, those of a chair sit. */
    public boolean standing() {
        Ropeway w = line();
        return w != null && w.standing(index());
    }

    public boolean towing() {
        Ropeway w = line();
        return w != null && w.kind.family == LiftKind.Family.TOW;
    }

    // ---- Boarding ------------------------------------------------------------------------
    public InteractionResult interact(Player p, InteractionHand h, net.minecraft.world.phys.Vec3 at) {
        Ropeway w = line();
        if (p instanceof ServerPlayer s && w != null) {
            Stop stop = w.boarding(w.distance(index(), level().getGameTime()));
            if (stop == null) {
                Mountain.info(s, "Board in the station");
                return InteractionResult.CONSUME;
            }
            if (w.halt != LiftService.Halt.NONE || !w.serves(stop) || !SkiPass.admit(s, w)) {
                return InteractionResult.CONSUME;
            }
            board(s, w, index(), stop, w.places());
        }
        return InteractionResult.SUCCESS;
    }

    /** Puts the vehicle somebody rides away in their bag. */
    static void stow(ServerPlayer p) {
        if (p.getVehicle() instanceof Ride r) {
            p.stopRiding();
            if (!r.isRemoved()) {
                r.pickup(p);
            }
        }
    }

    private static LiftVehicle present(Level l, Ropeway w, int i, Spot q) {
        for (LiftVehicle c : l.getEntitiesOfClass(LiftVehicle.class, new AABB(q.x() - 4, q.y() - 8, q.z() - 4, q.x() + 4, q.y() + 8, q.z() + 4))) {
            if (c.index() == i && c.lift().equals(w.id) && c.entityData.get(FLEET) == w.fleet && !c.isRemoved()) {
                return c;
            }
        }
        return null;
    }

    private static LiftVehicle summon(Level l, Ropeway w, int i) {
        Spot q = resting(l, w, w.at(i, l.getGameTime()));
        LiftVehicle c = present(l, w, i, q);
        if (c == null) {
            c = new LiftVehicle(Mountain.LIFT_VEHICLE, l);
            c.entityData.set(LINE, w.id);
            c.entityData.set(INDEX, i);
            c.entityData.set(FLEET, w.fleet);
            c.place(q);
            c.setOldPosAndRot();
            l.addFreshEntity(c);
        }
        return c;
    }

    /** Takes a seat; the skis stay where they are as long as no seat is certain. */
    static boolean board(ServerPlayer p, Ropeway w, int i, Stop stop, int offered) {
        Entity on = p.getVehicle();
        if (on != null && !(on instanceof Ride)) {
            return false;
        }
        LiftVehicle c = summon(p.level(), w, i);
        Spot q = resting(p.level(), w, w.at(i, p.level().getGameTime()));
        int seat = c.free(w, q, p, offered);
        if (seat < 0) {
            return false;
        }
        ItemStack skis = on instanceof Ride r && w.kind.skiing() && Ride.slides(r.gear()) ? r.stack().copy() : ItemStack.EMPTY;
        stow(p);
        if (p.isPassenger()) {
            return false;
        }
        c.trips.put(p.getId(), new Trip(seat, stop.head(), stop.up(), skis));
        c.seats();
        if (!p.startRiding(c, true, true)) {
            c.trips.remove(p.getId());
            c.seats();
            return false;
        }
        int s = (int) (w.ride() / 20);
        p.sendOverlayMessage(T.of(w.kind.closed() ? "%s • %s min %s s" : "%s • %s min %s s • sneak to jump off", T.of(w.name), s / 60, s % 60));
        p.level().playSound(null, p.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, .7f, 1.2f);
        return true;
    }

    CompoundTag memory(Player p) {
        CompoundTag t = new CompoundTag();
        Trip trip = trips.get(p.getId());
        t.putLong("Lift", lift().asLong());
        t.putInt("Index", index());
        t.putInt("Fleet", entityData.get(FLEET));
        t.putInt("Seat", trip == null ? 0 : trip.seat);
        t.putInt("From", trip == null ? 0 : trip.from);
        t.putBoolean("Up", trip == null || trip.up);
        if (trip != null) {
            t.put("Skis", Tags.stack(trip.skis, registryAccess()));
        }
        return t;
    }

    /** Back in the game, in the same cabin, wherever it has got to. */
    static boolean resume(ServerPlayer p, CompoundTag t) {
        Ropeway w = LiftNetwork.find(p.level(), BlockPos.of(t.getLongOr("Lift", 0)));
        w = w == null ? null : w.carrying(t.getIntOr("Fleet", 0));
        int i = t.getIntOr("Index", 0);
        if (w == null || i >= w.count) {
            return false;
        }
        Spot q = resting(p.level(), w, w.at(i, p.level().getGameTime()));
        p.stopRiding();
        p.teleportTo(q.x(), q.y(), q.z());
        LiftVehicle c = summon(p.level(), w, i);
        int seat = t.getIntOr("Seat", 0);
        for (Trip o : c.trips.values()) {
            if (o.seat == seat) {
                seat = c.free(w, q, p, w.places());
                break;
            }
        }
        if (seat < 0) {
            return false;
        }
        c.trips.put(p.getId(), new Trip(seat, t.getIntOr("From", 0), t.getBooleanOr("Up", false), Tags.stack(t.getCompoundOrEmpty("Skis"), p.registryAccess())));
        c.seats();
        return p.startRiding(c, true, true);
    }

    // ---- Moving --------------------------------------------------------------------------
    private void place(Spot q) {
        setPos(q.x(), q.y(), q.z());
        setYRot((float) q.yaw());
    }

    /** A towed skier follows the snow under the cable, everybody else the cable itself. */
    static Spot resting(Level l, Ropeway w, Spot q) {
        if (w.kind.family != LiftKind.Family.TOW) {
            return q;
        }
        double sum = 0, n = 0, a = Math.toRadians(q.yaw());
        for (int k = -1; k <= 1; k++) {
            double y = LiftClearance.ground(l, q.x() - Math.sin(a) * k * .7, q.y() + w.hang(), q.z() + Math.cos(a) * k * .7);
            if (!Double.isNaN(y)) {
                sum += y;
                n++;
            }
        }
        return n == 0 ? q : new Spot(q.x(), sum / n + .05, q.z(), q.yaw(), q.slope(), q.distance());
    }

    protected net.minecraft.world.entity.InterpolationHandler createInterpolationHandler() {
        return new net.minecraft.world.entity.InterpolationHandler.NoOpInterpolationHandler() {
            public boolean interpolateTo(net.minecraft.world.entity.PositionPath to, float yaw, float pitch, boolean turned) {
                return true;
            }
        };
    }

    public void tick() {
        super.tick();
        Ropeway w = line();
        double now = level().getGameTime();
        if (w == null || index() >= w.count) {
            if (!level().isClientSide()) {
                evacuate();
            }
            return;
        }
        Spot q = resting(level(), w, w.at(index(), now));
        boolean far = position().distanceToSqr(q.x(), q.y(), q.z()) > 1024;
        place(q);
        if (far) {
            setOldPosAndRot();
        }
        if (level().isClientSide()) {
            return;
        }
        if (!isVehicle()) {
            if (++empty > 10) {
                discard();
            }
            return;
        }
        empty = 0;
        Stop stop = w.alighting(q.distance());
        if (stop != null && tickCount % 3 == 0) {
            arrive(w, q, stop);
        }
        for (int k = 1; k < w.heads.length - 1; k++) {
            // A thud on every pylon.
            var h = w.heads[k];
            if (!w.kind.ground() && w.moving(now) && Math.hypot(h.x() - q.x(), h.z() - q.z()) < w.gauge + w.speed / 2 + .1) {
                level().playSound(null, blockPosition(), Noise.of("block.chain.step"), SoundSource.PLAYERS, .8f, .7f);
                break;
            }
        }
    }

    /** The line has gone: everybody is let down to the ground. */
    private void evacuate() {
        for (Entity e : List.copyOf(getPassengers())) {
            e.stopRiding();
        }
        discard();
    }

    /** At the end of the line everybody gets off; half-way, those who ask for it. */
    private void arrive(Ropeway w, Spot q, Stop stop) {
        boolean last = w.service.last > 0 && stop.up() && stop.head() >= w.service.last;
        boolean end = last || stop.head() == 0 || stop.head() == w.heads.length - 1;
        for (Entity e : List.copyOf(getPassengers())) {
            Trip t = trips.get(e.getId());
            if (!end || t != null && t.from == stop.head()) {
                continue;
            }
            Vec3 foot = exit(w, q, e);
            if (foot != null) {
                land(w, q, e, foot, stop);
            }
        }
    }

    private void land(Ropeway w, Spot q, Entity e, Vec3 foot, Stop stop) {
        Trip t = trips.get(e.getId());
        e.stopRiding();
        e.teleportTo(foot.x, foot.y, foot.z);
        e.fallDistance = 0;
        if (e instanceof ServerPlayer p) {
            Mountain.info(p, T.pack(stop.head() == 0 || stop.head() == w.heads.length - 1 ? "End of the line" : "Middle station") + " • " + Mountain.altitude(p.getBlockY()));
            Logbook.grant(p, "chairlift");
            Stats.add(p, "rides", 1);
            Stats.add(p, "climbed", (int) Math.max(0, t == null ? 0 : w.heads[stop.head()].y() - w.heads[Math.min(w.heads.length - 1, t.from)].y()));
            if (t != null && !t.skis.isEmpty()) {
                glide(p, t.skis, foot, w.kind.family == LiftKind.Family.BELT ? 0 : 25 * outside(w, q));
            }
        }
    }

    /** Whoever sat down with skis on stands up with skis on, as long as there is snow to glide away on. */
    private void glide(ServerPlayer p, ItemStack skis, Vec3 foot, float turn) {
        var floor = level().getBlockState(BlockPos.containing(foot.x, foot.y - .2, foot.z));
        var over = level().getBlockState(BlockPos.containing(foot));
        boolean snow = floor.is(Mountain.piste) || floor.is(Blocks.SNOW_BLOCK) || floor.is(Blocks.SNOW) || over.is(Mountain.groomed) || over.is(Blocks.SNOW) || floor.is(Mountain.groomed);
        if (!snow) {
            return;
        }
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (ItemStack.isSameItemSameComponents(s, skis)) {
                Ride r = Ride.create(level(), s, foot.x, foot.y, foot.z, getYRot() + turn);
                if (!p.isCreative()) {
                    s.shrink(1);
                }
                level().addFreshEntity(r);
                p.setYRot(getYRot() + turn);
                p.startRiding(r, true, true);
                return;
            }
        }
    }

    /** May somebody get up now? Never out of a closed cabin on its way, except when it hangs there. */
    public boolean mayLeave() {
        Ropeway w = line();
        double now = level().getGameTime();
        return w == null || !w.kind.closed() || !w.moving(now) || w.open(w.distance(index(), now)) > .4;
    }

    // ---- Getting off ---------------------------------------------------------------------
    /** Which side of the vehicle, 1 for its right, looks away from the middle of the station it is in. */
    private static int outside(Ropeway w, Spot q) {
        LiftTrack.Head near = w.heads[0];
        for (LiftTrack.Head h : w.heads) {
            if (Math.hypot(h.x() - q.x(), h.z() - q.z()) < Math.hypot(near.x() - q.x(), near.z() - q.z())) {
                near = h;
            }
        }
        double a = Math.toRadians(q.yaw());
        return (q.x() - near.x()) * -Math.cos(a) + (q.z() - near.z()) * -Math.sin(a) >= 0 ? 1 : -1;
    }

    /** A free place to stand: on the side of the doors, or clear of the chairs that follow, ahead of the belt of a carpet. */
    private Vec3 exit(Ropeway w, Spot q, Entity who) {
        Ropeway.Seat s = w.seat(index(), Math.min(w.places() - 1, seat(who)));
        double side = w.width(index()) / 2 + .8, front = w.depth(index()) / 2 + .9;
        List<double[]> tries = new ArrayList<>();
        if (w.kind.skiing() && !w.cabin(index())) {
            if (w.kind.family != LiftKind.Family.BELT) {
                // Never in front of a chair: the next ones would go through whoever takes their time.
                int out = outside(w, q);
                for (double away : new double[]{0, .8, 1.6}) {
                    for (double k : new double[]{.8, 1.6, 0, 2.4, -.8, 3.2}) {
                        tries.add(new double[]{out * (side + away), k});
                    }
                }
            }
            for (double ahead : new double[]{1.5, 2.3, 3.1, .9}) {
                for (double k : new double[]{0, .5, -.5, 1, -1}) {
                    tries.add(new double[]{s.right() + k, ahead});
                }
            }
        } else {
            boolean right = w.doors == 0 || w.doors == 2, left = w.doors == 1 || w.doors == 2;
            for (double out : new double[]{0, .8, 1.6, 2.4}) {
                for (double k : new double[]{0, .8, -.8, 1.6, -1.6, 2.4, -2.4}) {
                    if (right && (s.right() >= 0 || !left)) {
                        tries.add(new double[]{side + out, s.forward() + k});
                    }
                    if (left && (s.right() < 0 || !right)) {
                        tries.add(new double[]{-side - out, s.forward() + k});
                    }
                    if (w.doors == 3) {
                        tries.add(new double[]{s.right() + k, front + out});
                    }
                }
            }
            if (right && left) {
                // The other platform, when this one is missing or full.
                for (double k : new double[]{0, .8, -.8, 1.6, -1.6}) {
                    tries.add(new double[]{s.right() >= 0 ? -side : side, s.forward() + k});
                }
            }
        }
        double a = Math.toRadians(q.yaw()), fx = -Math.sin(a), fz = Math.cos(a);
        for (double[] o : tries) {
            // To the right of somebody looking along +z is -x.
            Vec3 v = floor(q.x() + fx * o[1] - fz * o[0], q.y(), q.z() + fz * o[1] + fx * o[0]);
            if (v != null && vacant(v, who)) {
                return v;
            }
        }
        return null;
    }

    private Vec3 floor(double px, double y, double pz) {
        for (int dy = 1; dy >= -3; dy--) {
            BlockPos b = BlockPos.containing(px, y + dy, pz), under = b.below();
            var ground = level().getBlockState(under);
            var here = level().getBlockState(b).getCollisionShape(level(), b);
            double step = here.isEmpty() ? 0 : here.max(Direction.Axis.Y);
            if (step > .9 || !ground.isFaceSturdy(level(), under, Direction.UP) || !level().getBlockState(b.above()).getCollisionShape(level(), b.above()).isEmpty()) {
                continue;
            }
            return new Vec3(px, b.getY() + step + .02, pz);
        }
        return null;
    }

    private boolean vacant(Vec3 v, Entity who) {
        // Shoulders count too: not half inside the wall of the cabin of the attendant.
        if (!level().noCollision(new AABB(v.x - .3, v.y, v.z - .3, v.x + .3, v.y + 1.8, v.z + .3))) {
            return false;
        }
        for (Entity o : level().getEntities(this, new AABB(v.x - .28, v.y, v.z - .28, v.x + .28, v.y + 1.7, v.z + .28))) {
            if (o != who && o instanceof LivingEntity && !o.isPassenger()) {
                return false;
            }
        }
        return true;
    }

    public Vec3 getDismountLocationForPassenger(LivingEntity p) {
        Ropeway w = line();
        if (w != null && !level().isClientSide() && w.open(w.distance(index(), level().getGameTime())) > .4) {
            Vec3 v = exit(w, resting(level(), w, w.at(index(), level().getGameTime())), p);
            if (v != null) {
                return v;
            }
        }
        return position();
    }

    protected void removePassenger(Entity e) {
        super.removePassenger(e);
        if (level().isClientSide()) {
            return;
        }
        // The others keep their own seats.
        trips.remove(e.getId());
        seats();
        if (e instanceof Player p && !p.isRemoved()) {
            LiftRiders.lower(p);
        }
    }
}
