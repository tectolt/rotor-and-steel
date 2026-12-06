package com.rotorandsteel.network;

import com.rotorandsteel.RotorAndSteelMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * C2S payload sent from the Tactical Hangar UI to give a vehicle blueprint or deploy a vehicle
 * (requires Creative mode or OP permission level 2).
 */
public record HangarSpawnPayload(String vehicleId, boolean spawnInWorld) implements CustomPacketPayload {
    public static final Type<HangarSpawnPayload> TYPE = new Type<>(RotorAndSteelMod.id("hangar_spawn"));

    public static final StreamCodec<FriendlyByteBuf, HangarSpawnPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUtf(p.vehicleId, 128);
                buf.writeBoolean(p.spawnInWorld);
            },
            buf -> new HangarSpawnPayload(buf.readUtf(128), buf.readBoolean())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
