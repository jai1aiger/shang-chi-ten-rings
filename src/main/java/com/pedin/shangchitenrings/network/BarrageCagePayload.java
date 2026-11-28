package com.pedin.shangchitenrings.network;

import com.pedin.shangchitenrings.ShangChiTenRingsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record BarrageCagePayload(int entityId, int durationTicks) implements CustomPacketPayload {
    public static final Type<BarrageCagePayload> TYPE =
            new Type<>(ShangChiTenRingsMod.id("barrage_cage"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BarrageCagePayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, BarrageCagePayload::entityId,
                    ByteBufCodecs.VAR_INT, BarrageCagePayload::durationTicks,
                    BarrageCagePayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
