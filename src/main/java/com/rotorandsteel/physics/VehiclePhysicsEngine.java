package com.rotorandsteel.physics;

import com.rotorandsteel.data.SeatDefinition;
import com.rotorandsteel.data.VehicleCategory;
import com.rotorandsteel.data.VehicleDefinition;

/**
 * Deterministic MCHeli-style vehicle physics simulation supporting:
 *  - Helicopters (rotor spool, collective, cyclic pitch/roll thrust, hover stabilization, autorotation)
 *  - Fixed-wing Planes / Jets (throttle, aerodynamic lift, roll-to-turn banking, stall dynamics, taxiing)
 *  - Tanks (tracked driving, hull pivot steering, independent slewing turret & barrel)
 *  - Static AA Turrets (anchored base, high-elevation 360-degree slewing turret)
 */
public final class VehiclePhysicsEngine {

    private VehiclePhysicsEngine() {}

    public static void step(VehicleDefinition def, VehiclePhysicsState s, VehicleControlInput in, boolean hasPilot) {
        boolean hasFuel = s.fuel > 0.001f;
        boolean powered = s.engineOn && hasFuel;

        if (!hasPilot) {
            in = VehicleControlInput.IDLE;
        }

        // Consume fuel when engine is running
        if (powered) {
            float loadFactor = switch (def.category()) {
                case HELICOPTER -> 0.45f + 0.55f * s.rotorSpeed;
                case PLANE -> 0.30f + 0.70f * s.throttle;
                case TANK -> 0.25f + 0.75f * Math.min(1.0f, Math.abs(in.forward()) + Math.abs(in.strafe()) * 0.5f);
                case TURRET -> 0.20f;
            };
            s.fuel = Math.max(0.0f, s.fuel - def.fuelConsumptionPerTick() * loadFactor);
            if (s.fuel <= 0.0f) {
                powered = false;
            }
        }

        switch (def.category()) {
            case HELICOPTER -> stepHelicopter(def, s, in, hasPilot, powered);
            case PLANE -> stepPlane(def, s, in, hasPilot, powered);
            case TANK -> stepTank(def, s, in, hasPilot, powered);
            case TURRET -> stepTurret(def, s, in, hasPilot);
        }

        // Normalize angles
        s.yaw = wrapDegrees(s.yaw);
        s.turretYaw = wrapDegrees(s.turretYaw);
    }

