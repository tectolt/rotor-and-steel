package com.rotorandsteel.client.mixin;

import com.rotorandsteel.entity.VehicleEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents left-click from punching blocks or your own vehicle while operating a vehicle,
 * letting Left Mouse Button act cleanly as the weapon trigger.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow
    @Nullable
    public LocalPlayer player;

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void rotorandsteel$suppressMeleeInVehicle(CallbackInfoReturnable<Boolean> cir) {
        if (this.player != null && this.player.getVehicle() instanceof VehicleEntity) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void rotorandsteel$suppressBlockBreakInVehicle(boolean leftClick, CallbackInfo ci) {
        if (this.player != null && this.player.getVehicle() instanceof VehicleEntity) {
            ci.cancel();
        }
    }
}
