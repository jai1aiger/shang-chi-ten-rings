package com.pedin.shangchitenrings.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pedin.shangchitenrings.ShangChiTenRingsMod;
import com.pedin.shangchitenrings.network.ModNetworking;
import com.pedin.shangchitenrings.registry.ModEntities;
import com.pedin.shangchitenrings.registry.ModItems;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.entity.Entity;

public class ShangChiTenRingsClient implements ClientModInitializer {
    public static final KeyMapping.Category CONTROLS_CATEGORY =
            KeyMapping.Category.register(ShangChiTenRingsMod.id("controls"));

    public static KeyMapping finalBarrageKey;
    private static boolean prevCtrlDown = false;

    @Override
    public void onInitializeClient() {
        ModNetworking.registerClient();
        EntityRendererRegistry.register(ModEntities.LAUNCHED_RING, LaunchedRingRenderer::new);

        finalBarrageKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.shang_chi_ten_rings.final_barrage",
                InputConstants.Type.KEYSYM,
                InputConstants.KEY_LCONTROL,
                CONTROLS_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ScreenShakeManager.tick();
            BarrageCageManager.tick();

            if (client.player == null || client.level == null || !client.mouseHandler.isMouseGrabbed() || client.isPaused()) {
                prevCtrlDown = false;
                return;
            }

            ClientRingStateStore.ClientEntry entry = ClientRingStateStore.get(client.player.getUUID());
            boolean holdingAwakenedSlot1 = ModItems.hasAwakenedTenRings(client.player)
                    && ModItems.isSelectingSlot1Rings(client.player);

            // Detect both bound Final Barrage key OR direct fresh Left Ctrl press while God Mode is active
            boolean rawCtrlDown = InputConstants.isKeyDown(client.getWindow(), InputConstants.KEY_LCONTROL);
            boolean freshCtrl = rawCtrlDown && !prevCtrlDown;
            prevCtrlDown = rawCtrlDown;

            boolean triggeredByBind = finalBarrageKey != null && finalBarrageKey.consumeClick();

            if (holdingAwakenedSlot1 && entry.godModeActive() && (freshCtrl || triggeredByBind)) {
                Entity target = TenRingsClientUtil.findClientLookTarget(client, 52.0D, 1.25F);
                ModNetworking.sendFinalBarrage(target != null ? target.getId() : -1);
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientRingStateStore.clear();
            BarrageCageManager.clear();
            ScreenShakeManager.clear();
            prevCtrlDown = false;
        });

        ShangChiTenRingsMod.LOGGER.info("[ShangChiTenRings] Client initialized for Minecraft 26.2 (Fabric)");
    }
}
