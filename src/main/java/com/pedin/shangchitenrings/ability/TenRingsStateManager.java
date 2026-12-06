package com.pedin.shangchitenrings.ability;

import com.pedin.shangchitenrings.entity.LaunchedRingEntity;
import com.pedin.shangchitenrings.entity.PlatformRingEntity;
import com.pedin.shangchitenrings.network.BarrageCagePayload;
import com.pedin.shangchitenrings.network.GrappleStatePayload;
import com.pedin.shangchitenrings.network.ImpactShakePayload;
import com.pedin.shangchitenrings.network.ModNetworking;
import com.pedin.shangchitenrings.network.SlotActionPayload;
import com.pedin.shangchitenrings.network.TenRingsStatePayload;
import com.pedin.shangchitenrings.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TenRingsStateManager {
    public static final int DEFENSE_THRESHOLD_HP = 12; // < 6 hearts = < 12.0 HP
    public static final int DEFENSE_DURATION_TICKS = 200; // 10 seconds
    public static final int DEFENSE_COOLDOWN_TICKS = 100; // 5s recharge after barrier completes

    public static final int SLAM_POSE_TICKS = 16;
    public static final int SLAM_IMPACT_TICK = 9;
    public static final int GOD_DUST_DURATION_TICKS = 200; // 10s dust & swirl/axis window
    public static final int GOD_ACTIVE_DURATION_TICKS = 7200; // 6 minutes active
    public static final int GOD_COOLDOWN_TICKS = 6000; // 5 minutes cooldown

    public static final int WIND_BURST_COOLDOWN_TICKS = 14;
    public static final int BARRAGE_COOLDOWN_TICKS = 80;
    public static final int STANCE_PUNCH_TICKS = 12;

    // Damage constants
    public static final float LONG_RANGE_TRUE_DAMAGE = 4.0F; // 2 hearts armor-piercing
    public static final float DENSITY_VI_BONUS_PER_BLOCK = 3.0F; // Density 6 = 0.5 * 6 * fall
    public static final float FINAL_BARRAGE_DAMAGE = 2000.0F; // 1000 hearts
    public static final double GRAPPLE_BLOCKS_PER_RING = 5.0D; // 1 ring = 5m, 10 rings = 50m

    private static final DustParticleOptions DARK_DUST = new DustParticleOptions(0x282D36, 3.4F);
    private static final DustParticleOptions GLOW_DUST = new DustParticleOptions(0x3BE8FF, 1.55F);
    private static final DustParticleOptions BARRAGE_ENERGY = new DustParticleOptions(0x5CF2FF, 2.2F);
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private static final Map<UUID, PlayerRingState> STATES = new ConcurrentHashMap<>();
    private static final Set<UUID> REFLECT_GUARD = new HashSet<>();

    private TenRingsStateManager() {}

    private static final class CrackEntry {
        final BlockPos pos;
        final int crackEntityId;
        int ttl;

        CrackEntry(BlockPos pos, int crackEntityId, int ttl) {
            this.pos = pos;
            this.crackEntityId = crackEntityId;
            this.ttl = ttl;
        }
    }

    private static final class PlayerRingState {
        boolean wasAwakened = false;

        int defenseTicksRemaining = 0;
        int defenseCooldownTicks = 0;

        int slamTicksRemaining = 0;
        int godDustTicksRemaining = 0;
        int godActiveTicksRemaining = 0;
        int godCooldownTicks = 0;

        int stanceTicksRemaining = 0;
        boolean stanceLeftHand = false;
        boolean nextPunchLeft = false;
        boolean nextThrowLeft = false;

        int rapidThrowDebounce = 0;
        int windBurstCooldownTicks = 0;
        int barrageCooldownTicks = 0;
        int godLeapFallGraceTicks = 0;

        // Real physical 5+5 ring deployment pool
        int rightDeployed = 0;
        int leftDeployed = 0;
        int ringsOutBarrageTicks = 0;

        // Slot 3: Mid-air stepping path
        boolean slot3WalkActive = false;

        // Slot 4 Right-Click: Bridge tether (0=off, 1=shoot, 2=attached, 3=2nd-click swing pull, 4=return)
        int grapplePhase = GrapplePhysics.PHASE_OFF;
        int grappleAgeTicks = 0;
        int grappleDurationTicks = 0;
        int grappleRightUsed = 0;
        int grappleLeftUsed = 0;
        int grappleTargetEntityId = -1;
        Vec3 grappleAnchorPos = Vec3.ZERO;
        Vec3 grapplePullDir = Vec3.ZERO;

        // Slot 4 Left-Click: Single free-will entity ring (<=50m) -> 2nd Left-Click forcefully pulls target
        int leftTagEntityId = -1;
        boolean leftTagFromRight = true;

        int modeAgeTicks = 0;
        int lastVisualMode = -1;
        boolean dirtySync = true;

        final List<CrackEntry> activeCracks = new ArrayList<>();
        final ServerBossEvent bossBar = new ServerBossEvent(
                UUID.randomUUID(),
                Component.literal("Ten Rings"),
                BossEvent.BossBarColor.BLUE,
                BossEvent.BossBarOverlay.PROGRESS
        );
        boolean bossBarAdded = false;
    }

    private static PlayerRingState getOrCreate(UUID id) {
        return STATES.computeIfAbsent(id, unused -> new PlayerRingState());
    }

    public static void clearPlayer(UUID id) {
        PlayerRingState removed = STATES.remove(id);
        if (removed != null && removed.bossBarAdded) {
            removed.bossBar.removeAllPlayers();
        }
    }

    private static int getRightAvailable(PlayerRingState s) {
        return Math.max(0, 5 - s.rightDeployed);
    }

    private static int getLeftAvailable(PlayerRingState s) {
        return Math.max(0, 5 - s.leftDeployed);
    }

    private static int getTotalAvailable(PlayerRingState s) {
        return getRightAvailable(s) + getLeftAvailable(s);
    }

    private static Boolean reserveSingleRing(PlayerRingState s, boolean preferLeft) {
        if (preferLeft) {
            if (s.leftDeployed < 5) {
                s.leftDeployed++;
                return Boolean.FALSE;
            }
            if (s.rightDeployed < 5) {
                s.rightDeployed++;
                return Boolean.TRUE;
            }
            return null;
        } else {
            if (s.rightDeployed < 5) {
                s.rightDeployed++;
                return Boolean.TRUE;
            }
            if (s.leftDeployed < 5) {
                s.leftDeployed++;
                return Boolean.FALSE;
            }
            return null;
        }
    }

    private static void releaseSingleRing(PlayerRingState s, boolean fromRight) {
        if (fromRight) {
            if (s.rightDeployed > 0) s.rightDeployed--;
        } else {
            if (s.leftDeployed > 0) s.leftDeployed--;
        }
    }

    private static boolean reserveCount(PlayerRingState s, int count, int[] outRL) {
        if (getTotalAvailable(s) < count) {
            return false;
        }
        int r = 0, l = 0;
        for (int i = 0; i < count; i++) {
            Boolean side = reserveSingleRing(s, (i % 2) == 1);
            if (side == null) break;
            if (side) r++;
            else l++;
        }
        outRL[0] = r;
        outRL[1] = l;
        return (r + l) == count;
    }

    // =========================================================================
    // TICK LOOP
    // =========================================================================

    public static void tickServer(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tickPlayer(player);
        }
    }

    private static void tickPlayer(ServerPlayer player) {
        PlayerRingState state = getOrCreate(player.getUUID());
        ServerLevel level = player.level();
        boolean awakened = ModItems.hasAwakenedTenRings(player);

        if (!player.isAlive()) {
            resetAllActiveAbilities(level, player, state);
            syncPlayerState(player, state, awakened, resolveVisualMode(state));
            return;
        }

        if (awakened && !state.wasAwakened) {
            player.sendSystemMessage(Component.literal("§b[Ten Rings] §f10/10 Rings Awakened — Full Mastery Unlocked!"), true);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.85F, 1.35F);
            state.dirtySync = true;
        } else if (!awakened && state.wasAwakened) {
            resetAllActiveAbilities(level, player, state);
        }
        state.wasAwakened = awakened;

        if (state.defenseCooldownTicks > 0) state.defenseCooldownTicks--;
        if (state.godCooldownTicks > 0) state.godCooldownTicks--;
        if (state.rapidThrowDebounce > 0) state.rapidThrowDebounce--;
        if (state.windBurstCooldownTicks > 0) state.windBurstCooldownTicks--;
        if (state.barrageCooldownTicks > 0) state.barrageCooldownTicks--;
        if (state.stanceTicksRemaining > 0) {
            state.stanceTicksRemaining--;
            state.dirtySync = true;
        }
        if (state.ringsOutBarrageTicks > 0) {
            state.ringsOutBarrageTicks--;
            if (state.ringsOutBarrageTicks == 0) state.dirtySync = true;
        }

        if (state.godLeapFallGraceTicks > 0) {
            state.godLeapFallGraceTicks--;
            if (player.onGround() && state.godLeapFallGraceTicks < 94) {
                state.godLeapFallGraceTicks = 0;
            }
        }

        tickCracks(level, state);

        if (awakened) {
            // 1. Auto-Defense (< 6 Hearts = < 12.0F HP), also protects during God Mode swirl
            if (player.getHealth() < DEFENSE_THRESHOLD_HP
                    && state.defenseTicksRemaining <= 0
                    && state.defenseCooldownTicks <= 0
                    && player.isAlive()) {
                triggerDefenseDome(player, state);
            }

            if (state.slamTicksRemaining > 0) {
                state.slamTicksRemaining--;
                if (state.slamTicksRemaining == (SLAM_POSE_TICKS - SLAM_IMPACT_TICK)) {
                    executeGodSlamImpact(level, player, state);
                }
                state.dirtySync = true;
            }

            if (state.defenseTicksRemaining > 0) {
                tickDefenseDome(level, player, state);
            }

            if (state.godDustTicksRemaining > 0) {
                tickGodDustPhase(level, player, state);
            } else if (state.godActiveTicksRemaining > 0) {
                state.godActiveTicksRemaining--;
                if (state.godActiveTicksRemaining == 0) {
                    state.godCooldownTicks = GOD_COOLDOWN_TICKS;
                    player.sendSystemMessage(Component.literal("§3[God Mode] §7Empowered state faded — 5m cooldown started."), true);
                    state.dirtySync = true;
                }
            }

            // Slot 3 Sky-Walking Ring Path tick
            tickSlot3SkyWalk(level, player, state);

            // Slot 4 Right-Click tether/pull + Left-Click free-will tag tick
            if (state.grapplePhase != GrapplePhysics.PHASE_OFF || state.leftTagEntityId >= 0) {
                tickSlot4Tethers(level, player, state);
            }

            // Self-heal ring pool every 20 ticks if an entity despawned/teleported unexpectedly
            if (player.tickCount % 20 == 0 && (state.rightDeployed > 0 || state.leftDeployed > 0)) {
                reconcileDeployedPool(level, player, state);
            }
        }

        int visualMode = resolveVisualMode(state);
        if (visualMode != state.lastVisualMode) {
            state.modeAgeTicks = 0;
            state.lastVisualMode = visualMode;
            state.dirtySync = true;
        } else {
            state.modeAgeTicks++;
        }

        updateBossBar(player, state, awakened);

        if (state.dirtySync || (player.tickCount % 5 == 0)) {
            syncPlayerState(player, state, awakened, visualMode);
            state.dirtySync = false;
        }
    }

    private static void reconcileDeployedPool(ServerLevel level, ServerPlayer player, PlayerRingState state) {
        boolean grappleOut = state.grapplePhase != GrapplePhysics.PHASE_OFF;
        int liveRight = (grappleOut ? state.grappleRightUsed : 0) + (state.leftTagEntityId >= 0 && state.leftTagFromRight ? 1 : 0);
        int liveLeft = (grappleOut ? state.grappleLeftUsed : 0) + (state.leftTagEntityId >= 0 && !state.leftTagFromRight ? 1 : 0);

        AABB box = player.getBoundingBox().inflate(72.0D);
        for (LaunchedRingEntity r : level.getEntitiesOfClass(LaunchedRingEntity.class, box,
                e -> e.getOwner() != null && e.getOwner().getUUID().equals(player.getUUID())
                        && (e.getMode() == LaunchedRingEntity.MODE_ATTACK || e.getMode() == LaunchedRingEntity.MODE_WIND_BURST))) {
            if (r.isFromRight()) liveRight++;
            else liveLeft++;
        }
        for (PlatformRingEntity p : level.getEntitiesOfClass(PlatformRingEntity.class, box,
                e -> player.getUUID().equals(e.getOwnerUuid()))) {
            if (p.isFromRight()) liveRight++;
            else liveLeft++;
        }

        int clampedR = Math.min(5, liveRight);
        int clampedL = Math.min(5, liveLeft);
        if (state.rightDeployed != clampedR || state.leftDeployed != clampedL) {
            state.rightDeployed = clampedR;
            state.leftDeployed = clampedL;
            state.dirtySync = true;
        }
    }

    private static void resetAllActiveAbilities(ServerLevel level, ServerPlayer player, PlayerRingState state) {
        state.defenseTicksRemaining = 0;
        state.godDustTicksRemaining = 0;
        state.godActiveTicksRemaining = 0;
        state.slamTicksRemaining = 0;
        state.slot3WalkActive = false;
        clearLeftTag(player, state, false);
        finishGrappleReturn(level, player, state, false);
        recallAllPlatformRings(level, player);
        state.rightDeployed = 0;
        state.leftDeployed = 0;
        state.dirtySync = true;
    }

    private static int resolveVisualMode(PlayerRingState state) {
        if (state.godDustTicksRemaining > 0) {
            return TenRingsStatePayload.MODE_GOD_DUST;
        }
        if (state.defenseTicksRemaining > 0) {
            return TenRingsStatePayload.MODE_DEFENSE_DOME;
        }
        if (state.ringsOutBarrageTicks > 0) {
            return TenRingsStatePayload.MODE_BARRAGE_OUT;
        }
        if (state.godActiveTicksRemaining > 0) {
            return TenRingsStatePayload.MODE_GOD_HALO;
        }
        return TenRingsStatePayload.MODE_HANDS;
    }

    private static void syncPlayerState(ServerPlayer player, PlayerRingState state, boolean awakened, int visualMode) {
        int rightVisible = awakened ? getRightAvailable(state) : (ModItems.isTenRingsItem(player.getMainHandItem()) ? 5 : 0);
        int leftVisible = awakened ? getLeftAvailable(state) : (ModItems.isTenRingsItem(player.getOffhandItem()) ? 5 : 0);
        int totalAvail = awakened ? getTotalAvailable(state) : 0;

        if (visualMode != TenRingsStatePayload.MODE_HANDS) {
            rightVisible = 0;
            leftVisible = 0;
        }

        TenRingsStatePayload payload = new TenRingsStatePayload(
                player.getUUID(),
                visualMode,
                state.modeAgeTicks,
                awakened,
                rightVisible,
                leftVisible,
                totalAvail,
                state.slamTicksRemaining,
                state.stanceTicksRemaining,
                isGodModeActive(state),
                state.godDustTicksRemaining > 0,
                state.stanceLeftHand
        );
        ModNetworking.broadcastToTrackingAndSelf(player, payload);
    }

    private static boolean isGodModeActive(PlayerRingState state) {
        return state.godDustTicksRemaining > 0 || state.godActiveTicksRemaining > 0;
    }

    // =========================================================================
    // ABILITY 1: AUTO-DEFENSE HALF-CIRCLE BARRIER (< 6 HEARTS) + 2x REFLECT
    // =========================================================================

    private static void triggerDefenseDome(ServerPlayer player, PlayerRingState state) {
        state.defenseTicksRemaining = DEFENSE_DURATION_TICKS;
        state.dirtySync = true;
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 1.1F, 1.25F);
        player.sendSystemMessage(Component.literal("§b[Ten Rings] §fDefense Barrier Active — 2× Reflect, Resistance & Cleanse!"), true);
    }

    private static void tickDefenseDome(ServerLevel level, ServerPlayer player, PlayerRingState state) {
        state.defenseTicksRemaining--;

        // Purge ALL harmful effects (Darkness, Poison, Weakness, Wither, Slowness, etc.)
        List<Holder<net.minecraft.world.effect.MobEffect>> toRemove = new ArrayList<>();
        for (MobEffectInstance inst : player.getActiveEffects()) {
            if (inst.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                toRemove.add(inst.getEffect());
            }
        }
        for (Holder<net.minecraft.world.effect.MobEffect> eff : toRemove) {
            player.removeEffect(eff);
        }
        player.clearFire();

        // Grant Resistance + Regeneration Healing
        if (player.tickCount % 10 == 0 || !player.hasEffect(MobEffects.REGENERATION)) {
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 50, 2, false, false, true));
        }
        if (player.tickCount % 10 == 0 || !player.hasEffect(MobEffects.RESISTANCE)) {
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 50, 2, false, false, true));
        }

        // Repel nearby attackers & hostile projectiles
        AABB repelBox = player.getBoundingBox().inflate(3.5D);
        for (Entity entity : level.getEntities(player, repelBox)) {
            if (entity instanceof LivingEntity living && living.isAlive() && !living.isAlliedTo(player)) {
                Vec3 push = living.position().subtract(player.position());
                double horiz = Math.hypot(push.x, push.z);
                push = horiz < 0.05D ? new Vec3(0.45D, 0.25D, 0.45D) : new Vec3(push.x / horiz, 0.28D, push.z / horiz);
                living.setDeltaMovement(living.getDeltaMovement().add(push.scale(0.50D)));
                living.hurtMarked = true;
            } else if (entity instanceof Projectile proj && proj.getOwner() != player) {
                Vec3 push = proj.position().subtract(player.position()).normalize().scale(1.35D);
                proj.setDeltaMovement(push);
                proj.hurtMarked = true;
            }
        }

        // Clean circular half-dome ambient particles
        if (player.tickCount % 2 == 0) {
            double t = player.tickCount * 0.30D;
            for (int i = 0; i < 6; i++) {
                double a = t + (Math.PI * 2.0D * i) / 6.0D;
                double px = player.getX() + Math.cos(a) * 1.50D;
                double pz = player.getZ() + Math.sin(a) * 1.50D;
                double py = player.getY() + 0.50D + 0.95D * Math.abs(Math.sin(t + i));
                level.sendParticles(GLOW_DUST, px, py, pz, 1, 0.04D, 0.04D, 0.04D, 0.0D);
            }
        }

        if (state.defenseTicksRemaining == 0 || (state.defenseTicksRemaining < DEFENSE_DURATION_TICKS - 60 && player.getHealth() >= 18.0F)) {
            state.defenseTicksRemaining = 0;
            state.defenseCooldownTicks = DEFENSE_COOLDOWN_TICKS;
            state.dirtySync = true;
        }
    }

    public static boolean allowIncomingDamage(ServerPlayer player, DamageSource source, float amount) {
        if (source.is(DamageTypes.GENERIC_KILL)) {
            return true;
        }
        PlayerRingState state = getOrCreate(player.getUUID());
        if (!ModItems.hasAwakenedTenRings(player)) {
            return true;
        }

        if (source.is(DamageTypeTags.IS_FALL) && (state.godLeapFallGraceTicks > 0 || state.slot3WalkActive)) {
            return false;
        }

        // Trigger immediately if already below 6 hearts OR hit would drop below 6 hearts
        boolean triggerNow = state.defenseTicksRemaining <= 0
                && state.defenseCooldownTicks <= 0
                && (player.getHealth() < DEFENSE_THRESHOLD_HP || (player.getHealth() - amount) < DEFENSE_THRESHOLD_HP);

        if (triggerNow) {
            triggerDefenseDome(player, state);
            tickDefenseDome(player.level(), player, state);
        }

        if (state.defenseTicksRemaining > 0) {
            reflectTwoTimesDamage(player, source, amount);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.45F, 1.85F);
            return false; // Block ALL physical, magical, and mythical/modded attacks!
        }

        return true;
    }

    private static void reflectTwoTimesDamage(ServerPlayer defender, DamageSource incoming, float amount) {
        Entity attackerEntity = incoming.getEntity();
        if (attackerEntity == null) {
            attackerEntity = incoming.getDirectEntity();
        }
        if (!(attackerEntity instanceof LivingEntity attacker) || !attacker.isAlive() || attacker.getUUID().equals(defender.getUUID())) {
            return;
        }
        if (!REFLECT_GUARD.add(defender.getUUID())) {
            return;
        }
        try {
            float reflectedDamage = Math.max(2.0F, amount * 2.0F);
            ServerLevel level = defender.level();
            dealTruePiercingDamage(level, defender, attacker, reflectedDamage);

            // Repel attacker strongly backward
            Vec3 away = attacker.position().subtract(defender.position());
            double h = Math.max(0.1D, Math.hypot(away.x, away.z));
            attacker.setDeltaMovement((away.x / h) * 1.15D, 0.45D, (away.z / h) * 1.15D);
            attacker.hurtMarked = true;

            level.sendParticles(GLOW_DUST, attacker.getX(), attacker.getY() + attacker.getBbHeight() * 0.5D, attacker.getZ(),
                    16, 0.35D, 0.35D, 0.35D, 0.05D);
        } finally {
            REFLECT_GUARD.remove(defender.getUUID());
        }
    }

    // =========================================================================
    // ABILITY 2: RAPID VERTICAL LONG-RANGE THROW (1s RETURN PER RING)
    // =========================================================================

    public static void handleRemoteLeftClick(ServerPlayer player, int targetEntityId) {
        if (!ModItems.hasAwakenedTenRings(player) || !ModItems.isSelectingSlot1Rings(player)) {
            return;
        }
        PlayerRingState state = getOrCreate(player.getUUID());
        if (state.godDustTicksRemaining > 0 || state.rapidThrowDebounce > 0) {
            return;
        }
        if (getTotalAvailable(state) <= 0) {
            return;
        }

        Boolean fromRight = reserveSingleRing(state, state.nextThrowLeft);
        if (fromRight == null) {
            return;
        }
        state.nextThrowLeft = !state.nextThrowLeft;
        state.rapidThrowDebounce = 2; // Rapid-fire up to all 10 back-to-back!
        state.stanceTicksRemaining = STANCE_PUNCH_TICKS;
        state.stanceLeftHand = !fromRight;
        state.dirtySync = true;
        player.swing(fromRight ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, true);

        ServerLevel level = player.level();
        Entity target = targetEntityId >= 0 ? level.getEntity(targetEntityId) : findLookTarget(player, 36.0D, 0.85D);
        int resolvedId = (target instanceof LivingEntity && target.isAlive()) ? target.getId() : -1;

        Vec3 look = player.getLookAngle().normalize();
        Vec3 launchOrigin = player.getEyePosition()
                .add(look.scale(0.85D))
                .add(0.0D, -0.18D, 0.0D);
        Vec3 dir = (target instanceof LivingEntity living && living.isAlive())
                ? living.getBoundingBox().getCenter().subtract(launchOrigin).normalize()
                : look;

        LaunchedRingEntity ring = new LaunchedRingEntity(level, player, LaunchedRingEntity.MODE_ATTACK, resolvedId, fromRight);
        ring.configureLaunch(launchOrigin, dir.scale(2.55D), player.getYRot());
        level.addFreshEntity(ring);

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.85F, 1.45F);
    }

    public static void onLaunchedRingHit(ServerLevel level, LaunchedRingEntity ring, ServerPlayer owner, LivingEntity target) {
        if (!target.isAlive() || target.getUUID().equals(owner.getUUID())) {
            return;
        }
        dealTruePiercingDamage(level, owner, target, LONG_RANGE_TRUE_DAMAGE);
        Vec3 push = ring.getDeltaMovement().normalize();
        target.setDeltaMovement(target.getDeltaMovement().add(push.x * 0.45D, 0.22D, push.z * 0.45D));
        target.hurtMarked = true;

        level.playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.ANVIL_HIT, SoundSource.PLAYERS, 0.90F, 1.65F);
        level.sendParticles(GLOW_DUST, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                16, 0.35D, 0.35D, 0.35D, 0.04D);
    }

    // =========================================================================
    // ABILITY 3 (ALTERNATING PUNCH <=3m, +1/RING = 5 DMG, SWORD SPEED) + DENSITY VI
    // =========================================================================

    public static boolean handleServerMeleeAttack(ServerPlayer player, Entity targetEntity) {
        if (!ModItems.hasAwakenedTenRings(player) || !ModItems.isSelectingSlot1Rings(player)) {
            return false;
        }
        if (!(targetEntity instanceof LivingEntity target) || !target.isAlive()) {
            return false;
        }
        PlayerRingState state = getOrCreate(player.getUUID());
        if (state.godDustTicksRemaining > 0) {
            return true;
        }

        // Exact 3-block close-range reach check to nearest point on target hitbox
        double distSq = target.getBoundingBox().distanceToSqr(player.getEyePosition());
        if (distSq > 3.35D * 3.35D) {
            return false;
        }

        float strengthScale = player.getAttackStrengthScale(0.5F);
        player.resetAttackStrengthTicker();

        // Alternate Right -> Left hand punches!
        boolean leftPunch = state.nextPunchLeft;
        state.nextPunchLeft = !state.nextPunchLeft;
        state.stanceTicksRemaining = 10;
        state.stanceLeftHand = leftPunch;
        state.dirtySync = true;
        int handRings = leftPunch ? getLeftAvailable(state) : getRightAvailable(state);

        // +1 damage per ring on that hand -> 5.0F on full 5-ring hand, scaled cleanly by sword cooldown!
        float cooldownFactor = 0.20F + 0.80F * (strengthScale * strengthScale);
        float basePunchDamage = Math.max(1.0F, (float) handRings) * cooldownFactor;
        float totalDamage = basePunchDamage;
        boolean maceSmash = false;

        if (isGodModeActive(state) && MaceItem.canSmashAttack(player)) {
            maceSmash = true;
            float fall = (float) player.fallDistance;
            float vanillaMaceFall = fall <= 3.0F ? 4.0F * fall
                    : (fall <= 8.0F ? 12.0F + 2.0F * (fall - 3.0F) : 22.0F + (fall - 8.0F));
            totalDamage += vanillaMaceFall + (DENSITY_VI_BONUS_PER_BLOCK * fall);
            player.fallDistance = 0.0D;
            state.godLeapFallGraceTicks = 25;
        }

        ServerLevel level = player.level();
        DamageSource punchSource = level.damageSources().playerAttack(player);
        target.hurtServer(level, punchSource, totalDamage);

        Vec3 forward = target.position().subtract(player.position());
        double horiz = Math.hypot(forward.x, forward.z);
        if (horiz > 1.0E-4D) {
            double kb = (strengthScale > 0.85F ? 0.55D : 0.28D);
            target.setDeltaMovement(target.getDeltaMovement().add((forward.x / horiz) * kb, 0.24D, (forward.z / horiz) * kb));
            target.hurtMarked = true;
        }

        level.sendParticles(GLOW_DUST, target.getX(), target.getY() + target.getBbHeight() * 0.55D, target.getZ(),
                maceSmash ? 30 : 8, 0.35D, 0.35D, 0.35D, 0.04D);

        if (maceSmash) {
            level.playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.3F, 0.95F);
            ModNetworking.broadcastAround(level, target.position(), 40.0D,
                    new ImpactShakePayload(target.getX(), target.getY(), target.getZ(), 1.6F, 12));
            Vec3 currentVel = player.getDeltaMovement();
            player.setDeltaMovement(currentVel.x, Math.max(0.55D, -currentVel.y * 0.55D), currentVel.z);
            player.hurtMarked = true;
        } else {
            // Pure heavy fist punch thud (NO sword slash / sweep sound!)
            level.playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.0F, leftPunch ? 0.92F : 1.02F);
            level.playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.PLAYER_ATTACK_WEAK, SoundSource.PLAYERS, 0.75F, 0.68F);
        }

        player.swing(leftPunch ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, true);
        return true;
    }

    // =========================================================================
    // SLOT ACTIONS: SLOT 3 SKY-WALK, SLOT 4 R-CLICK SWING & L-CLICK PULL TETHER
    // =========================================================================

    public static void handleSlotAction(ServerPlayer player, int action, int targetEntityId) {
        if (!ModItems.hasAwakenedTenRings(player)) {
            return;
        }
        PlayerRingState state = getOrCreate(player.getUUID());
        ServerLevel level = player.level();

        if (action == SlotActionPayload.ACTION_SLOT3_AIR_STEP) {
            handleSlot3RightClick(level, player, state);
        } else if (action == SlotActionPayload.ACTION_SLOT4_LEFT_TETHER) {
            handleSlot4LeftClick(level, player, state);
        } else if (action == SlotActionPayload.ACTION_SLOT4_RIGHT_TETHER) {
            handleSlot4RightClick(level, player, state);
        }
    }

    // --- SLOT 3: Air-Walking Platform (>= 5 empty blocks below, Base & God Mode) ---

    private static void handleSlot3RightClick(ServerLevel level, ServerPlayer player, PlayerRingState state) {
        if (player.getInventory().getSelectedSlot() != 2) {
            return;
        }
        if (state.defenseTicksRemaining > 0 || state.godDustTicksRemaining > 0) {
            return;
        }
        if (!hasFiveBlocksEmptyBelow(level, player)) {
            player.sendSystemMessage(Component.literal("§c[Slot 3 Air-Walk] §7Needs ≥5 blocks of empty air below!"), true);
            return;
        }
        if (spawnPlatformRingAtFeet(level, player, state, player.getY() - 0.24D)) {
            state.slot3WalkActive = true;
            Vec3 vel = player.getDeltaMovement();
            if (vel.y < 0.0D) {
                player.setDeltaMovement(vel.x, 0.0D, vel.z);
                player.fallDistance = 0.0D;
                player.hurtMarked = true;
            }
            state.dirtySync = true;
        }
    }

    private static boolean spawnPlatformRingAtFeet(ServerLevel level, ServerPlayer player, PlayerRingState state, double yPos) {
        Boolean fromRight = reserveSingleRing(state, state.nextThrowLeft);
        if (fromRight == null) {
            return false;
        }
        state.nextThrowLeft = !state.nextThrowLeft;
        PlatformRingEntity platform = new PlatformRingEntity(level, player, new Vec3(player.getX(), yPos, player.getZ()), fromRight);
        level.addFreshEntity(platform);
        state.dirtySync = true;
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.45F, 1.55F);
        return true;
    }

    private static void tickSlot3SkyWalk(ServerLevel level, ServerPlayer player, PlayerRingState state) {
        int slot = player.getInventory().getSelectedSlot();
        if (slot == 0) {
            // Switching back to Slot 1 immediately recalls all active platform rings!
            state.slot3WalkActive = false;
            recallAllPlatformRings(level, player);
            return;
        }
        if (!state.slot3WalkActive || slot != 2) {
            return;
        }

        AABB search = player.getBoundingBox().inflate(6.0D, 4.0D, 6.0D);
        List<PlatformRingEntity> activePlatforms = level.getEntitiesOfClass(PlatformRingEntity.class, search,
                p -> !p.isReturning() && player.getUUID().equals(p.getOwnerUuid()));

        boolean standingOnAny = false;
        PlatformRingEntity closest = null;
        double closestHorizSq = Double.MAX_VALUE;
        for (PlatformRingEntity p : activePlatforms) {
            if (p.isOwnerStandingOn(player)) {
                standingOnAny = true;
            }
            double dx = p.getX() - player.getX();
            double dz = p.getZ() - player.getZ();
            double hSq = dx * dx + dz * dz;
            if (hSq < closestHorizSq) {
                closestHorizSq = hSq;
                closest = p;
            }
        }

        // Walking forward while standing on or off platform rings in mid-air -> spawn next ring seamlessly ahead!
        if (!standingOnAny && player.onGround()) {
            state.slot3WalkActive = false;
            return;
        }

        boolean canPlaceAhead = standingOnAny ? (closestHorizSq > 0.62D * 0.62D) : hasFiveBlocksEmptyBelow(level, player);
        if (canPlaceAhead && getTotalAvailable(state) >= 1) {
            Vec3 horzVel = new Vec3(player.getDeltaMovement().x, 0.0D, player.getDeltaMovement().z);
            Vec3 ahead = horzVel.lengthSqr() > 1.0E-4D ? horzVel.normalize().scale(0.45D) : Vec3.ZERO;
            double spawnY;
            if (closest != null && player.getY() <= closest.getY() + 0.55D && player.getY() >= closest.getY() - 0.1D) {
                spawnY = closest.getY(); // Smooth level path while walking horizontally
            } else {
                spawnY = player.getY() - 0.24D; // Supports 1-block jump step-up cleanly!
            }
            Boolean fromRight = reserveSingleRing(state, state.nextThrowLeft);
            if (fromRight != null) {
                state.nextThrowLeft = !state.nextThrowLeft;
                PlatformRingEntity platform = new PlatformRingEntity(
                        level, player, new Vec3(player.getX() + ahead.x, spawnY, player.getZ() + ahead.z), fromRight);
                level.addFreshEntity(platform);
                state.dirtySync = true;
            }
        }
    }

    public static boolean shouldRecallPlatforms(ServerPlayer player) {
        return player.getInventory().getSelectedSlot() == 0;
    }

    public static void onPlatformRingReturned(ServerPlayer owner, boolean fromRight) {
        PlayerRingState state = getOrCreate(owner.getUUID());
        releaseSingleRing(state, fromRight);
        state.dirtySync = true;
    }

    private static void recallAllPlatformRings(ServerLevel level, ServerPlayer player) {
        AABB wide = player.getBoundingBox().inflate(48.0D);
        for (PlatformRingEntity p : level.getEntitiesOfClass(PlatformRingEntity.class, wide,
                ent -> player.getUUID().equals(ent.getOwnerUuid()) && !ent.isReturning())) {
            p.forceRecall();
        }
    }

    private static boolean hasFiveBlocksEmptyBelow(ServerLevel level, ServerPlayer player) {
        BlockPos start = BlockPos.containing(player.getX(), player.getY() - 0.25D, player.getZ());
        for (int dy = 0; dy < 5; dy++) {
            BlockPos check = start.below(dy);
            BlockState bs = level.getBlockState(check);
            if (!bs.getCollisionShape(level, check).isEmpty() || !bs.getFluidState().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    // --- SLOT 4: R-Click Ring Bridge & Pull-Pendulum + L-Click Free-Will Entity Pull (<=50m) ---

    private static void handleSlot4RightClick(ServerLevel level, ServerPlayer player, PlayerRingState state) {
        if (player.getInventory().getSelectedSlot() != 3) {
            return;
        }
        // 2nd Right-Click while shooting/attached: pull rings & launch player in Spider-Man pendulum arc
        if (state.grapplePhase == GrapplePhysics.PHASE_SHOOT || state.grapplePhase == GrapplePhysics.PHASE_ATTACH) {
            if (state.grappleTargetEntityId >= 0) {
                Entity ent = level.getEntity(state.grappleTargetEntityId);
                if (ent != null && ent.isAlive()) {
                    state.grappleAnchorPos = ent.getBoundingBox().getCenter();
                }
            }
            Vec3 toAnchor = state.grappleAnchorPos.subtract(player.getEyePosition());
            state.grapplePullDir = toAnchor.lengthSqr() > 1.0E-4D ? toAnchor.normalize() : player.getLookAngle().normalize();
            state.grapplePhase = GrapplePhysics.PHASE_PULL;
            state.grappleAgeTicks = 0;
            state.grappleDurationTicks = 45;
            player.fallDistance = 0.0D;
            state.godLeapFallGraceTicks = 80;
            GrapplePhysics.applyRightPullPendulum(player, state.grappleAnchorPos, true, false);
            player.hurtMarked = true;
            player.swing(InteractionHand.MAIN_HAND, true);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 0.75F, 1.35F);
            syncGrapple(player, state);
            return;
        }
        // 3rd Right-Click mid-swing: release early & recall rings while keeping swing momentum
        if (state.grapplePhase == GrapplePhysics.PHASE_PULL) {
            startGrappleReturn(level, player, state);
            return;
        }
        if (state.grapplePhase == GrapplePhysics.PHASE_RETURN) {
            finishGrappleReturn(level, player, state, false);
        }

        int avail = getTotalAvailable(state);
        if (avail <= 0) {
            player.sendSystemMessage(Component.literal("§c[Slot 4] §7No rings available in hand!"), true);
            return;
        }

        double maxDist = avail * GRAPPLE_BLOCKS_PER_RING;
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        BlockHitResult blockHit = level.clip(new ClipContext(
                eye, eye.add(look.scale(maxDist)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double bDistSq = blockHit.getType() != HitResult.Type.MISS ? eye.distanceToSqr(blockHit.getLocation()) : maxDist * maxDist;
        double capDist = Math.sqrt(bDistSq);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                level, player, eye, eye.add(look.scale(capDist)),
                player.getBoundingBox().expandTowards(look.scale(capDist)).inflate(1.1D),
                e -> e.isAlive() && !e.isSpectator() && !e.getUUID().equals(player.getUUID())
                        && !(e instanceof LaunchedRingEntity) && !(e instanceof PlatformRingEntity),
                0.75F
        );

        Vec3 hitPos = null;
        int hitEntityId = -1;
        double eDistSq = entityHit != null ? eye.distanceToSqr(entityHit.getLocation()) : Double.MAX_VALUE;
        if (entityHit != null && eDistSq <= bDistSq + 0.5D) {
            hitEntityId = entityHit.getEntity().getId();
            hitPos = entityHit.getEntity().getBoundingBox().getCenter();
        } else if (blockHit.getType() != HitResult.Type.MISS) {
            hitPos = blockHit.getLocation();
        }

        if (hitPos == null) {
            player.sendSystemMessage(Component.literal(String.format("§7[Slot 4] Out of range (max %.0fm with %d rings)", maxDist, avail)), true);
            return;
        }

        double hitDist = Math.sqrt(Math.min(eDistSq, bDistSq));
        int ringsNeeded = Mth.clamp((int) Math.ceil(hitDist / GRAPPLE_BLOCKS_PER_RING), 1, avail);
        int[] rl = new int[2];
        if (!reserveCount(state, ringsNeeded, rl)) {
            return;
        }

        state.grapplePhase = GrapplePhysics.PHASE_SHOOT;
        state.grappleAgeTicks = 0;
        state.grappleDurationTicks = Mth.clamp((int) Math.round(hitDist * 0.24D), 2, 12);
        state.grappleRightUsed = rl[0];
        state.grappleLeftUsed = rl[1];
        state.grappleTargetEntityId = hitEntityId;
        state.grappleAnchorPos = hitPos;
        state.dirtySync = true;
        player.swing(InteractionHand.MAIN_HAND, true);

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.85F, 1.50F);
        syncGrapple(player, state);
    }

    private static void handleSlot4LeftClick(ServerLevel level, ServerPlayer player, PlayerRingState state) {
        if (player.getInventory().getSelectedSlot() != 3) {
            return;
        }
        // 2nd Left-Click: forcefully pull tagged entity toward player and recall the 1 ring
        if (state.leftTagEntityId >= 0) {
            Entity target = level.getEntity(state.leftTagEntityId);
            if (target != null && target.isAlive() && player.distanceToSqr(target) <= 50.0D * 50.0D) {
                Vec3 toPlayer = player.getEyePosition().subtract(target.getBoundingBox().getCenter());
                double dist = Math.max(0.1D, toPlayer.length());
                double force = Mth.clamp(1.25D + dist * 0.06D, 1.25D, 3.60D);
                double lift = Mth.clamp(0.35D + dist * 0.012D, 0.35D, 0.85D);
                target.setDeltaMovement(
                        (toPlayer.x / dist) * force,
                        Math.max(target.getDeltaMovement().y, lift),
                        (toPlayer.z / dist) * force
                );
                target.hurtMarked = true;
            }
            clearLeftTag(player, state, true);
            player.swing(InteractionHand.MAIN_HAND, true);
            return;
        }

        // 1st Left-Click: attach 1 ring to aimed entity (free movement up to 50 blocks)
        if (getTotalAvailable(state) <= 0) {
            player.sendSystemMessage(Component.literal("§c[Slot 4] §7No rings available in hand!"), true);
            return;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        double maxRange = 50.0D;
        BlockHitResult wallClip = level.clip(new ClipContext(
                eye, eye.add(look.scale(maxRange)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double capDist = wallClip.getType() != HitResult.Type.MISS ? eye.distanceTo(wallClip.getLocation()) : maxRange;
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
                level, player, eye, eye.add(look.scale(capDist)),
                player.getBoundingBox().expandTowards(look.scale(capDist)).inflate(1.2D),
                e -> e.isAlive() && !e.isSpectator() && !e.getUUID().equals(player.getUUID())
                        && !(e instanceof LaunchedRingEntity) && !(e instanceof PlatformRingEntity),
                0.90F
        );
        if (hit == null) {
            player.sendSystemMessage(Component.literal("§7[Slot 4] No entity targeted within 50m!"), true);
            return;
        }

        Boolean fromRight = reserveSingleRing(state, false);
        if (fromRight == null) {
            return;
        }
        state.leftTagEntityId = hit.getEntity().getId();
        state.leftTagFromRight = fromRight;
        state.dirtySync = true;
        player.swing(InteractionHand.MAIN_HAND, true);
        level.playSound(null, hit.getEntity().getX(), hit.getEntity().getY(), hit.getEntity().getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, 1.35F);
        syncGrapple(player, state);
    }

    private static void tickSlot4Tethers(ServerLevel level, ServerPlayer player, PlayerRingState state) {
        // Left-Click 1-ring entity tether: allows completely free movement until >50 blocks or dead
        if (state.leftTagEntityId >= 0) {
            Entity ent = level.getEntity(state.leftTagEntityId);
            if (ent == null || !ent.isAlive() || ent.isRemoved() || player.distanceToSqr(ent) > 50.0D * 50.0D) {
                clearLeftTag(player, state, true);
            }
        }

        if (state.grapplePhase == GrapplePhysics.PHASE_OFF) {
            return;
        }
        if (state.grapplePhase == GrapplePhysics.PHASE_RETURN) {
            state.grappleAgeTicks++;
            if (!player.isAlive() || state.grappleAgeTicks >= state.grappleDurationTicks) {
                finishGrappleReturn(level, player, state, player.isAlive());
            }
            return;
        }
        if (!player.isAlive()) {
            finishGrappleReturn(level, player, state, false);
            return;
        }
        if (player.getInventory().getSelectedSlot() != 3) {
            startGrappleReturn(level, player, state);
            return;
        }

        if (state.grappleTargetEntityId >= 0) {
            Entity ent = level.getEntity(state.grappleTargetEntityId);
            if (ent == null || !ent.isAlive() || ent.isRemoved()) {
                startGrappleReturn(level, player, state);
                return;
            }
            state.grappleAnchorPos = ent.getBoundingBox().getCenter();
        }

        double maxSpan = (state.grappleRightUsed + state.grappleLeftUsed) * GRAPPLE_BLOCKS_PER_RING + 18.0D;
        Vec3 toAnchor = state.grappleAnchorPos.subtract(player.getEyePosition());
        double dist = toAnchor.length();

        if (state.grapplePhase == GrapplePhysics.PHASE_SHOOT) {
            state.grappleAgeTicks++;
            if (dist > 64.0D) {
                startGrappleReturn(level, player, state);
                return;
            }
            if (state.grappleAgeTicks >= state.grappleDurationTicks) {
                state.grapplePhase = GrapplePhysics.PHASE_ATTACH;
                state.grappleAgeTicks = 0;
                state.grappleDurationTicks = 0;
                level.playSound(null, state.grappleAnchorPos.x, state.grappleAnchorPos.y, state.grappleAnchorPos.z,
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.70F, 1.45F);
                syncGrapple(player, state);
            }
            return;
        }

        if (state.grapplePhase == GrapplePhysics.PHASE_ATTACH) {
            if (dist > maxSpan) {
                startGrappleReturn(level, player, state);
            }
            return;
        }

        // PHASE_PULL: 2nd Right-Click active Spider-Man pendulum swing toward target
        state.grappleAgeTicks++;
        player.fallDistance = 0.0D;
        state.godLeapFallGraceTicks = 80;
        GrapplePhysics.applyRightPullPendulum(player, state.grappleAnchorPos, false, false);

        boolean arrived = dist <= 2.65D
                || state.grappleAgeTicks >= state.grappleDurationTicks
                || (dist < 5.5D && toAnchor.dot(state.grapplePullDir) < -0.25D);
        if (arrived) {
            startGrappleReturn(level, player, state);
        }
    }

    private static void clearLeftTag(ServerPlayer player, PlayerRingState state, boolean withSound) {
        if (state.leftTagEntityId < 0) {
            return;
        }
        releaseSingleRing(state, state.leftTagFromRight);
        state.leftTagEntityId = -1;
        state.dirtySync = true;
        syncGrapple(player, state);
        if (withSound) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.75F, 1.30F);
        }
    }

    private static void startGrappleReturn(ServerLevel level, ServerPlayer player, PlayerRingState state) {
        if (state.grapplePhase == GrapplePhysics.PHASE_OFF || state.grapplePhase == GrapplePhysics.PHASE_RETURN) {
            return;
        }
        state.grapplePhase = GrapplePhysics.PHASE_RETURN;
        state.grappleAgeTicks = 0;
        state.grappleDurationTicks = GrapplePhysics.RETURN_DURATION_TICKS;
        syncGrapple(player, state);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.65F, 1.45F);
    }

    private static void finishGrappleReturn(ServerLevel level, ServerPlayer player, PlayerRingState state, boolean withSound) {
        if (state.grapplePhase == GrapplePhysics.PHASE_OFF) {
            return;
        }
        state.rightDeployed = Math.max(0, state.rightDeployed - state.grappleRightUsed);
        state.leftDeployed = Math.max(0, state.leftDeployed - state.grappleLeftUsed);
        state.grapplePhase = GrapplePhysics.PHASE_OFF;
        state.grappleAgeTicks = 0;
        state.grappleDurationTicks = 0;
        state.grappleRightUsed = 0;
        state.grappleLeftUsed = 0;
        state.grappleTargetEntityId = -1;
        state.dirtySync = true;
        syncGrapple(player, state);
        if (withSound) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.45F, 1.75F);
        }
    }

    private static void syncGrapple(ServerPlayer player, PlayerRingState state) {
        ModNetworking.broadcastToTrackingAndSelf(player, new GrappleStatePayload(
                player.getUUID(),
                state.grapplePhase,
                state.grappleRightUsed + state.grappleLeftUsed,
                state.grappleTargetEntityId,
                state.grappleDurationTicks,
                state.grappleAnchorPos.x,
                state.grappleAnchorPos.y,
                state.grappleAnchorPos.z,
                state.leftTagEntityId
        ));
    }

    // =========================================================================
    // ABILITY 4: GOD MODE (L+R CLICK -> SLAM -> 10s SWIRL/AXIS -> 6m HALO)
    // =========================================================================

    public static void tryActivateGodMode(ServerPlayer player) {
        if (!ModItems.hasAwakenedTenRings(player) || !ModItems.isSelectingSlot1Rings(player)) {
            return;
        }
        PlayerRingState state = getOrCreate(player.getUUID());
        if (isGodModeActive(state)) {
            player.sendSystemMessage(Component.literal("§b[God Mode] §fAlready Active!"), true);
            return;
        }
        if (state.godCooldownTicks > 0) {
            int sec = (state.godCooldownTicks + 19) / 20;
            player.sendSystemMessage(Component.literal(String.format("§c[God Mode] §7Cooldown: %d:%02d remaining", sec / 60, sec % 60)), true);
            return;
        }

        state.slamTicksRemaining = SLAM_POSE_TICKS;
        state.godDustTicksRemaining = GOD_DUST_DURATION_TICKS;
        state.godActiveTicksRemaining = GOD_ACTIVE_DURATION_TICKS;
        state.dirtySync = true;

        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.2F, 0.65F);
        player.sendSystemMessage(Component.literal("§b[God Mode] §fAwakening Slam!"), true);
    }

    private static void executeGodSlamImpact(ServerLevel level, ServerPlayer player, PlayerRingState state) {
        Vec3 center = player.position();
        BlockPos origin = BlockPos.containing(center.x, center.y - 0.5D, center.z);

        int idx = 0;
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double distSq = dx * dx + dz * dz;
                if (distSq > 26.0D) continue;
                BlockPos targetPos = origin.offset(dx, 0, dz);
                if (level.getBlockState(targetPos).isAir() && !level.getBlockState(targetPos.below()).isAir()) {
                    targetPos = targetPos.below();
                }
                BlockState bs = level.getBlockState(targetPos);
                if (bs.isAir()) continue;

                int stage = distSq <= 6.0D ? 8 : (distSq <= 14.0D ? 6 : 4);
                int crackEntityId = 800000 + (player.getId() * 200) + (idx++);
                level.destroyBlockProgress(crackEntityId, targetPos, stage);
                state.activeCracks.add(new CrackEntry(targetPos.immutable(), crackEntityId, 90));

                if ((dx + dz) % 2 == 0) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, bs),
                            targetPos.getX() + 0.5D, targetPos.getY() + 1.05D, targetPos.getZ() + 0.5D,
                            4, 0.25D, 0.15D, 0.25D, 0.12D);
                }
            }
        }

        AABB impactBox = player.getBoundingBox().inflate(5.5D, 2.5D, 5.5D);
        for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, impactBox,
                e -> e.isAlive() && e != player && !e.isAlliedTo(player))) {
            mob.hurtServer(level, level.damageSources().playerAttack(player), 14.0F);
            Vec3 away = mob.position().subtract(center);
            double horiz = Math.max(0.1D, Math.hypot(away.x, away.z));
            mob.setDeltaMovement(away.x / horiz * 1.15D, 0.65D, away.z / horiz * 1.15D);
            mob.hurtMarked = true;
        }

        level.playSound(null, center.x, center.y, center.z,
                SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.5F, 0.65F);
        ModNetworking.broadcastAround(level, center, 44.0D,
                new ImpactShakePayload(center.x, center.y, center.z, 1.9F, 22));
    }

    private static void tickGodDustPhase(ServerLevel level, ServerPlayer player, PlayerRingState state) {
        state.godDustTicksRemaining--;

        double px = player.getX();
        double py = player.getY() + 1.0D;
        double pz = player.getZ();

        for (int i = 0; i < 14; i++) {
            double ang = level.getRandom().nextDouble() * Math.PI * 2.0D;
            double r = level.getRandom().nextDouble() * 1.95D;
            double ox = Math.cos(ang) * r;
            double oz = Math.sin(ang) * r;
            double oy = (level.getRandom().nextDouble() - 0.45D) * 2.1D;
            level.sendParticles(DARK_DUST, px + ox, py + oy, pz + oz, 1, 0.18D, 0.12D, 0.18D, 0.01D);
        }
        if (player.tickCount % 2 == 0) {
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, px, py - 0.3D, pz, 4, 0.75D, 0.55D, 0.75D, 0.01D);
            level.sendParticles(GLOW_DUST, px, py, pz, 4, 1.25D, 0.9D, 1.25D, 0.02D);
        }

        if (state.godDustTicksRemaining == 0) {
            level.playSound(null, px, py, pz, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.3F, 1.15F);
            player.sendSystemMessage(Component.literal("§b[God Mode] §fVertical Ring Halo Formed — 6 Minutes Active!"), true);
            state.dirtySync = true;
        }
    }

    private static void tickCracks(ServerLevel level, PlayerRingState state) {
        Iterator<CrackEntry> it = state.activeCracks.iterator();
        while (it.hasNext()) {
            CrackEntry entry = it.next();
            entry.ttl--;
            if (entry.ttl <= 0) {
                level.destroyBlockProgress(entry.crackEntityId, entry.pos, -1);
                it.remove();
            }
        }
    }

    // =========================================================================
    // ABILITY 4C: SILENT SLOT-1 WIND-BURST LAUNCH
    // =========================================================================

    public static boolean tryTriggerSilentWindBurstLaunch(ServerPlayer player) {
        PlayerRingState state = getOrCreate(player.getUUID());
        if (!ModItems.hasAwakenedTenRings(player) || !ModItems.isSelectingSlot1Rings(player)) {
            return false;
        }
        if (!isGodModeActive(state) || state.godDustTicksRemaining > 0 || state.windBurstCooldownTicks > 0) {
            return false;
        }
        Boolean fromRight = reserveSingleRing(state, false);
        if (fromRight == null) {
            return false;
        }

        ServerLevel level = player.level();
        state.windBurstCooldownTicks = WIND_BURST_COOLDOWN_TICKS;
        state.godLeapFallGraceTicks = 120;
        state.dirtySync = true;
        player.getCooldowns().addCooldown(player.getMainHandItem(), WIND_BURST_COOLDOWN_TICKS);
        player.swing(InteractionHand.MAIN_HAND, true);

        Vec3 feet = player.position().add(0.0D, 0.35D, 0.0D);
        LaunchedRingEntity ring = new LaunchedRingEntity(level, player, LaunchedRingEntity.MODE_WIND_BURST, -1, fromRight);
        ring.configureLaunch(feet, new Vec3(0.0D, -1.55D, 0.0D), player.getYRot());
        level.addFreshEntity(ring);

        Vec3 lookHoriz = player.getLookAngle();
        double lh = Math.hypot(lookHoriz.x, lookHoriz.z);
        double vx = lh > 0.01D ? (lookHoriz.x / lh) * 0.42D : 0.0D;
        double vz = lh > 0.01D ? (lookHoriz.z / lh) * 0.42D : 0.0D;
        player.setDeltaMovement(vx, 1.32D, vz);
        player.fallDistance = 0.0D;
        player.hurtMarked = true;

        return true;
    }

    // =========================================================================
    // ABILITY 5: FINAL BARRAGE (CTRL IN GOD MODE -> 1000 HEARTS)
    // =========================================================================

    public static void tryTriggerFinalBarrage(ServerPlayer player, int targetEntityId) {
        if (!ModItems.hasAwakenedTenRings(player) || !ModItems.isSelectingSlot1Rings(player)) {
            return;
        }
        PlayerRingState state = getOrCreate(player.getUUID());
        if (!isGodModeActive(state) || state.godDustTicksRemaining > 0 || state.barrageCooldownTicks > 0) {
            return;
        }

        ServerLevel level = player.level();
        Entity target = targetEntityId >= 0 ? level.getEntity(targetEntityId) : findLookTarget(player, 52.0D, 1.25D);
        int resolvedId = (target instanceof LivingEntity && target.isAlive()) ? target.getId() : -1;

        state.barrageCooldownTicks = BARRAGE_COOLDOWN_TICKS;
        state.ringsOutBarrageTicks = 44;
        state.stanceTicksRemaining = STANCE_PUNCH_TICKS;
        state.stanceLeftHand = false;
        state.dirtySync = true;
        player.swing(InteractionHand.MAIN_HAND, true);

        Vec3 look = player.getLookAngle().normalize();
        Vec3 backStart = player.position().add(0.0D, 1.1D, 0.0D).subtract(look.scale(0.55D));
        Vec3 dir = (target instanceof LivingEntity living && living.isAlive())
                ? living.getBoundingBox().getCenter().subtract(backStart).normalize()
                : look;

        LaunchedRingEntity barrage = new LaunchedRingEntity(level, player, LaunchedRingEntity.MODE_FINAL_BARRAGE, resolvedId, true);
        barrage.configureLaunch(backStart, dir.scale(2.85D), player.getYRot());
        level.addFreshEntity(barrage);

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.4F, 0.72F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.1F, 0.55F);
        ModNetworking.broadcastAround(level, player.position(), 56.0D,
                new ImpactShakePayload(player.getX(), player.getY(), player.getZ(), 2.2F, 26));
    }

    public static void onFinalBarrageImpact(ServerLevel level, ServerPlayer owner, Vec3 pos, LivingEntity hitTarget) {
        level.playSound(null, pos.x, pos.y, pos.z,
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 2.2F, 0.50F);
        level.playSound(null, pos.x, pos.y, pos.z,
                SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 2.0F, 0.55F);
        ModNetworking.broadcastAround(level, pos, 64.0D,
                new ImpactShakePayload(pos.x, pos.y, pos.z, 3.0F, 32));
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y + 0.5D, pos.z, 3, 0.8D, 0.8D, 0.8D, 0.05D);
        level.sendParticles(BARRAGE_ENERGY, pos.x, pos.y + 0.6D, pos.z, 60, 1.8D, 1.8D, 1.8D, 0.08D);

        if (hitTarget == null || !hitTarget.isAlive() || hitTarget.getUUID().equals(owner.getUUID())) {
            return;
        }

        ModNetworking.broadcastAround(level, pos, 64.0D, new BarrageCagePayload(hitTarget.getId(), 30));

        ItemStack totStack = findHeldTotem(hitTarget);
        if (!totStack.isEmpty()) {
            totStack.shrink(1);
            hitTarget.setHealth(1.0F);
            hitTarget.removeAllEffects();
            hitTarget.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
            hitTarget.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
            hitTarget.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0));
            level.broadcastEntityEvent(hitTarget, (byte) 35);

            for (EquipmentSlot slot : ARMOR_SLOTS) {
                ItemStack armor = hitTarget.getItemBySlot(slot);
                if (!armor.isEmpty() && armor.isDamageableItem()) {
                    int maxDur = armor.getMaxDamage();
                    int keep = Math.max(1, Math.min(8, maxDur / 40));
                    int newDamage = Math.min(maxDur - 1, Math.max(armor.getDamageValue(), maxDur - keep));
                    armor.setDamageValue(newDamage);
                }
            }

            if (hitTarget instanceof ServerPlayer victim) {
                victim.sendSystemMessage(Component.literal("§c[Final Barrage] §fYour Totem shattered the 1000♥ blast — armor barely survived!"), true);
            }
            owner.sendSystemMessage(Component.literal("§b[Final Barrage] §eTarget popped Totem — armor reduced to sliver!"), true);
        } else {
            dealTruePiercingDamage(level, owner, hitTarget, FINAL_BARRAGE_DAMAGE);
        }

        Vec3 knock = hitTarget.position().subtract(owner.position());
        double kh = Math.max(0.2D, Math.hypot(knock.x, knock.z));
        hitTarget.setDeltaMovement((knock.x / kh) * 1.45D, 0.55D, (knock.z / kh) * 1.45D);
        hitTarget.hurtMarked = true;
    }

    private static ItemStack findHeldTotem(LivingEntity target) {
        ItemStack off = target.getOffhandItem();
        if (off.is(Items.TOTEM_OF_UNDYING)) return off;
        ItemStack main = target.getMainHandItem();
        if (main.is(Items.TOTEM_OF_UNDYING)) return main;
        return ItemStack.EMPTY;
    }

    public static void onRingReturned(ServerPlayer owner, int mode, boolean fromRight) {
        PlayerRingState state = getOrCreate(owner.getUUID());
        if (mode == LaunchedRingEntity.MODE_FINAL_BARRAGE) {
            state.ringsOutBarrageTicks = 0;
        } else {
            releaseSingleRing(state, fromRight);
        }
        state.dirtySync = true;
        if (mode != LaunchedRingEntity.MODE_WIND_BURST) {
            owner.level().playSound(null, owner.getX(), owner.getY(), owner.getZ(),
                    SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.65F, 1.38F);
        }
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private static void dealTruePiercingDamage(ServerLevel level, ServerPlayer attacker, LivingEntity target, float amount) {
        if (target instanceof ServerPlayer sp && (sp.isCreative() || sp.isSpectator())) {
            return;
        }
        Holder<DamageType> outOfWorldType = level.registryAccess()
                .lookupOrThrow(Registries.DAMAGE_TYPE)
                .getOrThrow(DamageTypes.FELL_OUT_OF_WORLD);
        DamageSource trueSource = new DamageSource(outOfWorldType, attacker, attacker);
        target.invulnerableTime = 0;
        if (!target.hurtServer(level, trueSource, amount) && target.getHealth() > 0.0F) {
            float remaining = Math.max(0.0F, target.getHealth() - amount);
            if (remaining <= 0.0F) {
                target.setHealth(0.0F);
                target.die(trueSource);
            } else {
                target.setHealth(remaining);
            }
        }
    }

    private static Entity findLookTarget(ServerPlayer player, double maxRange, double inflate) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(maxRange));
        AABB box = player.getBoundingBox().expandTowards(look.scale(maxRange)).inflate(1.5D);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
                player.level(),
                player,
                eye,
                end,
                box,
                e -> e instanceof LivingEntity && e.isAlive() && !e.getUUID().equals(player.getUUID()),
                (float) inflate
        );
        return hit != null ? hit.getEntity() : null;
    }

    private static void updateBossBar(ServerPlayer player, PlayerRingState state, boolean awakened) {
        boolean show = awakened && (state.defenseTicksRemaining > 0
                || state.godDustTicksRemaining > 0
                || state.godActiveTicksRemaining > 0
                || state.godCooldownTicks > 0);
        if (!show) {
            if (state.bossBarAdded) {
                state.bossBar.removePlayer(player);
                state.bossBarAdded = false;
            }
            return;
        }
        if (!state.bossBarAdded) {
            state.bossBar.addPlayer(player);
            state.bossBarAdded = true;
        }

        if (state.godDustTicksRemaining > 0) {
            int sec = (state.godDustTicksRemaining + 19) / 20;
            state.bossBar.setColor(BossEvent.BossBarColor.PURPLE);
            state.bossBar.setName(Component.literal(String.format("§bGod Mode Swirl (%ds)", sec)));
            state.bossBar.setProgress(Mth.clamp((float) state.godDustTicksRemaining / GOD_DUST_DURATION_TICKS, 0.0F, 1.0F));
        } else if (state.defenseTicksRemaining > 0) {
            int sec = (state.defenseTicksRemaining + 19) / 20;
            state.bossBar.setColor(BossEvent.BossBarColor.BLUE);
            state.bossBar.setName(Component.literal(String.format("§bTen Rings — 2× Reflect Defense Barrier (%ds)", sec)));
            state.bossBar.setProgress(Mth.clamp((float) state.defenseTicksRemaining / DEFENSE_DURATION_TICKS, 0.0F, 1.0F));
        } else if (state.godActiveTicksRemaining > 0) {
            int sec = (state.godActiveTicksRemaining + 19) / 20;
            state.bossBar.setColor(BossEvent.BossBarColor.BLUE);
            state.bossBar.setName(Component.literal(String.format("§bGod Mode Active (%d:%02d) §8| §eS1 Use: Leap §8| §eS3: Sky-Walk §8| §cCtrl: Barrage", sec / 60, sec % 60)));
            state.bossBar.setProgress(Mth.clamp((float) state.godActiveTicksRemaining / GOD_ACTIVE_DURATION_TICKS, 0.0F, 1.0F));
        } else {
            int sec = (state.godCooldownTicks + 19) / 20;
            state.bossBar.setColor(BossEvent.BossBarColor.WHITE);
            state.bossBar.setName(Component.literal(String.format("§7God Mode Cooldown (%d:%02d)", sec / 60, sec % 60)));
            state.bossBar.setProgress(1.0F - Mth.clamp((float) state.godCooldownTicks / GOD_COOLDOWN_TICKS, 0.0F, 1.0F));
        }
    }
}
