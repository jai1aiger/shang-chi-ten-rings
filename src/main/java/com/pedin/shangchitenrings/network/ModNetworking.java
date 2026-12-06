package com.pedin.shangchitenrings.network;

import com.pedin.shangchitenrings.ability.TenRingsStateManager;
import com.pedin.shangchitenrings.client.BarrageCageManager;
import com.pedin.shangchitenrings.client.ClientRingStateStore;
import com.pedin.shangchitenrings.client.ScreenShakeManager;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class ModNetworking {
    private ModNetworking() {}

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(RingLeftClickPayload.TYPE, RingLeftClickPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(GodModeTriggerPayload.TYPE, GodModeTriggerPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(FinalBarragePayload.TYPE, FinalBarragePayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SlotActionPayload.TYPE, SlotActionPayload.STREAM_CODEC);

        PayloadTypeRegistry.clientboundPlay().register(TenRingsStatePayload.TYPE, TenRingsStatePayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ImpactShakePayload.TYPE, ImpactShakePayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(BarrageCagePayload.TYPE, BarrageCagePayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GrappleStatePayload.TYPE, GrappleStatePayload.STREAM_CODEC);

        ServerPlayNetworking.registerGlobalReceiver(RingLeftClickPayload.TYPE, (payload, context) ->
                context.server().execute(() -> TenRingsStateManager.handleRemoteLeftClick(context.player(), payload.targetEntityId())));
        ServerPlayNetworking.registerGlobalReceiver(GodModeTriggerPayload.TYPE, (payload, context) ->
                context.server().execute(() -> TenRingsStateManager.tryActivateGodMode(context.player())));
        ServerPlayNetworking.registerGlobalReceiver(FinalBarragePayload.TYPE, (payload, context) ->
                context.server().execute(() -> TenRingsStateManager.tryTriggerFinalBarrage(context.player(), payload.targetEntityId())));
        ServerPlayNetworking.registerGlobalReceiver(SlotActionPayload.TYPE, (payload, context) ->
                context.server().execute(() -> TenRingsStateManager.handleSlotAction(context.player(), payload.action(), payload.targetEntityId())));
    }

    public static void registerClient() {
        ClientPlayNetworking.registerGlobalReceiver(TenRingsStatePayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientRingStateStore.update(payload)));
        ClientPlayNetworking.registerGlobalReceiver(ImpactShakePayload.TYPE, (payload, context) ->
                context.client().execute(() -> ScreenShakeManager.trigger(
                        payload.x(), payload.y(), payload.z(), payload.intensity(), payload.durationTicks())));
        ClientPlayNetworking.registerGlobalReceiver(BarrageCagePayload.TYPE, (payload, context) ->
                context.client().execute(() -> BarrageCageManager.addCage(payload.entityId(), payload.durationTicks())));
        ClientPlayNetworking.registerGlobalReceiver(GrappleStatePayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientRingStateStore.updateGrapple(payload)));
    }

    public static void sendRingLeftClick(int targetEntityId) {
        if (ClientPlayNetworking.canSend(RingLeftClickPayload.TYPE)) {
            ClientPlayNetworking.send(new RingLeftClickPayload(targetEntityId));
        }
    }

    public static void sendGodModeTrigger() {
        if (ClientPlayNetworking.canSend(GodModeTriggerPayload.TYPE)) {
            ClientPlayNetworking.send(new GodModeTriggerPayload());
        }
    }

    public static void sendFinalBarrage(int targetEntityId) {
        if (ClientPlayNetworking.canSend(FinalBarragePayload.TYPE)) {
            ClientPlayNetworking.send(new FinalBarragePayload(targetEntityId));
        }
    }

    public static void sendSlotAction(int action, int targetEntityId) {
        if (ClientPlayNetworking.canSend(SlotActionPayload.TYPE)) {
            ClientPlayNetworking.send(new SlotActionPayload(action, targetEntityId));
        }
    }

    public static void broadcastToTrackingAndSelf(ServerPlayer source, CustomPacketPayload payload) {
        if (ServerPlayNetworking.canSend(source, payload.type())) {
            ServerPlayNetworking.send(source, payload);
        }
        for (ServerPlayer watcher : PlayerLookup.tracking(source)) {
            if (!watcher.getUUID().equals(source.getUUID()) && ServerPlayNetworking.canSend(watcher, payload.type())) {
                ServerPlayNetworking.send(watcher, payload);
            }
        }
    }

    public static void broadcastAround(ServerLevel level, Vec3 pos, double radius, CustomPacketPayload payload) {
        for (ServerPlayer nearby : PlayerLookup.around(level, pos, radius)) {
            if (ServerPlayNetworking.canSend(nearby, payload.type())) {
                ServerPlayNetworking.send(nearby, payload);
            }
        }
    }
}
