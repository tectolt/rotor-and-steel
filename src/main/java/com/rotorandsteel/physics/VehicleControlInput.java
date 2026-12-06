package com.rotorandsteel.physics;

/**
 * Per-tick control inputs sent by the controlling player (pilot or gunner).
 */
public record VehicleControlInput(
        float forward,      // -1.0 (S) to +1.0 (W)
        float strafe,       // -1.0 (A) to +1.0 (D)
        float collective,   // -1.0 (Ctrl/Descend/Throttle Down) to +1.0 (Space/Climb/Throttle Up)
        float yawInput,     // -1.0 to +1.0
        float aimYaw,       // World yaw in degrees of the player's look direction
        float aimPitch,     // World pitch in degrees of the player's look direction
        boolean firing
) {
    public static final VehicleControlInput IDLE = new VehicleControlInput(0, 0, 0, 0, 0, 0, false);
}
