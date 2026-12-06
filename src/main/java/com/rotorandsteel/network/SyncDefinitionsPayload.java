package com.rotorandsteel.network;

import com.rotorandsteel.RotorAndSteelMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record SyncDefinitionsPayload(String jsonPayload) implements CustomPacketPayload {
    public static final Type<SyncDefinitionsPayload> TYPE = new Type<>(RotorAndSteelMod.id("sync_definitions"));

    public static final StreamCodec<FriendlyByteBuf, SyncDefinitionsPayload> CODEC = StreamCodec.of(
            (buf, p) -> buf.writeUtf(p.jsonPayload, 262144),
            buf -> new SyncDefinitionsPayload(buf.readUtf(262144))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