    private static void stepHelicopter(VehicleDefinition def, VehiclePhysicsState s,
                                       VehicleControlInput in, boolean hasPilot, boolean powered) {
        s.stalling = false;

        // Rotor spool up / wind down
        if (powered && hasPilot) {
            s.rotorSpeed = Math.min(1.0f, s.rotorSpeed + 0.025f);
        } else if (powered) {
            s.rotorSpeed = Math.min(0.65f, s.rotorSpeed + 0.01f);
        } else {
            // Gentle autorotation wind-down so out-of-fuel heli glides down instead of dropping like a rock
            s.rotorSpeed = Math.max(0.0f, s.rotorSpeed - 0.004f);
        }

        // Collective throttle control
        if (hasPilot && powered) {
            if (Math.abs(in.collective()) > 0.01f) {
                s.throttle = clamp(s.throttle + in.collective() * 0.045f, 0.0f, 1.0f);
            } else if (s.hoverMode) {
                // Auto-hover seeks neutral hover collective (~0.50)
                s.throttle += (0.50f - s.throttle) * 0.14f;
            }
        } else {
            s.throttle = Math.max(0.0f, s.throttle - 0.02f);
        }

        // Cyclic pitch, roll, and tail-rotor yaw
        float maxTilt = 32.0f;
        if (hasPilot && s.rotorSpeed > 0.35f) {
            // Forward (W) pitches nose down (+pitch in MC); Back (S) pitches nose up (-pitch)
            if (Math.abs(in.forward()) > 0.01f) {
                s.pitch = clamp(s.pitch + in.forward() * def.pitchRate(), -maxTilt, maxTilt);
            } else {
                s.pitch *= s.hoverMode ? 0.82f : 0.92f;
            }

            // Strafe / bank roll
            if (Math.abs(in.strafe()) > 0.01f) {
                s.roll = clamp(s.roll + in.strafe() * def.rollRate(), -maxTilt, maxTilt);
            } else {
                s.roll *= s.hoverMode ? 0.82f : 0.92f;
            }

            // Yaw smoothly tracks mouse or yawInput
            if (Math.abs(in.yawInput()) > 0.01f) {
                s.yaw += in.yawInput() * def.turnRate();
            } else {
                float deltaYaw = wrapDegrees(in.aimYaw() - s.yaw);
                s.yaw += clamp(deltaYaw * 0.12f, -def.turnRate(), def.turnRate());
            }
        } else {
            s.pitch *= 0.88f;
            s.roll *= 0.88f;
        }

        // Lift force from spinning rotor
        double gravity = def.gravityScale();
        double rotorAuthority = s.rotorSpeed * s.rotorSpeed;
        double lift;
        if (powered) {
            // At throttle=0.50 and rotorSpeed=1.0, lift matches gravity for clean hovering
            double collectiveFactor = 0.20 + s.throttle * 1.60; // 0.5 -> 1.0
            lift = gravity * collectiveFactor * rotorAuthority;
            // Extra climb punch above 0.5
            if (s.throttle > 0.5f) {
                lift += (s.throttle - 0.5f) * def.liftPower() * rotorAuthority;
            }
        } else {
            // Autorotation drag slows descent while rotors still spin
            lift = gravity * 0.72 * rotorAuthority;
        }

        // Tilt reduces vertical lift slightly and generates horizontal thrust
        double pitchRad = Math.toRadians(s.pitch);
        double rollRad = Math.toRadians(s.roll);
        double yawRad = Math.toRadians(s.yaw);

        double verticalLift = lift * Math.cos(pitchRad) * Math.cos(rollRad);
        s.vy += verticalLift - gravity;

        if (s.hoverMode && Math.abs(in.collective()) < 0.01f && powered && s.rotorSpeed > 0.85f) {
            s.vy *= (1.0 - (1.0 - def.hoverStability()) * 0.6);
            if (Math.abs(s.vy) < 0.015) s.vy = 0.0;
        }

        // Cyclic horizontal acceleration (nose down -> move forward along yaw; roll right -> strafe right)
        double forwardX = -Math.sin(yawRad);
        double forwardZ = Math.cos(yawRad);
        double rightX = -Math.cos(yawRad);
        double rightZ = -Math.sin(yawRad);

        double forwardThrust = Math.sin(pitchRad) * def.acceleration() * 2.2 * rotorAuthority;
        double strafeThrust = Math.sin(rollRad) * def.acceleration() * 1.6 * rotorAuthority;

        if (!s.onGround || s.throttle > 0.45f) {
            s.vx += forwardX * forwardThrust + rightX * strafeThrust;
            s.vz += forwardZ * forwardThrust + rightZ * strafeThrust;
        }

        // Air drag & ground friction
        double hDrag = s.onGround ? 0.78 : (s.hoverMode ? 0.90 : 0.96);
        s.vx *= hDrag;
        s.vz *= hDrag;
        s.vy *= 0.94;

        // Clamp max horizontal speed
        double hSpeed = s.horizontalSpeed();
        if (hSpeed > def.maxSpeed()) {
            double scale = def.maxSpeed() / hSpeed;
            s.vx *= scale;
            s.vz *= scale;
        }

        if (s.onGround && s.vy < 0) {
            s.vy = 0;
            s.pitch *= 0.7f;
            s.roll *= 0.7f;
        }

        // Gunner turret defaults to nose direction when not overridden
        s.turretYaw = approachAngle(s.turretYaw, hasPilot ? in.aimYaw() : s.yaw, def.turretSlewRate());
        s.turretPitch = approachLinear(s.turretPitch, hasPilot ? clamp(in.aimPitch(), -55.0f, 35.0f) : s.pitch, def.turretSlewRate());
    }

