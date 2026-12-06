package com.rotorandsteel.network;

import com.rotorandsteel.RotorAndSteelMod;
import com.rotorandsteel.physics.VehicleControlInput;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record VehicleControlPayload(
        int vehicleEntityId,
        float forward,
        float strafe,
        float collective,
        float yawInput,
        float aimYaw,
        float aimPitch,
        boolean firing
) implements CustomPacketPayload {

    public static final Type<VehicleControlPayload> TYPE = new Type<>(RotorAndSteelMod.id("vehicle_control"));

    public static final StreamCodec<FriendlyByteBuf, VehicleControlPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.vehicleEntityId);
                buf.writeFloat(p.forward);
                buf.writeFloat(p.strafe);
                buf.writeFloat(p.collective);
                buf.writeFloat(p.yawInput);
                buf.writeFloat(p.aimYaw);
                buf.writeFloat(p.aimPitch);
                buf.writeBoolean(p.firing);
            },
            buf -> new VehicleControlPayload(
                    buf.readVarInt(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readBoolean()
            )
    );

    public VehicleControlInput toInput() {
        return new VehicleControlInput(forward, strafe, collective, yawInput, aimYaw, aimPitch, firing);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
