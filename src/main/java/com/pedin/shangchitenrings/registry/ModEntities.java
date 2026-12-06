package com.pedin.shangchitenrings.registry;

import com.pedin.shangchitenrings.ShangChiTenRingsMod;
import com.pedin.shangchitenrings.entity.LaunchedRingEntity;
import com.pedin.shangchitenrings.entity.PlatformRingEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    public static final ResourceKey<EntityType<?>> LAUNCHED_RING_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            ShangChiTenRingsMod.id("launched_ring")
    );

    public static final ResourceKey<EntityType<?>> PLATFORM_RING_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            ShangChiTenRingsMod.id("platform_ring")
    );

    public static final EntityType<LaunchedRingEntity> LAUNCHED_RING = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            LAUNCHED_RING_KEY,
            EntityType.Builder.<LaunchedRingEntity>of(LaunchedRingEntity::new, MobCategory.MISC)
                    .sized(0.85F, 0.85F)
                    .clientTrackingRange(14)
                    .updateInterval(1)
                    .fireImmune()
                    .build(LAUNCHED_RING_KEY)
    );

    public static final EntityType<PlatformRingEntity> PLATFORM_RING = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            PLATFORM_RING_KEY,
            EntityType.Builder.<PlatformRingEntity>of(PlatformRingEntity::new, MobCategory.MISC)
                    .sized(0.98F, 0.24F)
                    .clientTrackingRange(12)
                    .updateInterval(1)
                    .fireImmune()
                    .build(PLATFORM_RING_KEY)
    );

    private ModEntities() {}

    public static void register() {
        // Trigger static initialization
    }
}