    private static void stepPlane(VehicleDefinition def, VehiclePhysicsState s,
                                  VehicleControlInput in, boolean hasPilot, boolean powered) {
        // Throttle control: Space or W increases throttle; Ctrl or S decreases throttle
        float throttleInput = in.collective();
        if (Math.abs(throttleInput) < 0.01f && Math.abs(in.forward()) > 0.01f) {
            throttleInput = in.forward();
        }
        if (hasPilot && powered) {
            s.throttle = clamp(s.throttle + throttleInput * 0.055f, 0.0f, 1.0f);
            // Holding W or Space while stopped gives immediate minimum spool so the jet responds right away
            if (throttleInput > 0.1f && s.throttle < 0.25f) {
                s.throttle = 0.25f;
            }
        } else if (!powered) {
            s.throttle = Math.max(0.0f, s.throttle - 0.03f);
        }
        s.rotorSpeed = s.throttle; // drives engine / afterburner glow

        double speed = s.totalSpeed();
        double controlAuthority = clamp((float) (speed / Math.max(0.25, def.stallSpeed())), 0.20f, 1.0f);

        if (hasPilot) {
            // Roll with A/D (strafe) in flight, or rudder steer on runway
            if (Math.abs(in.strafe()) > 0.01f) {
                if (s.onGround) {
                    s.yaw += in.strafe() * def.turnRate() * 0.95f;
                    s.roll *= 0.8f;
                } else {
                    s.roll = clamp(s.roll + in.strafe() * def.rollRate() * (float) controlAuthority, -70.0f, 70.0f);
                }
            } else {
                s.roll *= 0.92f;
            }

            // Banking induces coordinated turn in flight
            if (!s.onGround) {
                s.yaw += (s.roll / 45.0f) * def.turnRate() * (float) controlAuthority;
            }

            // Pitch follows mouse aimPitch smoothly (on ground, allow nose-up takeoff pull when moving!)
            float targetPitch = s.onGround
                    ? (speed > 0.30 ? clamp(in.aimPitch(), -26.0f, 2.0f) : 0.0f)
                    : clamp(in.aimPitch(), -75.0f, 75.0f);
            float pitchDiff = targetPitch - s.pitch;
            s.pitch += clamp(pitchDiff * 0.16f, -def.pitchRate(), def.pitchRate()) * (float) controlAuthority;

            // Fine yaw tracking toward mouse when flying level
            if (!s.onGround && Math.abs(in.strafe()) < 0.01f) {
                float deltaYaw = wrapDegrees(in.aimYaw() - s.yaw);
                s.yaw += clamp(deltaYaw * 0.07f, -def.turnRate() * 0.55f, def.turnRate() * 0.55f);
            }
        } else {
            s.roll *= 0.94f;
        }

        // Stall check
        s.stalling = !s.onGround && speed < def.stallSpeed();
        if (s.stalling) {
            s.pitch = Math.min(45.0f, s.pitch + 1.4f);
        }

        // Forward thrust along nose vector (horizontal on runway until takeoff speed)
        float thrustPitch = (s.onGround && speed < def.stallSpeed() * 0.75) ? 0.0f : s.pitch;
        double[] fwd = forwardVector(s.yaw, thrustPitch);
        if (powered && s.throttle > 0.01f) {
            double thrust = s.throttle * def.acceleration() * 2.05;
            s.vx += fwd[0] * thrust;
            s.vy += fwd[1] * thrust;
            s.vz += fwd[2] * thrust;
        }

        // Aerodynamic lift & velocity weathervane alignment toward nose direction
        double hSpeed = s.horizontalSpeed();
        double liftRatio = Math.min(1.45, (hSpeed * hSpeed) / Math.max(0.05, def.stallSpeed() * def.stallSpeed()));
        double bankCos = Math.max(0.35, Math.cos(Math.toRadians(s.roll)));
        double lift = def.gravityScale() * liftRatio * bankCos;

        // Smooth takeoff lift boost when fast on runway and pulling nose up
        if (s.onGround && hSpeed > def.stallSpeed() * 0.85 && s.pitch < -3.0f) {
            s.vy += Math.min(0.14, (-s.pitch / 20.0) * 0.12);
        }

        double totalSpeed = s.totalSpeed();
        if (totalSpeed > 0.15 && !s.onGround) {
            double align = s.stalling ? 0.04 : 0.18;
            s.vx += (fwd[0] * totalSpeed - s.vx) * align;
            s.vy += (fwd[1] * totalSpeed - s.vy) * align;
            s.vz += (fwd[2] * totalSpeed - s.vz) * align;
        }

        s.vy += lift - def.gravityScale();

        // Air drag & runway braking
        double drag = s.onGround ? (s.throttle < 0.05f ? 0.88 : 0.972) : (s.landingGear ? 0.975 : 0.986);
        s.vx *= drag;
        s.vy *= 0.97;
        s.vz *= drag;

        // Clamp max airspeed
        double newSpeed = s.totalSpeed();
        if (newSpeed > def.maxSpeed()) {
            double scale = def.maxSpeed() / newSpeed;
            s.vx *= scale;
            s.vy *= scale;
            s.vz *= scale;
        }

        if (s.onGround && s.vy < 0) {
            s.vy = 0;
            if (!hasPilot || speed < 0.30) {
                s.pitch *= 0.6f;
                if (Math.abs(s.pitch) < 0.08f) s.pitch = 0.0f;
            } else if (s.pitch > 0) {
                s.pitch *= 0.7f;
            }
            s.roll *= 0.6f;
            if (Math.abs(s.roll) < 0.08f) s.roll = 0.0f;
            if (s.throttle < 0.05f && s.horizontalSpeed() < 0.015) {
                s.vx = 0.0;
                s.vz = 0.0;
            }
        }

        s.turretYaw = s.yaw;
        s.turretPitch = s.pitch;
    }

