package fr.mountain;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** An invisible place to sit, gone as soon as nobody is on it. */
final class Seat extends Entity {
    static EntityType<Seat> TYPE;

    Seat(EntityType<Seat> t, Level l) {
        super(t, l);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Never written to disk. The type may not say so itself: the game lets nobody ride a type that cannot be saved. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean saveAsPassenger(net.minecraft.world.level.storage.ValueOutput out) {
        return false;
    }

    static void register() {
        TYPE = Mountain.entity("seat", EntityType.Builder.<Seat>of(Seat::new, MobCategory.MISC).sized(.1f, .1f).clientTrackingRange(6));
    }

    static void sit(ServerLevel l, Entity who, Vec3 at, Direction face) {
        if (!l.getEntitiesOfClass(Seat.class, new AABB(at, at).inflate(.3)).isEmpty()) {
            return;
        }
        Seat s = new Seat(TYPE, l);
        s.snapTo(at.x, at.y, at.z, face.toYRot(), 0);
        l.addFreshEntity(s);
        who.setYRot(face.toYRot());
        who.startRiding(s, true, true);
    }

    public void tick() {
        super.tick();
        if (!level().isClientSide() && (getPassengers().isEmpty() || level().isEmptyBlock(blockPosition()))) {
            discard();
        }
    }

    public Vec3 getDismountLocationForPassenger(LivingEntity e) {
        return new Vec3(getX(), Math.floor(getY()) + 1, getZ());
    }

    public boolean hurtServer(ServerLevel l, net.minecraft.world.damagesource.DamageSource s, float amount) {
        return false;
    }

    protected void defineSynchedData(SynchedEntityData.Builder data) {
    }

    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput t) {
    }

    protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput t) {
    }
}
