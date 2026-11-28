package com.pedin.shangchitenrings.network;

import com.pedin.shangchitenrings.ShangChiTenRingsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record GodModeTriggerPayload() implements CustomPacketPayload {
    public static final Type<GodModeTriggerPayload> TYPE =
            new Type<>(ShangChiTenRingsMod.id("god_mode_trigger"));

    public static final StreamCodec<RegistryFriendlyByteBuf, GodModeTriggerPayload> STREAM_CODEC =
            StreamCodec.unit(new GodModeTriggerPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
