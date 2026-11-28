package com.pedin.shangchitenrings.network;

import com.pedin.shangchitenrings.ShangChiTenRingsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record FinalBarragePayload(int targetEntityId) implements CustomPacketPayload {
    public static final Type<FinalBarragePayload> TYPE =
            new Type<>(ShangChiTenRingsMod.id("final_barrage"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FinalBarragePayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, FinalBarragePayload::targetEntityId,
                    FinalBarragePayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
