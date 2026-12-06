package com.rotorandsteel.physics;

/**
 * Pure simulation state for a single vehicle tick.
 */
public class VehiclePhysicsState {
    public double vx;
    public double vy;
    public double vz;

    public float yaw;         // degrees, Minecraft convention (0 = +Z, 90 = -X)
    public float pitch;       // degrees, negative = nose up, positive = nose down
    public float roll;        // degrees, positive = right wing down

    public float turretYaw;   // world degrees
    public float turretPitch; // degrees, negative = barrel up, positive = barrel down

    public float throttle;    // 0.0 to 1.0 (for helis: 0.5 = hover collective; for planes: 0..1 thrust)
    public float rotorSpeed;  // 0.0 to 1.0
    public float fuel;

    public boolean onGround;
    public boolean hoverMode;
    public boolean landingGear;
    public boolean engineOn;
    public boolean stalling;

    public double horizontalSpeed() {
        return Math.hypot(vx, vz);
    }

    public double totalSpeed() {
        return Math.sqrt(vx * vx + vy * vy + vz * vz);
    }
}
