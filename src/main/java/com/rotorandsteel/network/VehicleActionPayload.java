package com.rotorandsteel.network;

import com.rotorandsteel.RotorAndSteelMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record VehicleActionPayload(int vehicleEntityId, String action) implements CustomPacketPayload {
    public static final Type<VehicleActionPayload> TYPE = new Type<>(RotorAndSteelMod.id("vehicle_action"));

    public static final StreamCodec<FriendlyByteBuf, VehicleActionPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.vehicleEntityId);
                buf.writeUtf(p.action, 64);
            },
            buf -> new VehicleActionPayload(buf.readVarInt(), buf.readUtf(64))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
