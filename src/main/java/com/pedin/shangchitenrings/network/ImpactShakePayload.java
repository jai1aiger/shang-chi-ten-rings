package com.pedin.shangchitenrings.network;

import com.pedin.shangchitenrings.ShangChiTenRingsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ImpactShakePayload(double x, double y, double z, float intensity, int durationTicks) implements CustomPacketPayload {
    public static final Type<ImpactShakePayload> TYPE =
            new Type<>(ShangChiTenRingsMod.id("impact_shake"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ImpactShakePayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.DOUBLE, ImpactShakePayload::x,
                    ByteBufCodecs.DOUBLE, ImpactShakePayload::y,
                    ByteBufCodecs.DOUBLE, ImpactShakePayload::z,
                    ByteBufCodecs.FLOAT, ImpactShakePayload::intensity,
                    ByteBufCodecs.VAR_INT, ImpactShakePayload::durationTicks,
                    ImpactShakePayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
