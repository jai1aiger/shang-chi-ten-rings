package com.pedin.shangchitenrings.entity;

import com.pedin.shangchitenrings.ability.TenRingsStateManager;
import com.pedin.shangchitenrings.registry.ModEntities;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

public class LaunchedRingEntity extends Projectile {
    public static final int MODE_ATTACK = 0;
    public static final int MODE_WIND_BURST = 1;
    public static final int MODE_FINAL_BARRAGE = 2;

    public static final int ATTACK_TOTAL_LIFETIME_TICKS = 20; // Strict 1.0s per ring from launch time!

    private static final DustParticleOptions CYAN_ENERGY = new DustParticleOptions(0x3BE8FF, 1.35F);
    private static final DustParticleOptions BARRAGE_ENERGY = new DustParticleOptions(0x5CF2FF, 2.2F);

    private static final EntityDataAccessor<Integer> DATA_MODE =
            SynchedEntityData.defineId(LaunchedRingEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_RETURNING =
            SynchedEntityData.defineId(LaunchedRingEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_TARGET_ID =
            SynchedEntityData.defineId(LaunchedRingEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_FROM_RIGHT =
            SynchedEntityData.defineId(LaunchedRingEntity.class, EntityDataSerializers.BOOLEAN);

    private int ageTicks = 0;
    private int returnTicks = 0;
    private int totalReturnTicks = 12;
    private Vec3 spawnPos = Vec3.ZERO;
    private Vec3 returnStartPos = Vec3.ZERO;
    private Vec3 returnCtrlPos = Vec3.ZERO;
    private float returnCurveSign = 1.0F;
    private boolean hitTriggered = false;

    public LaunchedRingEntity(EntityType<? extends LaunchedRingEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public LaunchedRingEntity(Level level, LivingEntity owner, int mode, int targetId, boolean fromRight) {
        this(ModEntities.LAUNCHED_RING, level);
        setOwner(owner);
        setMode(mode);
        setTargetId(targetId);
        setFromRight(fromRight);
        this.returnCurveSign = owner.getRandom().nextBoolean() ? 1.0F : -1.0F;
        this.spawnPos = owner.getEyePosition().add(0.0D, -0.25D, 0.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_MODE, MODE_ATTACK);
        builder.define(DATA_RETURNING, false);
        builder.define(DATA_TARGET_ID, -1);
        builder.define(DATA_FROM_RIGHT, true);
    }

    public int getMode() {
        return this.entityData.get(DATA_MODE);
    }

    public void setMode(int mode) {
        this.entityData.set(DATA_MODE, mode);
    }

    public boolean isReturning() {
        return this.entityData.get(DATA_RETURNING);
    }

    public void setReturning(boolean returning) {
        this.entityData.set(DATA_RETURNING, returning);
    }

    public int getTargetId() {
        return this.entityData.get(DATA_TARGET_ID);
    }

    public void setTargetId(int targetId) {
        this.entityData.set(DATA_TARGET_ID, targetId);
    }

    public boolean isFromRight() {
        return this.entityData.get(DATA_FROM_RIGHT);
    }

    public void setFromRight(boolean fromRight) {
        this.entityData.set(DATA_FROM_RIGHT, fromRight);
    }

    public void configureLaunch(Vec3 start, Vec3 velocity, float yawDeg) {
        this.spawnPos = start;
        setPos(start);
        setDeltaMovement(velocity);
        setYRot(yawDeg);
        this.yRotO = yawDeg;
    }

    @Override
    public void tick() {
        super.tick();
        ageTicks++;

        if (level().isClientSide()) {
            spawnClientTrail();
            return;
        }

        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }

        Entity owner = getOwner();
        if (!(owner instanceof ServerPlayer ownerPlayer) || !ownerPlayer.isAlive()) {
            discard();
            return;
        }

        int mode = getMode();

        if (isReturning()) {
            tickReturn(serverLevel, ownerPlayer, mode);
            return;
        }

        if (mode == MODE_WIND_BURST) {
            tickWindBurstOutbound(serverLevel, ownerPlayer);
        } else if (mode == MODE_FINAL_BARRAGE) {
            tickBarrageOutbound(serverLevel, ownerPlayer);
        } else {
            tickAttackOutbound(serverLevel, ownerPlayer);
        }
    }

    private void spawnClientTrail() {
        int mode = getMode();
        if (mode == MODE_WIND_BURST) {
            level().addParticle(CYAN_ENERGY, getX(), getY(), getZ(), 0.0D, 0.02D, 0.0D);
            return;
        }
        DustParticleOptions dust = (mode == MODE_FINAL_BARRAGE) ? BARRAGE_ENERGY : CYAN_ENERGY;
        level().addParticle(dust, getX(), getY(), getZ(), 0.0D, 0.0D, 0.0D);
        if (mode == MODE_FINAL_BARRAGE) {
            for (int i = 0; i < 3; i++) {
                double ox = (random.nextDouble() - 0.5D) * 0.9D;
                double oy = (random.nextDouble() - 0.5D) * 0.9D;
                double oz = (random.nextDouble() - 0.5D) * 0.9D;
                level().addParticle(BARRAGE_ENERGY, getX() + ox, getY() + oy, getZ() + oz, 0.0D, 0.0D, 0.0D);
            }
        }
    }

    private void tickAttackOutbound(ServerLevel level, ServerPlayer owner) {
        Vec3 pos = position();
        Vec3 vel = getDeltaMovement();

        Entity lockedTarget = getTargetId() >= 0 ? level.getEntity(getTargetId()) : null;
        if (lockedTarget instanceof LivingEntity living && living.isAlive()) {
            Vec3 toTarget = living.getBoundingBox().getCenter().subtract(pos);
            if (toTarget.lengthSqr() > 0.04D) {
                Vec3 desired = toTarget.normalize().scale(vel.length());
                vel = vel.lerp(desired, 0.36D);
                setDeltaMovement(vel);
            }
        }

        Vec3 nextPos = pos.add(vel);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                level,
                this,
                pos,
                nextPos,
                getBoundingBox().expandTowards(vel).inflate(0.75D),
                e -> e instanceof LivingEntity && e.isAlive() && !e.getUUID().equals(owner.getUUID()),
                0.65F
        );

        if (entityHit != null && entityHit.getEntity() instanceof LivingEntity target) {
            setPos(entityHit.getLocation());
            TenRingsStateManager.onLaunchedRingHit(level, this, owner, target);
            hitTriggered = true;
            beginReturn(owner, true);
            return;
        }

        BlockHitResult blockHit = level.clip(new ClipContext(
                pos,
                nextPos,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                this
        ));
        if (blockHit.getType() != HitResult.Type.MISS) {
            setPos(blockHit.getLocation());
            level.sendParticles(CYAN_ENERGY, blockHit.getLocation().x, blockHit.getLocation().y, blockHit.getLocation().z, 10, 0.25, 0.25, 0.25, 0.02);
            beginReturn(owner, false);
            return;
        }

        setPos(nextPos);
        // Max outbound ~10 ticks (0.5s), leaving 10 ticks (0.5s) to return at exactly 1.0s!
        if (pos.distanceToSqr(spawnPos) >= 36.0D * 36.0D || ageTicks >= 11) {
            beginReturn(owner, false);
        }
    }

    private void tickWindBurstOutbound(ServerLevel level, ServerPlayer owner) {
        Vec3 pos = position();
        Vec3 vel = getDeltaMovement();
        Vec3 nextPos = pos.add(vel);

        BlockHitResult blockHit = level.clip(new ClipContext(
                pos,
                nextPos,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                this
        ));
        if (blockHit.getType() != HitResult.Type.MISS || ageTicks >= 4) {
            Vec3 hitPos = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : nextPos;
            setPos(hitPos);
            for (int i = 0; i < 16; i++) {
                double ang = (Math.PI * 2.0D * i) / 16.0D;
                level.sendParticles(CYAN_ENERGY,
                        hitPos.x + Math.cos(ang) * 0.75D,
                        hitPos.y + 0.08D,
                        hitPos.z + Math.sin(ang) * 0.75D,
                        1, 0.02D, 0.01D, 0.02D, 0.01D);
            }
            beginReturn(owner, false);
            return;
        }

        setPos(nextPos);
    }

    private void tickBarrageOutbound(ServerLevel level, ServerPlayer owner) {
        Vec3 pos = position();
        Vec3 vel = getDeltaMovement();

        Entity lockedTarget = getTargetId() >= 0 ? level.getEntity(getTargetId()) : null;
        if (lockedTarget instanceof LivingEntity living && living.isAlive()) {
            Vec3 toTarget = living.getBoundingBox().getCenter().subtract(pos);
            if (toTarget.lengthSqr() > 0.04D) {
                Vec3 desired = toTarget.normalize().scale(vel.length());
                vel = vel.lerp(desired, 0.40D);
                setDeltaMovement(vel);
            }
        }

        Vec3 nextPos = pos.add(vel);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                level,
                this,
                pos,
                nextPos,
                getBoundingBox().expandTowards(vel).inflate(1.15D),
                e -> e instanceof LivingEntity && e.isAlive() && !e.getUUID().equals(owner.getUUID()),
                0.85F
        );

        if (entityHit != null && entityHit.getEntity() instanceof LivingEntity target) {
            setPos(entityHit.getLocation());
            TenRingsStateManager.onFinalBarrageImpact(level, owner, entityHit.getLocation(), target);
            hitTriggered = true;
            beginReturn(owner, true);
            return;
        }

        BlockHitResult blockHit = level.clip(new ClipContext(
                pos,
                nextPos,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                this
        ));
        if (blockHit.getType() != HitResult.Type.MISS || pos.distanceToSqr(spawnPos) >= 56.0D * 56.0D || ageTicks >= 34) {
            Vec3 impact = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : nextPos;
            setPos(impact);
            LivingEntity near = findClosestLiving(level, owner, impact, 3.6D);
            TenRingsStateManager.onFinalBarrageImpact(level, owner, impact, near);
            beginReturn(owner, near != null);
            return;
        }

        setPos(nextPos);
    }

    private static LivingEntity findClosestLiving(ServerLevel level, ServerPlayer owner, Vec3 center, double radius) {
        AABB box = new AABB(center, center).inflate(radius);
        List<LivingEntity> list = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && !e.getUUID().equals(owner.getUUID()));
        return list.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(center))).orElse(null);
    }

    private void beginReturn(ServerPlayer owner, boolean hitEntity) {
        setReturning(true);
        this.returnTicks = 0;
        this.returnStartPos = position();
        Vec3 ownerAnchor = getOwnerReturnAnchor(owner);
        double dist = this.returnStartPos.distanceTo(ownerAnchor);
        int mode = getMode();

        if (mode == MODE_WIND_BURST) {
            this.totalReturnTicks = 7;
        } else if (mode == MODE_FINAL_BARRAGE) {
            this.totalReturnTicks = Mth.clamp((int) Math.ceil(dist / 2.6D), 8, 22);
        } else {
            // Ensure each thrown ring returns exactly ~1.0s (20 ticks) from launch time!
            this.totalReturnTicks = Math.max(4, ATTACK_TOTAL_LIFETIME_TICKS - this.ageTicks);
        }

        Vec3 dir = ownerAnchor.subtract(this.returnStartPos);
        Vec3 side = new Vec3(-dir.z, 0.0D, dir.x);
        if (side.lengthSqr() < 1.0E-4D) {
            side = new Vec3(1.0D, 0.0D, 0.0D);
        } else {
            side = side.normalize();
        }
        double sideMag = mode == MODE_WIND_BURST ? 0.25D : Math.max(1.2D, Math.min(4.0D, dist * 0.22D)) * this.returnCurveSign;
        double arcHeight = mode == MODE_WIND_BURST ? 0.4D : (hitEntity ? 1.8D : 1.0D);
        this.returnCtrlPos = this.returnStartPos.lerp(ownerAnchor, 0.5D)
                .add(side.scale(sideMag))
                .add(0.0D, arcHeight, 0.0D);
    }

    private void tickReturn(ServerLevel level, ServerPlayer owner, int mode) {
        this.returnTicks++;
        Vec3 ownerAnchor = getOwnerReturnAnchor(owner);
        double t = Math.min(1.0D, (double) this.returnTicks / (double) Math.max(1, this.totalReturnTicks));
        double oneMinus = 1.0D - t;

        Vec3 pos = this.returnStartPos.scale(oneMinus * oneMinus)
                .add(this.returnCtrlPos.scale(2.0D * oneMinus * t))
                .add(ownerAnchor.scale(t * t));
        Vec3 delta = pos.subtract(position());
        setPos(pos);
        setDeltaMovement(delta);

        if (t >= 1.0D || this.returnTicks >= this.totalReturnTicks) {
            TenRingsStateManager.onRingReturned(owner, mode, isFromRight());
            discard();
        }
    }

    private static Vec3 getOwnerReturnAnchor(ServerPlayer owner) {
        return owner.position().add(0.0D, owner.getBbHeight() * 0.58D, 0.0D);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Mode", getMode());
        output.putBoolean("Returning", isReturning());
        output.putInt("AgeTicks", ageTicks);
        output.putBoolean("FromRight", isFromRight());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setMode(input.getIntOr("Mode", MODE_ATTACK));
        setReturning(input.getBooleanOr("Returning", false));
        this.ageTicks = input.getIntOr("AgeTicks", 0);
        setFromRight(input.getBooleanOr("FromRight", true));
    }
}