    private static void stepTank(VehicleDefinition def, VehiclePhysicsState s,
                                 VehicleControlInput in, boolean hasPilot, boolean powered) {
        s.stalling = false;
        s.pitch = 0.0f;
        s.roll = 0.0f;

        if (hasPilot && powered) {
            // Pivot steering with A/D (strafe)
            s.yaw += in.strafe() * def.turnRate();

            // Forward / reverse along hull heading
            double yawRad = Math.toRadians(s.yaw);
            double fwdX = -Math.sin(yawRad);
            double fwdZ = Math.cos(yawRad);
            double drive = in.forward() * def.acceleration();
            if (in.forward() < 0) {
                drive *= 0.65; // reverse is slower
            }
            s.vx += fwdX * drive;
            s.vz += fwdZ * drive;
            s.throttle = Math.abs(in.forward());
        } else {
            s.throttle = 0.0f;
        }

        // Ground traction & lateral slip damping (tracks resist sideways sliding)
        double yawRad = Math.toRadians(s.yaw);
        double fwdX = -Math.sin(yawRad);
        double fwdZ = Math.cos(yawRad);
        double rightX = -Math.cos(yawRad);
        double rightZ = -Math.sin(yawRad);

        double forwardVel = s.vx * fwdX + s.vz * fwdZ;
        double lateralVel = s.vx * rightX + s.vz * rightZ;

        double friction = s.onGround ? 0.84 : 0.96;
        forwardVel *= friction;
        lateralVel *= s.onGround ? 0.40 : 0.95;

        forwardVel = clamp((float) forwardVel, (float) (-def.maxSpeed() * 0.6), (float) def.maxSpeed());

        s.vx = fwdX * forwardVel + rightX * lateralVel;
        s.vz = fwdZ * forwardVel + rightZ * lateralVel;

        // Gravity
        s.vy -= def.gravityScale();
        if (s.onGround && s.vy < 0) {
            s.vy = 0;
        }

        // Independent turret slew toward gunner look angle
        if (hasPilot) {
            SeatDefinition mainSeat = def.getSeat(0);
            s.turretYaw = approachAngle(s.turretYaw, in.aimYaw(), def.turretSlewRate());
            // Note: MC pitch is negative = up, positive = down; seat minPitch is depression (negative = down in real world)
            // We map seat minPitch (-12 deg down) .. maxPitch (+28 deg up) into MC pitch (-maxPitch .. -minPitch)
            float mcMinPitch = -mainSeat.maxPitch();
            float mcMaxPitch = -mainSeat.minPitch();
            float clampedPitch = clamp(in.aimPitch(), mcMinPitch, mcMaxPitch);
            s.turretPitch = approachLinear(s.turretPitch, clampedPitch, def.turretSlewRate());
        }
    }

