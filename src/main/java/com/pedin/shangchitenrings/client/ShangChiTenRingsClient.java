package com.pedin.shangchitenrings.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pedin.shangchitenrings.ShangChiTenRingsMod;
import com.pedin.shangchitenrings.ability.GrapplePhysics;
import com.pedin.shangchitenrings.network.ModNetworking;
import com.pedin.shangchitenrings.registry.ModEntities;
import com.pedin.shangchitenrings.registry.ModItems;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Client lifecycle for HUD counters, keybinds, Slot 4 2nd-Right-Click Spider-Man pull-swing physics, and ring corner sparks.
 */
public class ShangChiTenRingsClient implements ClientModInitializer {
    public static final KeyMapping.Category CONTROLS_CATEGORY =
            KeyMapping.Category.register(ShangChiTenRingsMod.id("controls"));

    public static KeyMapping finalBarrageKey;
    private static boolean prevCtrlDown = false;
    private static long lastPullStartMs = -1L;

    @Override
    public void onInitializeClient() {
        ModNetworking.registerClient();
        EntityRendererRegistry.register(ModEntities.LAUNCHED_RING, LaunchedRingRenderer::new);
        EntityRendererRegistry.register(ModEntities.PLATFORM_RING, PlatformRingRenderer::new);
        WorldRingRenderer.register();

        finalBarrageKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.shang_chi_ten_rings.final_barrage",
                InputConstants.Type.KEYSYM,
                InputConstants.KEY_LCONTROL,
                CONTROLS_CATEGORY
        ));

        HudElementRegistry.attachElementAfter(
                VanillaHudElements.HOTBAR,
                ShangChiTenRingsMod.id("slot1_ring_count"),
                (graphics, deltaTracker) -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.player == null || !ModItems.hasAwakenedTenRings(mc.player)) return;
                    ClientRingStateStore.ClientEntry entry = ClientRingStateStore.get(mc.player.getUUID());
                    if (!entry.awakened()) return;
                    int count = Mth.clamp(entry.totalAvailable(), 0, 10);
                    String text = Integer.toString(count);
                    int slot1X = graphics.guiWidth() / 2 - 91 + 3;
                    int slot1Y = graphics.guiHeight() - 16 - 3;
                    int color = count == 0 ? 0xFFFF5555 : (count == 10 ? 0xFF55FFFF : 0xFFFFFFFF);
                    graphics.text(mc.font, text, slot1X + 17 - mc.font.width(text), slot1Y + 9, color, true);
                }
        );

        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (client.player == null || client.level == null || client.isPaused()) return;
            ClientRingStateStore.GrappleEntry g = ClientRingStateStore.getGrapple(client.player.getUUID());
            if (g == null || g.phase() != GrapplePhysics.PHASE_PULL || client.player.getInventory().getSelectedSlot() != 3) {
                return;
            }
            boolean kickOff = (g.phaseStartMs() != lastPullStartMs);
            lastPullStartMs = g.phaseStartMs();
            client.player.fallDistance = 0.0F;
            Vec3 liveAnchor = resolveAnchor(client, g, 1.0F);
            GrapplePhysics.applyRightPullPendulum(client.player, liveAnchor, kickOff, true);
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ScreenShakeManager.tick();
            BarrageCageManager.tick();

            if (client.player == null || client.level == null || !client.mouseHandler.isMouseGrabbed() || client.isPaused()) {
                prevCtrlDown = false;
                return;
            }

            ClientRingStateStore.ClientEntry entry = ClientRingStateStore.get(client.player.getUUID());
            boolean holdingSlot1 = ModItems.hasAwakenedTenRings(client.player)
                    && ModItems.isSelectingSlot1Rings(client.player);

            boolean rawCtrlDown = InputConstants.isKeyDown(client.getWindow(), InputConstants.KEY_LCONTROL);
            boolean freshCtrl = rawCtrlDown && !prevCtrlDown;
            prevCtrlDown = rawCtrlDown;
            boolean triggeredByBind = finalBarrageKey != null && finalBarrageKey.consumeClick();
            if (holdingSlot1 && entry.godModeActive() && (freshCtrl || triggeredByBind)) {
                Entity target = TenRingsClientUtil.findClientLookTarget(client, 52.0D, 1.25F);
                ModNetworking.sendFinalBarrage(target != null ? target.getId() : -1);
            }

            spawnSlot4CornerSparks(client);
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientRingStateStore.clear();
            BarrageCageManager.clear();
            ScreenShakeManager.clear();
            prevCtrlDown = false;
            lastPullStartMs = -1L;
        });

        ShangChiTenRingsMod.LOGGER.info("[ShangChiTenRings] Client initialized for Minecraft 26.2 (Fabric)");
    }

    static Vec3 resolveAnchor(Minecraft mc, ClientRingStateStore.GrappleEntry g, float pt) {
        if (mc.level != null && g.targetEntityId() >= 0) {
            Entity target = mc.level.getEntity(g.targetEntityId());
            if (target != null && target.isAlive()) {
                return target.getPosition(pt).add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
            }
        }
        return new Vec3(g.anchorX(), g.anchorY(), g.anchorZ());
    }

    private static void spawnSlot4CornerSparks(Minecraft mc) {
        if (mc.level == null || mc.player == null) return;
        for (ClientRingStateStore.GrappleEntry g : ClientRingStateStore.getActiveGrapples()) {
            if (!g.rightActive() || g.ringsCount() < 2) continue;
            Player owner = mc.level.getPlayerByUUID(g.playerId());
            if (owner == null || owner.distanceToSqr(mc.player) > 64.0D * 64.0D) continue;

            Vec3 look = owner.getViewVector(1.0F);
            Vec3 handOff = new Vec3(-look.z, 0.0D, look.x);
            if (handOff.lengthSqr() > 1.0E-4D) handOff = handOff.normalize().scale(0.35D);
            Vec3 start = owner.position().add(0.0D, owner.getBbHeight() * 0.65D, 0.0D).add(handOff);
            Vec3 targetAnchor = resolveAnchor(mc, g, 1.0F);
            float p = g.phaseProgress();
            Vec3 tip = switch (g.phase()) {
                case GrapplePhysics.PHASE_SHOOT -> start.lerp(targetAnchor, 1.0F - (1.0F - p) * (1.0F - p));
                case GrapplePhysics.PHASE_RETURN -> targetAnchor.lerp(start, p);
                default -> targetAnchor;
            };
            Vec3 axis = tip.subtract(start);
            double lenSq = axis.lengthSqr();
            if (lenSq < 0.09D) continue;
            Vec3 dir = axis.scale(1.0D / Math.sqrt(lenSq));
            Vec3 perpA = Math.abs(dir.y) < 0.92D
                    ? new Vec3(-dir.z, 0.0D, dir.x).normalize()
                    : new Vec3(1.0D, 0.0D, 0.0D);
            Vec3 perpB = dir.cross(perpA).normalize();

            int count = g.ringsCount();
            int idx = owner.tickCount % (count - 1);
            double fracA = (double) (idx + 1) / (double) count;
            double fracB = (double) (idx + 2) / (double) count;
            double ang = owner.tickCount * 1.15D + idx * 1.57D;
            double rx = Math.cos(ang) * 0.34D;
            double ry = Math.sin(ang) * 0.34D;
            Vec3 cornerA = start.lerp(tip, fracA).add(perpA.scale(rx)).add(perpB.scale(ry));
            Vec3 cornerB = start.lerp(tip, fracB).add(perpA.scale(rx * 0.85D)).add(perpB.scale(ry * 0.85D));
            Vec3 v = cornerB.subtract(cornerA).scale(0.08D);
            mc.level.addParticle(ParticleTypes.ELECTRIC_SPARK, cornerA.x, cornerA.y, cornerA.z, v.x, v.y, v.z);
        }
    }
}
