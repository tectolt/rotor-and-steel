package com.rotorandsteel.client.mixin;

import com.rotorandsteel.entity.VehicleEntity;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Pulls the third-person camera back to match the vehicle's configured cameraDistance
 * so large helicopters, jets, and tanks fit cleanly in view.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private Entity entity;

    @ModifyArg(
            method = "setup",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"),
            index = 0
    )
    private float rotorandsteel$expandVehicleCameraDistance(float originalDistance) {
        if (this.entity != null && this.entity.getVehicle() instanceof VehicleEntity vehicle) {
            return vehicle.getDefinition().cameraDistance();
        }
        return originalDistance;
    }
}
