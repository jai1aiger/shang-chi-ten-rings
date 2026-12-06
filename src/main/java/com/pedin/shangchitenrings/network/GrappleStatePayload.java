package com.pedin.shangchitenrings.network;

import com.pedin.shangchitenrings.ShangChiTenRingsMod;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

/**
 * Syncs Slot 4 Right-Click bridge/pull-pendulum state and Left-Click single-ring entity tag in one compact payload.
 */
public record GrappleStatePayload(
        UUID playerId,
        int phase,
        int ringsCount,
        int targetEntityId,
        int durationTicks,
        double anchorX,
        double anchorY,
        double anchorZ,
        int leftTagEntityId
) implements CustomPacketPayload {
    public static final Type<GrappleStatePayload> TYPE =
            new Type<>(ShangChiTenRingsMod.id("grapple_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, GrappleStatePayload> STREAM_CODEC =
            StreamCodec.composite(
                    UUIDUtil.STREAM_CODEC, GrappleStatePayload::playerId,
                    ByteBufCodecs.VAR_INT, GrappleStatePayload::phase,
                    ByteBufCodecs.VAR_INT, GrappleStatePayload::ringsCount,
                    ByteBufCodecs.VAR_INT, GrappleStatePayload::targetEntityId,
                    ByteBufCodecs.VAR_INT, GrappleStatePayload::durationTicks,
                    ByteBufCodecs.DOUBLE, GrappleStatePayload::anchorX,
                    ByteBufCodecs.DOUBLE, GrappleStatePayload::anchorY,
                    ByteBufCodecs.DOUBLE, GrappleStatePayload::anchorZ,
                    ByteBufCodecs.VAR_INT, GrappleStatePayload::leftTagEntityId,
                    GrappleStatePayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
