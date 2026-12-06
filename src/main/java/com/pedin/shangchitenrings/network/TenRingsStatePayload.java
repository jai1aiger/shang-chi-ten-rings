package com.pedin.shangchitenrings.network;

import com.pedin.shangchitenrings.ShangChiTenRingsMod;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

public record TenRingsStatePayload(
        UUID playerId,
        int visualMode,
        int modeAgeTicks,
        boolean awakened,
        int rightCountVisible,
        int leftCountVisible,
        int totalAvailable,
        int slamTicksRemaining,
        int stanceTicksRemaining,
        boolean godModeActive,
        boolean inTenSecGodWindow,
        boolean stanceLeftHand
) implements CustomPacketPayload {
    public static final int MODE_HANDS = 0;
    public static final int MODE_DEFENSE_DOME = 1;
    public static final int MODE_GOD_DUST = 2;
    public static final int MODE_GOD_HALO = 3;
    public static final int MODE_BARRAGE_OUT = 4;

    public static final Type<TenRingsStatePayload> TYPE =
            new Type<>(ShangChiTenRingsMod.id("ten_rings_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TenRingsStatePayload> STREAM_CODEC =
            StreamCodec.composite(
                    UUIDUtil.STREAM_CODEC, TenRingsStatePayload::playerId,
                    ByteBufCodecs.VAR_INT, TenRingsStatePayload::visualMode,
                    ByteBufCodecs.VAR_INT, TenRingsStatePayload::modeAgeTicks,
                    ByteBufCodecs.BOOL, TenRingsStatePayload::awakened,
                    ByteBufCodecs.VAR_INT, TenRingsStatePayload::rightCountVisible,
                    ByteBufCodecs.VAR_INT, TenRingsStatePayload::leftCountVisible,
                    ByteBufCodecs.VAR_INT, TenRingsStatePayload::totalAvailable,
                    ByteBufCodecs.VAR_INT, TenRingsStatePayload::slamTicksRemaining,
                    ByteBufCodecs.VAR_INT, TenRingsStatePayload::stanceTicksRemaining,
                    ByteBufCodecs.BOOL, TenRingsStatePayload::godModeActive,
                    ByteBufCodecs.BOOL, TenRingsStatePayload::inTenSecGodWindow,
                    ByteBufCodecs.BOOL, TenRingsStatePayload::stanceLeftHand,
                    TenRingsStatePayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
