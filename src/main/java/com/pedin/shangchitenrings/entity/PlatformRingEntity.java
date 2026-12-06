package com.pedin.shangchitenrings.entity;

import com.pedin.shangchitenrings.ability.TenRingsStateManager;
import com.pedin.shangchitenrings.registry.ModEntities;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public class PlatformRingEntity extends Entity {
    private static final DustParticleOptions CYAN_ENERGY = new DustParticleOptions(0x3BE8FF, 1.15F);

    private static final EntityDataAccessor<Boolean> DATA_RETURNING =
            SynchedEntityData.defineId(PlatformRingEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_FROM_RIGHT =
            SynchedEntityData.defineId(PlatformRingEntity.class, EntityDataSerializers.BOOLEAN);

    private UUID ownerUuid;
    private int abandonedTicks = 0;
    private int returnTicks = 0;
    private Vec3 returnStart = Vec3.ZERO;

    public PlatformRingEntity(EntityType<? extends PlatformRingEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public PlatformRingEntity(Level level, ServerPlayer owner, Vec3 pos, boolean fromRight) {
        this(ModEntities.PLATFORM_RING, level);
        this.ownerUuid = owner.getUUID();
        setFromRight(fromRight);
        setPos(pos);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_RETURNING, false);
        builder.define(DATA_FROM_RIGHT, true);
    }

    public boolean isReturning() {
        return this.entityData.get(DATA_RETURNING);
    }

    public void setReturning(boolean returning) {
        this.entityData.set(DATA_RETURNING, returning);
    }

    public boolean isFromRight() {
        return this.entityData.get(DATA_FROM_RIGHT);
    }

    public void setFromRight(boolean fromRight) {
        this.entityData.set(DATA_FROM_RIGHT, fromRight);
    }

    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    @Override
    public boolean canBeCollidedWith(Entity other) {
        // Solid 1-block stepping platform until recalled or timed out
        return !isReturning();
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    public void forceRecall() {
        if (!isReturning()) {
            setReturning(true);
            this.returnTicks = 0;
            this.returnStart = position();
        }
    }

    @Override
    public void tick() {
        super.tick();

        if (level().isClientSide()) {
            if (!isReturning() && this.tickCount % 6 == 0) {
                level().addParticle(CYAN_ENERGY,
                        getX() + (random.nextDouble() - 0.5D) * 0.7D,
                        getY() + 0.14D,
                        getZ() + (random.nextDouble() - 0.5D) * 0.7D,
                        0.0D, 0.01D, 0.0D);
            }
            return;
        }

        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }

        Entity ownerEnt = ownerUuid != null ? serverLevel.getEntity(ownerUuid) : null;
        if (!(ownerEnt instanceof ServerPlayer owner) || !owner.isAlive()) {
            discard();
            return;
        }

        if (isReturning()) {
            this.returnTicks++;
            Vec3 handPos = owner.position().add(0.0D, owner.getBbHeight() * 0.58D, 0.0D);
            double t = Math.min(1.0D, this.returnTicks / 8.0D);
            Vec3 pos = this.returnStart.lerp(handPos, t).add(0.0D, Math.sin(t * Math.PI) * 0.35D, 0.0D);
            setPos(pos);
            if (t >= 1.0D || pos.distanceToSqr(handPos) <= 1.2D) {
                TenRingsStateManager.onPlatformRingReturned(owner, isFromRight());
                discard();
            }
            return;
        }

        // Switching to Hotbar Slot 1 immediately recalls all platform rings even while standing on them
        if (TenRingsStateManager.shouldRecallPlatforms(owner)) {
            forceRecall();
            return;
        }

        if (isOwnerStandingOn(owner)) {
            // Never return the ring while the player is standing on it!
            this.abandonedTicks = 0;
        } else {
            this.abandonedTicks++;
            // Return 2 seconds (40 ticks) after player moves off the ring
            if (this.abandonedTicks >= 40) {
                forceRecall();
            }
        }
    }

    public boolean isOwnerStandingOn(ServerPlayer owner) {
        AABB ownerBox = owner.getBoundingBox();
        AABB ringBox = this.getBoundingBox();
        return ownerBox.maxX >= ringBox.minX - 0.18D
                && ownerBox.minX <= ringBox.maxX + 0.18D
                && ownerBox.maxZ >= ringBox.minZ - 0.18D
                && ownerBox.minZ <= ringBox.maxZ + 0.18D
                && ownerBox.minY >= ringBox.minY - 0.15D
                && ownerBox.minY <= ringBox.maxY + 0.38D;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putBoolean("Returning", isReturning());
        output.putBoolean("FromRight", isFromRight());
        output.putInt("AbandonedTicks", abandonedTicks);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        setReturning(input.getBooleanOr("Returning", false));
        setFromRight(input.getBooleanOr("FromRight", true));
        this.abandonedTicks = input.getIntOr("AbandonedTicks", 0);
    }
}