    private static void stepTurret(VehicleDefinition def, VehiclePhysicsState s,
                                   VehicleControlInput in, boolean hasPilot) {
        s.stalling = false;
        s.vx = 0.0;
        s.vz = 0.0;
        s.pitch = 0.0f;
        s.roll = 0.0f;
        s.throttle = 0.0f;

        s.vy -= def.gravityScale();
        if (s.onGround && s.vy < 0) {
            s.vy = 0.0;
        }

        if (hasPilot) {
            SeatDefinition mainSeat = def.getSeat(0);
            s.turretYaw = approachAngle(s.turretYaw, in.aimYaw(), def.turretSlewRate());
            float mcMinPitch = -mainSeat.maxPitch();
            float mcMaxPitch = -mainSeat.minPitch();
            float clampedPitch = clamp(in.aimPitch(), mcMinPitch, mcMaxPitch);
            s.turretPitch = approachLinear(s.turretPitch, clampedPitch, def.turretSlewRate());
        }
    }

    /**
     * Computes Minecraft-convention forward unit vector for given yaw & pitch (degrees).
     */
    public static double[] forwardVector(float yawDeg, float pitchDeg) {
        double yawRad = Math.toRadians(yawDeg);
        double pitchRad = Math.toRadians(pitchDeg);
        double cosP = Math.cos(pitchRad);
        double x = -Math.sin(yawRad) * cosP;
        double y = -Math.sin(pitchRad);
        double z = Math.cos(yawRad) * cosP;
        return new double[]{x, y, z};
    }

    /**
     * Transforms a local vehicle-space offset (right=X, up=Y, forward=Z) into world-space offset
     * using yaw, pitch, and roll (in degrees).
     */
    public static double[] localToWorldOffset(float yawDeg, float pitchDeg, float rollDeg,
                                              double lx, double ly, double lz) {
        // Apply roll around local Z (forward)
        double r = Math.toRadians(rollDeg);
        double cosR = Math.cos(r);
        double sinR = Math.sin(r);
        double x1 = lx * cosR - ly * sinR;
        double y1 = lx * sinR + ly * cosR;
        double z1 = lz;

        // Apply pitch around local X (positive MC pitch = nose down => +Z goes down -Y)
        double p = Math.toRadians(pitchDeg);
        double cosP = Math.cos(p);
        double sinP = Math.sin(p);
        double x2 = x1;
        double y2 = y1 * cosP - z1 * sinP;
        double z2 = y1 * sinP + z1 * cosP;

        // Apply Minecraft yaw: local +Z maps to (-sin(yaw), 0, cos(yaw)), local +X (right) maps to (-cos(yaw), 0, -sin(yaw))
        double yRad = Math.toRadians(yawDeg);
        double sinY = Math.sin(yRad);
        double cosY = Math.cos(yRad);
        double wx = -x2 * cosY - z2 * sinY;
        double wy = y2;
        double wz = -x2 * sinY + z2 * cosY;
        return new double[]{wx, wy, wz};
    }

    public static float wrapDegrees(float deg) {
        float d = deg % 360.0f;
        if (d >= 180.0f) d -= 360.0f;
        if (d < -180.0f) d += 360.0f;
        return d;
    }

    public static float approachAngle(float current, float target, float maxDelta) {
        float diff = wrapDegrees(target - current);
        if (Math.abs(diff) <= maxDelta) {
            return wrapDegrees(target);
        }
        return wrapDegrees(current + Math.copySign(maxDelta, diff));
    }

    public static float approachLinear(float current, float target, float maxDelta) {
        float diff = target - current;
        if (Math.abs(diff) <= maxDelta) {
            return target;
        }
        return current + Math.copySign(maxDelta, diff);
    }

    public static float clamp(float val, float min, float max) {
        return Math.max(min, Math.min(max, val));
    }
}
