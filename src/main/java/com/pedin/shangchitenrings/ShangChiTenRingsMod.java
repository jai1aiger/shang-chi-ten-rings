package com.pedin.shangchitenrings;

import com.pedin.shangchitenrings.ability.TenRingsStateManager;
import com.pedin.shangchitenrings.network.ModNetworking;
import com.pedin.shangchitenrings.registry.ModEntities;
import com.pedin.shangchitenrings.registry.ModItems;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ShangChiTenRingsMod implements ModInitializer {
    public static final String MOD_ID = "shang_chi_ten_rings";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModItems.register();
        ModEntities.register();
        ModNetworking.register();

        // Ability 1: Defense dome blocks ALL incoming damage (physical & magic) while active
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer player) {
                return TenRingsStateManager.allowIncomingDamage(player, source, amount);
            }
            return true;
        });

        // Abilities 2, 3, 4D: Left-click entity melee punch / Density VI smash / long-range intercept
        AttackEntityCallback.EVENT.register((player, level, hand, target, hitResult) -> {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                if (TenRingsStateManager.handleServerMeleeAttack(sp, target)) {
                    return InteractionResult.FAIL; // Handled directly with full Ten Rings punch / Density VI logic
                }
            }
            return InteractionResult.PASS;
        });

        ServerTickEvents.END_SERVER_TICK.register(TenRingsStateManager::tickServer);

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                TenRingsStateManager.clearPlayer(handler.player.getUUID())
        );

        LOGGER.info("[ShangChiTenRings] Initialized for Minecraft 26.2 (Fabric)");
    }
}
