package com.pedin.shangchitenrings.ability;

import com.pedin.shangchitenrings.entity.LaunchedRingEntity;
import com.pedin.shangchitenrings.network.BarrageCagePayload;
import com.pedin.shangchitenrings.network.ImpactShakePayload;
import com.pedin.shangchitenrings.network.ModNetworking;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TenRingsStateManager {
    // Timing constants (20 ticks = 1 second)
    public static final int DEFENSE_THRESHOLD_HP = 12; // < 6 hearts = < 12.0 HP
    public static final int DEFENSE_DURATION_TICKS = 200; // 10 seconds
    public static final int DEFENSE_COOLDOWN_TICKS = 300; // 15s recharge after barrier ends

    public static final int SLAM_POSE_TICKS = 16; // 0.8s slam animation
    public static final int SLAM_IMPACT_TICK = 9; // Mid-slam block crack impact
    public static final int GOD_DUST_DURATION_TICKS = 200; // 10 seconds dust veil + random ring orbits
    public static final int GOD_ACTIVE_DURATION_TICKS = 7200; // 6 minutes empowered God Mode
    public static final int GOD_COOLDOWN_TICKS = 6000; // 5 minutes cooldown

    public static final int LONG_RANGE_COOLDOWN_TICKS = 18; // ~Axe attack cooldown interval
    public static final int WIND_BURST_COOLDOWN_TICKS = 14;
    public static final int BARRAGE_COOLDOWN_TICKS = 80; // 4s recharge after barrage returns
    public static final int STANCE_PUNCH_TICKS = 12;

    // Damage constants
    public static final float LONG_RANGE_TRUE_DAMAGE = 4.0F; // 2 hearts bypassing maxed armor & enchants
    public static final float CLOSE_PUNCH_DAMAGE = 11.0F; // Max all-enchantment Netherite Sword parity (Sharpness V)
    public static final float DENSITY_VI_BONUS_PER_BLOCK = 3.0F; // Density 6 = 0.5 * 6 * fallDistance
    public static final float FINAL_BARRAGE_DAMAGE = 2000.0F; // Up to 1000 hearts

    private static final DustParticleOptions DARK_DUST = new DustParticleOptions(0x282D36, 3.4F);
    private static final DustParticleOptions GLOW_DUST = new DustParticleOptions(0x3BE8FF, 1.55F);
    private static final DustParticleOptions BARRAGE_ENERGY = new DustParticleOptions(0x5CF2FF, 2.2F);
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private static final Map<UUID, PlayerRingState> STATES = new ConcurrentHashMap<>();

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
        int longRangeCooldownTicks = 0;
        int windBurstCooldownTicks = 0;
        int barrageCooldownTicks = 0;
        int godLeapFallGraceTicks = 0;

        int ringsOutAttack = 0;
        int ringsOutBarrageTicks = 0;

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

    // =========================================================================
    // TICK LOOP (PASSIVE CHECKS, ABILITY 1 AUTO-DEFENSE, ABILITY 4 PHASES, HUD)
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

        if (awakened && !state.wasAwakened) {
            player.sendSystemMessage(Component.literal("§b[Ten Rings] §f10/10 Rings Awakened — Full Mastery Unlocked!"), true);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.85F, 1.35F);
            state.dirtySync = true;
        } else if (!awakened && state.wasAwakened) {
            // Lost 5+5 slot pairing -> gracefully exit active modes
            state.defenseTicksRemaining = 0;
            state.godDustTicksRemaining = 0;
            state.godActiveTicksRemaining = 0;
            state.slamTicksRemaining = 0;
            state.dirtySync = true;
        }
        state.wasAwakened = awakened;

        // Tick active timers & cooldowns
        if (state.defenseCooldownTicks > 0) state.defenseCooldownTicks--;
        if (state.godCooldownTicks > 0) state.godCooldownTicks--;
        if (state.longRangeCooldownTicks > 0) state.longRangeCooldownTicks--;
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

        // Fall protection while airborne from silent Slot-1 ring leap or slam
        if (state.godLeapFallGraceTicks > 0) {
            state.godLeapFallGraceTicks--;
            if (player.onGround() && state.godLeapFallGraceTicks < 94) {
                state.godLeapFallGraceTicks = 0;
            }
        }

        // Tick surface block cracks
        tickCracks(level, state);

        if (awakened) {
            // Ability 1: Auto-Defense triggers whenever health drops below 6 hearts (< 12.0F HP)
            if (player.getHealth() < DEFENSE_THRESHOLD_HP
                    && state.defenseTicksRemaining <= 0
                    && state.defenseCooldownTicks <= 0
                    && state.godDustTicksRemaining <= 0
                    && player.isAlive()) {
                triggerDefenseDome(player, state);
            }

            // Tick Slam Pose -> Impact at tick 9
            if (state.slamTicksRemaining > 0) {
                state.slamTicksRemaining--;
                if (state.slamTicksRemaining == (SLAM_POSE_TICKS - SLAM_IMPACT_TICK)) {
                    executeGodSlamImpact(level, player, state);
                }
                state.dirtySync = true;
            }

            // Tick Ability 1: Defense Dome
            if (state.defenseTicksRemaining > 0) {
                tickDefenseDome(level, player, state);
            }

            // Tick Ability 4A: 10s Dark Dust Concealment + Random Orbiting Glowing Rings
            if (state.godDustTicksRemaining > 0) {
                tickGodDustPhase(level, player, state);
            } else if (state.godActiveTicksRemaining > 0) {
                // Ability 4B: Empowered God Mode (6 minutes)
                state.godActiveTicksRemaining--;
                if (state.godActiveTicksRemaining == 0) {
                    state.godCooldownTicks = GOD_COOLDOWN_TICKS; // 5-minute cooldown starts
                    player.sendSystemMessage(Component.literal("§3[God Mode] §7Empowered state faded — 5m cooldown started."), true);
                    state.dirtySync = true;
                }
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

        if (state.dirtySync || (player.tickCount % 20 == 0)) {
            syncPlayerState(player, state, awakened, visualMode);
            state.dirtySync = false;
        }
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
        int rightVisible = awakened ? Math.max(0, 5 - state.ringsOutAttack) : (ModItems.isTenRingsItem(player.getMainHandItem()) ? 5 : 0);
        int leftVisible = awakened ? 5 : (ModItems.isTenRingsItem(player.getOffhandItem()) ? 5 : 0);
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
                state.slamTicksRemaining,
                state.stanceTicksRemaining,
                isGodModeActive(state)
        );
        ModNetworking.broadcastToTrackingAndSelf(player, payload);
    }

    private static boolean isGodModeActive(PlayerRingState state) {
        return state.godDustTicksRemaining > 0 || state.godActiveTicksRemaining > 0;
    }

    // =========================================================================
    // ABILITY 1: AUTO-DEFENSE BARRIER (< 6 HEARTS)
    // =========================================================================

    private static void triggerDefenseDome(ServerPlayer player, PlayerRingState state) {
        state.defenseTicksRemaining = DEFENSE_DURATION_TICKS;
        state.dirtySync = true;
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 1.1F, 1.25F);
        player.sendSystemMessage(Component.literal("§b[Ten Rings] §fDefense Dome Activated — Invulnerable & Cleansing!"), true);
    }

    private static void tickDefenseDome(ServerLevel level, ServerPlayer player, PlayerRingState state) {
        state.defenseTicksRemaining--;

        // Cleanse ALL harmful potion effects (Darkness, Poison, Weakness, Wither, Slowness, etc.)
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

        // Fast regeneration healing
        if (player.tickCount % 10 == 0 || !player.hasEffect(MobEffects.REGENERATION)) {
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 45, 2, false, false, true));
        }

        // Repel nearby attackers & deflect hostile projectiles
        AABB repelBox = player.getBoundingBox().inflate(3.4D);
        for (Entity entity : level.getEntities(player, repelBox)) {
            if (entity instanceof LivingEntity living && living.isAlive() && !living.isAlliedTo(player)) {
                Vec3 push = living.position().subtract(player.position());
                double horiz = Math.hypot(push.x, push.z);
                if (horiz < 0.05D) {
                    push = new Vec3(0.4D, 0.2D, 0.4D);
                } else {
                    push = new Vec3(push.x / horiz, 0.25D, push.z / horiz);
                }
                living.setDeltaMovement(living.getDeltaMovement().add(push.scale(0.45D)));
                living.hurtMarked = true;
            } else if (entity instanceof Projectile proj && proj.getOwner() != player) {
                Vec3 push = proj.position().subtract(player.position()).normalize().scale(1.2D);
                proj.setDeltaMovement(push);
                proj.hurtMarked = true;
            }
        }

        // Dome cyan ambient particles
        if (player.tickCount % 2 == 0) {
            double t = player.tickCount * 0.25D;
            for (int i = 0; i < 6; i++) {
                double a = t + (Math.PI * 2.0D * i) / 6.0D;
                double px = player.getX() + Math.cos(a) * 1.55D;
                double pz = player.getZ() + Math.sin(a) * 1.55D;
                double py = player.getY() + 0.45D + 0.9D * Math.abs(Math.sin(t + i));
                level.sendParticles(GLOW_DUST, px, py, pz, 1, 0.04D, 0.04D, 0.04D, 0.0D);
            }
        }

        // End naturally when timer finishes OR healed well above 8.5 hearts after min 3s
        if (state.defenseTicksRemaining == 0 || (state.defenseTicksRemaining < DEFENSE_DURATION_TICKS - 60 && player.getHealth() >= 17.5F)) {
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
        boolean awakened = ModItems.hasAwakenedTenRings(player);
        if (!awakened) {
            return true;
        }

        // Immunity during God Mode leap fall
        if (source.is(DamageTypeTags.IS_FALL) && state.godLeapFallGraceTicks > 0) {
            return false;
        }

        // Auto-Defense blocks ALL incoming attacks (magic & physical) while active
        if (state.defenseTicksRemaining > 0) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35F, 1.85F);
            return false;
        }

        // Instant emergency intercept if a fatal/sub-6-heart hit just triggered right now
        if ((player.getHealth() - amount) < DEFENSE_THRESHOLD_HP
                && state.defenseCooldownTicks <= 0
                && state.godDustTicksRemaining <= 0) {
            triggerDefenseDome(player, state);
            tickDefenseDome(player.level(), player, state);
            return false;
        }

        return true;
    }

    // =========================================================================
    // ABILITY 2: LONG-RANGE RING LAUNCH (LEFT CLICK AIMING AT DISTANT ENTITY)
    // =========================================================================

    public static void handleRemoteLeftClick(ServerPlayer player, int targetEntityId) {
        if (!ModItems.hasAwakenedTenRings(player) || !ModItems.isSelectingSlot1Rings(player)) {
            return;
        }
        PlayerRingState state = getOrCreate(player.getUUID());
        if (state.godDustTicksRemaining > 0 || state.longRangeCooldownTicks > 0 || state.ringsOutAttack >= 5) {
            return;
        }

        ServerLevel level = player.level();
        Entity target = targetEntityId >= 0 ? level.getEntity(targetEntityId) : findLookTarget(player, 36.0D, 0.75D);
        if (!(target instanceof LivingEntity) || !target.isAlive()) {
            return;
        }

        // Apply Axe attack cooldown interval
        state.longRangeCooldownTicks = LONG_RANGE_COOLDOWN_TICKS;
        state.stanceTicksRemaining = STANCE_PUNCH_TICKS;
        state.ringsOutAttack++;
        state.dirtySync = true;
        player.getCooldowns().addCooldown(player.getMainHandItem(), LONG_RANGE_COOLDOWN_TICKS);
        player.swing(InteractionHand.MAIN_HAND, true);

        Vec3 look = player.getLookAngle().normalize();
        Vec3 launchOrigin = player.getEyePosition()
                .add(look.scale(0.85D))
                .add(0.0D, -0.18D, 0.0D);
        Vec3 dir = target.getBoundingBox().getCenter().subtract(launchOrigin).normalize();

        LaunchedRingEntity ring = new LaunchedRingEntity(level, player, LaunchedRingEntity.MODE_ATTACK, target.getId());
        ring.configureLaunch(launchOrigin, dir.scale(2.25D), player.getYRot());
        level.addFreshEntity(ring);

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.9F, 1.35F);
    }

    public static void onLaunchedRingHit(ServerLevel level, LaunchedRingEntity ring, ServerPlayer owner, LivingEntity target) {
        if (!target.isAlive() || target.getUUID().equals(owner.getUUID())) {
            return;
        }
        // Deals ~2 hearts true damage bypassing maxed out armor & Protection
        dealTruePiercingDamage(level, owner, target, LONG_RANGE_TRUE_DAMAGE);
        Vec3 push = ring.getDeltaMovement().normalize();
        target.setDeltaMovement(target.getDeltaMovement().add(push.x * 0.45D, 0.22D, push.z * 0.45D));
        target.hurtMarked = true;

        level.playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.ANVIL_HIT, SoundSource.PLAYERS, 0.95F, 1.65F);
        level.sendParticles(GLOW_DUST, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                18, 0.35D, 0.35D, 0.35D, 0.04D);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                14, 0.35D, 0.35D, 0.35D, 0.08D);
    }

    // =========================================================================
    // ABILITY 3 (CLOSE PUNCH) & ABILITY 4D (DENSITY VI MACE SMASH)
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
            return true; // Rings are spinning in dust dome
        }

        ServerLevel level = player.level();
        float totalDamage = CLOSE_PUNCH_DAMAGE; // Max enchanted Netherite Sword parity (11.0F = Sharpness V)
        boolean maceSmash = false;

        // Ability 4D: Density VI Mace Smash while falling in God Mode!
        if (isGodModeActive(state) && MaceItem.canSmashAttack(player)) {
            maceSmash = true;
            float fall = (float) player.fallDistance;
            float vanillaMaceFall = fall <= 3.0F ? 4.0F * fall
                    : (fall <= 8.0F ? 12.0F + 2.0F * (fall - 3.0F) : 22.0F + (fall - 8.0F));
            float densitySixBonus = DENSITY_VI_BONUS_PER_BLOCK * fall;
            totalDamage += vanillaMaceFall + densitySixBonus;
            player.fallDistance = 0.0D;
            state.godLeapFallGraceTicks = 25;
        }

        // Punch damage using Player Attack source (applies armor normally like a maxed sword/mace)
        DamageSource punchSource = level.damageSources().playerAttack(player);
        target.hurtServer(level, punchSource, totalDamage);

        // Max-Sword enchantment effects: Fire Aspect II (8s) + Knockback II
        target.igniteForSeconds(8.0F);
        Vec3 forward = target.position().subtract(player.position());
        double horiz = Math.hypot(forward.x, forward.z);
        if (horiz > 1.0E-4D) {
            target.setDeltaMovement(target.getDeltaMovement().add((forward.x / horiz) * 0.72D, 0.32D, (forward.z / horiz) * 0.72D));
            target.hurtMarked = true;
        }

        // Sweeping Edge splash punch damage
        AABB sweepBox = target.getBoundingBox().inflate(1.6D, 0.5D, 1.6D);
        for (LivingEntity nearby : level.getEntitiesOfClass(LivingEntity.class, sweepBox,
                e -> e.isAlive() && e != target && e != player && !e.isAlliedTo(player))) {
            nearby.hurtServer(level, punchSource, maceSmash ? totalDamage * 0.45F : 6.0F);
        }

        level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY() + target.getBbHeight() * 0.55D, target.getZ(),
                1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(GLOW_DUST, target.getX(), target.getY() + target.getBbHeight() * 0.55D, target.getZ(),
                maceSmash ? 32 : 10, 0.45D, 0.35D, 0.45D, 0.05D);

        if (maceSmash) {
            level.playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.3F, 0.95F);
            ModNetworking.broadcastAround(level, target.position(), 40.0D,
                    new ImpactShakePayload(target.getX(), target.getY(), target.getZ(), 1.6F, 12));
            // Bounce attacker cleanly just like vanilla Mace smash!
            Vec3 currentVel = player.getDeltaMovement();
            player.setDeltaMovement(currentVel.x, Math.max(0.55D, -currentVel.y * 0.55D), currentVel.z);
            player.hurtMarked = true;
        } else {
            level.playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 0.9F, 1.15F);
        }

        player.swing(InteractionHand.MAIN_HAND, true);
        return true;
    }

    // =========================================================================
    // ABILITY 4: GOD MODE (L+R CLICK -> GROUND SLAM -> 10s DUST -> 6m HALO)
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
        player.sendSystemMessage(Component.literal("§b[God Mode] §fAwakening Slam... Concealing in Dust (10s)!"), true);
    }

    private static void executeGodSlamImpact(ServerLevel level, ServerPlayer player, PlayerRingState state) {
        Vec3 center = player.position();
        BlockPos origin = BlockPos.containing(center.x, center.y - 0.5D, center.z);

        // Ground-cracking visuals across radius 5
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

        // Knockback & slam damage around player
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

        // Thick 10s dark dust veil hiding the player while bright cyan rings remain visible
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
    // ABILITY 4C: SILENT SLOT-1 TOTEM WIND-BURST LAUNCH (NO SOUND/GUST VFX)
    // =========================================================================

    public static boolean tryTriggerSilentWindBurstLaunch(ServerPlayer player) {
        PlayerRingState state = getOrCreate(player.getUUID());
        if (!ModItems.hasAwakenedTenRings(player) || !ModItems.isSelectingSlot1Rings(player)) {
            return false;
        }
        if (!isGodModeActive(state) || state.godDustTicksRemaining > 0 || state.windBurstCooldownTicks > 0) {
            return false;
        }

        ServerLevel level = player.level();
        state.windBurstCooldownTicks = WIND_BURST_COOLDOWN_TICKS;
        state.godLeapFallGraceTicks = 120; // Protect from fall damage during aerial leap
        state.ringsOutAttack++;
        state.dirtySync = true;
        player.getCooldowns().addCooldown(player.getMainHandItem(), WIND_BURST_COOLDOWN_TICKS);
        player.swing(InteractionHand.MAIN_HAND, true);

        // Spawn 1 ring shooting straight downward beneath player's feet, zero wind charge sound/particles
        Vec3 feet = player.position().add(0.0D, 0.35D, 0.0D);
        LaunchedRingEntity ring = new LaunchedRingEntity(level, player, LaunchedRingEntity.MODE_WIND_BURST, -1);
        ring.configureLaunch(feet, new Vec3(0.0D, -1.55D, 0.0D), player.getYRot());
        level.addFreshEntity(ring);

        // Apply crisp silent vertical wind-burst launch velocity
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
    // ABILITY 5: FINAL BARRAGE (CTRL IN GOD MODE -> UP TO 1000 HEARTS / 2000 HP)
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
        state.ringsOutBarrageTicks = 44; // Remove rear halo temporarily while all 10 rings shoot forward!
        state.stanceTicksRemaining = STANCE_PUNCH_TICKS;
        state.dirtySync = true;
        player.swing(InteractionHand.MAIN_HAND, true);

        Vec3 look = player.getLookAngle().normalize();
        Vec3 backStart = player.position().add(0.0D, 1.1D, 0.0D).subtract(look.scale(0.55D));
        Vec3 dir = (target instanceof LivingEntity living && living.isAlive())
                ? living.getBoundingBox().getCenter().subtract(backStart).normalize()
                : look;

        LaunchedRingEntity barrage = new LaunchedRingEntity(level, player, LaunchedRingEntity.MODE_FINAL_BARRAGE, resolvedId);
        barrage.configureLaunch(backStart, dir.scale(2.85D), player.getYRot());
        level.addFreshEntity(barrage);

        // Earthquake + Sonic launch tremor
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.4F, 0.72F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.1F, 0.55F);
        ModNetworking.broadcastAround(level, player.position(), 56.0D,
                new ImpactShakePayload(player.getX(), player.getY(), player.getZ(), 2.2F, 26));
    }

    public static void onFinalBarrageImpact(ServerLevel level, ServerPlayer owner, Vec3 pos, LivingEntity hitTarget) {
        // Massive earthquake detonation + tremor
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

        // Sync 10-ring constricting cage around struck entity on all nearby clients!
        ModNetworking.broadcastAround(level, pos, 64.0D, new BarrageCagePayload(hitTarget.getId(), 30));

        // Exact Totem + Barely-Survive Armor handling
        ItemStack totStack = findHeldTotem(hitTarget);
        if (!totStack.isEmpty()) {
            // Target holds a Totem of Undying -> pop Totem cleanly AND crush armor down to barely surviving!
            totStack.shrink(1);
            hitTarget.setHealth(1.0F);
            hitTarget.removeAllEffects();
            hitTarget.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
            hitTarget.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
            hitTarget.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0));
            level.broadcastEntityEvent(hitTarget, (byte) 35); // Vanilla Totem animation & sound!

            for (EquipmentSlot slot : ARMOR_SLOTS) {
                ItemStack armor = hitTarget.getItemBySlot(slot);
                if (!armor.isEmpty() && armor.isDamageableItem()) {
                    int maxDur = armor.getMaxDamage();
                    int keep = Math.max(1, Math.min(8, maxDur / 40)); // ~2% remaining durability
                    int newDamage = Math.min(maxDur - 1, Math.max(armor.getDamageValue(), maxDur - keep));
                    armor.setDamageValue(newDamage);
                }
            }

            if (hitTarget instanceof ServerPlayer victim) {
                victim.sendSystemMessage(Component.literal("§c[Final Barrage] §fYour Totem shattered the 1000♥ blast — armor barely survived!"), true);
            }
            owner.sendSystemMessage(Component.literal("§b[Final Barrage] §eTarget popped Totem — armor reduced to sliver!"), true);
        } else {
            // Up to 1000 hearts (2000.0F) piercing damage bypassing armor & enchants!
            dealTruePiercingDamage(level, owner, hitTarget, FINAL_BARRAGE_DAMAGE);
        }

        Vec3 knock = hitTarget.position().subtract(owner.position());
        double kh = Math.max(0.2D, Math.hypot(knock.x, knock.z));
        hitTarget.setDeltaMovement((knock.x / kh) * 1.45D, 0.55D, (knock.z / kh) * 1.45D);
        hitTarget.hurtMarked = true;
    }

    private static ItemStack findHeldTotem(LivingEntity target) {
        ItemStack off = target.getOffhandItem();
        if (off.is(Items.TOTEM_OF_UNDYING)) {
            return off;
        }
        ItemStack main = target.getMainHandItem();
        if (main.is(Items.TOTEM_OF_UNDYING)) {
            return main;
        }
        return ItemStack.EMPTY;
    }

    public static void onRingReturned(ServerPlayer owner, int mode) {
        PlayerRingState state = getOrCreate(owner.getUUID());
        if (mode == LaunchedRingEntity.MODE_FINAL_BARRAGE) {
            state.ringsOutBarrageTicks = 0;
        } else if (state.ringsOutAttack > 0) {
            state.ringsOutAttack--;
        }
        state.dirtySync = true;
        if (mode != LaunchedRingEntity.MODE_WIND_BURST) {
            owner.level().playSound(null, owner.getX(), owner.getY(), owner.getZ(),
                    SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.7F, 1.35F);
        }
    }

    // =========================================================================
    // HELPERS: ARMOR-PIERCING DAMAGE, RAYCAST & BOSSBAR HUD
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
            state.bossBar.setName(Component.literal(String.format("§bTen Rings — Dust Awakening (%ds)", sec)));
            state.bossBar.setProgress(Mth.clamp((float) state.godDustTicksRemaining / GOD_DUST_DURATION_TICKS, 0.0F, 1.0F));
        } else if (state.defenseTicksRemaining > 0) {
            int sec = (state.defenseTicksRemaining + 19) / 20;
            state.bossBar.setColor(BossEvent.BossBarColor.BLUE);
            state.bossBar.setName(Component.literal(String.format("§bTen Rings — Defense Barrier (%ds)", sec)));
            state.bossBar.setProgress(Mth.clamp((float) state.defenseTicksRemaining / DEFENSE_DURATION_TICKS, 0.0F, 1.0F));
        } else if (state.godActiveTicksRemaining > 0) {
            int sec = (state.godActiveTicksRemaining + 19) / 20;
            state.bossBar.setColor(BossEvent.BossBarColor.BLUE);
            state.bossBar.setName(Component.literal(String.format("§bGod Mode Active (%d:%02d) §8| §eSlot-1 Use: Leap §8| §cCtrl: Final Barrage", sec / 60, sec % 60)));
            state.bossBar.setProgress(Mth.clamp((float) state.godActiveTicksRemaining / GOD_ACTIVE_DURATION_TICKS, 0.0F, 1.0F));
        } else {
            int sec = (state.godCooldownTicks + 19) / 20;
            state.bossBar.setColor(BossEvent.BossBarColor.WHITE);
            state.bossBar.setName(Component.literal(String.format("§7God Mode Cooldown (%d:%02d)", sec / 60, sec % 60)));
            state.bossBar.setProgress(1.0F - Mth.clamp((float) state.godCooldownTicks / GOD_COOLDOWN_TICKS, 0.0F, 1.0F));
        }
    }
}
