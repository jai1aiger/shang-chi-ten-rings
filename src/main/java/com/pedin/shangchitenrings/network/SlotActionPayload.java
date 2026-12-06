package com.pedin.shangchitenrings.network;

import com.pedin.shangchitenrings.ShangChiTenRingsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record SlotActionPayload(int action, int targetEntityId) implements CustomPacketPayload {
    public static final int ACTION_SLOT3_AIR_STEP = 1;
    public static final int ACTION_SLOT4_LEFT_TETHER = 2;
    public static final int ACTION_SLOT4_RIGHT_TETHER = 3;

    public static final Type<SlotActionPayload> TYPE =
            new Type<>(ShangChiTenRingsMod.id("slot_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SlotActionPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, SlotActionPayload::action,
                    ByteBufCodecs.VAR_INT, SlotActionPayload::targetEntityId,
                    SlotActionPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
