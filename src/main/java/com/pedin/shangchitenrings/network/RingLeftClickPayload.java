package com.pedin.shangchitenrings.network;

import com.pedin.shangchitenrings.ShangChiTenRingsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record RingLeftClickPayload(int targetEntityId) implements CustomPacketPayload {
    public static final Type<RingLeftClickPayload> TYPE =
            new Type<>(ShangChiTenRingsMod.id("ring_left_click"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RingLeftClickPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, RingLeftClickPayload::targetEntityId,
                    RingLeftClickPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
