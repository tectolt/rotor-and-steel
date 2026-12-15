package com.rotorandsteel;

import com.rotorandsteel.data.VehicleDataRegistry;
import com.rotorandsteel.data.VehicleDefinition;
import com.rotorandsteel.physics.VehicleControlInput;
import com.rotorandsteel.physics.VehiclePhysicsEngine;
import com.rotorandsteel.physics.VehiclePhysicsState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VehiclePhysicsEngineTest {

    @BeforeAll
    static void loadData() {
        VehicleDataRegistry.clear();
        VehicleDataRegistry.loadBundledDefaults();
    }

    @Test
    void helicopterSpoolsUpClimbsAndConsumesFuel() {
        VehicleDefinition kestrel = VehicleDataRegistry.getVehicle("rh64_kestrel").orElseThrow();
        VehiclePhysicsState s = new VehiclePhysicsState();
        s.fuel = kestrel.maxFuel();
        s.engineOn = true;
        s.hoverMode = true;
        s.onGround = false;

        VehicleControlInput climb = new VehicleControlInput(0, 0, 1.0f, 0, 0, 0, false);
        for (int t = 0; t < 60; t++) {
            VehiclePhysicsEngine.step(kestrel, s, climb, true);
        }

        assertTrue(s.rotorSpeed > 0.95f, "Main rotor should spool up near 100%");
        assertTrue(s.vy > 0.05, "Helicopter should climb with full collective");
        assertTrue(s.fuel < kestrel.maxFuel(), "Helicopter should burn fuel while running");
        assertFalse(s.stalling);
    }

    @Test
    void helicopterAutorotatesGentlyWhenOutOfFuel() {
        VehicleDefinition kestrel = VehicleDataRegistry.getVehicle("rh64_kestrel").orElseThrow();
        VehiclePhysicsState s = new VehiclePhysicsState();
        s.fuel = 0.0f;
        s.engineOn = true;
        s.rotorSpeed = 1.0f;
        s.onGround = false;

        for (int t = 0; t < 30; t++) {
            VehiclePhysicsEngine.step(kestrel, s, VehicleControlInput.IDLE, true);
        }

        assertTrue(s.rotorSpeed < 1.0f && s.rotorSpeed > 0.5f, "Rotor should slowly wind down during autorotation");
        assertTrue(s.vy < 0.0 && s.vy > -0.6, "Descent should be cushioned by autorotation");
    }

    @Test
    void planeAcceleratesBanksAndDetectsStall() {
        VehicleDefinition talon = VehicleDataRegistry.getVehicle("f16s_talon").orElseThrow();

        // 1. Stall detection when airborne and slow
        VehiclePhysicsState stallState = new VehiclePhysicsState();
        stallState.fuel = talon.maxFuel();
        stallState.engineOn = true;
        stallState.onGround = false;
        stallState.vz = 0.15; // below stallSpeed (0.55)
        VehiclePhysicsEngine.step(talon, stallState, VehicleControlInput.IDLE, true);
        assertTrue(stallState.stalling, "Slow airborne plane should report stall warning");

        // 2. Full throttle builds airspeed and banks smoothly
        VehiclePhysicsState flyState = new VehiclePhysicsState();
        flyState.fuel = talon.maxFuel();
        flyState.engineOn = true;
        flyState.onGround = false;
        flyState.throttle = 1.0f;
        flyState.vz = 1.0;

        VehicleControlInput bankRight = new VehicleControlInput(0, 1.0f, 1.0f, 0, 0, -5.0f, false);
        for (int t = 0; t < 40; t++) {
            VehiclePhysicsEngine.step(talon, flyState, bankRight, true);
        }
        assertFalse(flyState.stalling, "Fast jet should not stall");
        assertTrue(flyState.totalSpeed() > 1.2, "Jet should accelerate at full throttle");
        assertTrue(flyState.roll > 10.0f, "Jet should bank right");
        assertNotEquals(0.0f, flyState.yaw, "Banking should induce a turn");
    }

    @Test
    void planeAcceleratesFromStandstillOnRunwayAndTakesOff() {
        VehicleDefinition talon = VehicleDataRegistry.getVehicle("f16s_talon").orElseThrow();
        VehiclePhysicsState s = new VehiclePhysicsState();
        s.fuel = talon.maxFuel();
        s.engineOn = true;
        s.onGround = true;
        s.landingGear = true;

        // Pilot holds W / Space and pulls mouse gently up (-12 deg)
        VehicleControlInput takeoff = new VehicleControlInput(1.0f, 0.0f, 1.0f, 0.0f, 0.0f, -12.0f, false);
        for (int t = 0; t < 35; t++) {
            VehiclePhysicsEngine.step(talon, s, takeoff, true);
            if (s.vy > 0.02) {
                s.onGround = false;
            }
        }

        assertTrue(s.throttle > 0.9f, "Jet throttle should spool up rapidly");
        assertTrue(s.horizontalSpeed() > 0.6, "Jet must accelerate down the runway from standstill");
        assertFalse(s.onGround, "Jet should achieve liftoff when pulling up at takeoff speed");
        assertTrue(s.vy > 0.0, "Jet should be climbing after takeoff");
    }

    @Test
    void planeRemainsCompletelyStillWhenParkedOnGround() {
        VehicleDefinition badger = VehicleDataRegistry.getVehicle("a10c_badger").orElseThrow();
        VehiclePhysicsState s = new VehiclePhysicsState();
        s.fuel = badger.maxFuel();
        s.engineOn = true;
        s.onGround = true;
        s.pitch = 6.0f;
        s.roll = -4.0f;
        s.vx = 0.005;

        for (int t = 0; t < 40; t++) {
            VehiclePhysicsEngine.step(badger, s, VehicleControlInput.IDLE, false);
        }

        assertFalse(s.stalling, "Parked plane must never report stall on ground");
        assertEquals(0.0f, s.pitch, 1e-4f, "Parked plane pitch should settle cleanly to 0 without vibrating");
        assertEquals(0.0f, s.roll, 1e-4f, "Parked plane roll should settle cleanly to 0");
        assertEquals(0.0, s.vx, 1e-6);
        assertEquals(0.0, s.vy, 1e-6);
        assertEquals(0.0, s.vz, 1e-6);
    }

    @Test
    void tankDrivesAndSlewsTurretIndependently() {
        VehicleDefinition bastion = VehicleDataRegistry.getVehicle("mbt1a_bastion").orElseThrow();
        VehiclePhysicsState s = new VehiclePhysicsState();
        s.fuel = bastion.maxFuel();
        s.engineOn = true;
        s.onGround = true;

        VehicleControlInput driveAndAim = new VehicleControlInput(1.0f, 0.0f, 0.0f, 0.0f, 90.0f, -15.0f, false);
        for (int t = 0; t < 25; t++) {
            VehiclePhysicsEngine.step(bastion, s, driveAndAim, true);
        }

        assertTrue(s.horizontalSpeed() > 0.15, "Tank should drive forward");
        assertEquals(0.0f, s.yaw, 0.01f, "Hull yaw should stay straight when not steering");
        assertTrue(s.turretYaw > 80.0f, "Independent turret should slew toward 90 deg");
        assertTrue(s.turretPitch < -10.0f, "Main gun barrel should elevate toward -15 deg");
    }

    @Test
    void staticTurretRemainsAnchoredWhileTrackingHighElevation() {
        VehicleDefinition sentry = VehicleDataRegistry.getVehicle("aa163_sentry").orElseThrow();
        VehiclePhysicsState s = new VehiclePhysicsState();
        s.fuel = sentry.maxFuel();
        s.engineOn = true;
        s.onGround = true;

        VehicleControlInput aimUp = new VehicleControlInput(1.0f, 1.0f, 1.0f, 0, 140.0f, -70.0f, true);
        for (int t = 0; t < 20; t++) {
            VehiclePhysicsEngine.step(sentry, s, aimUp, true);
        }

        assertEquals(0.0, s.vx, 1e-6);
        assertEquals(0.0, s.vz, 1e-6);
        assertTrue(s.turretYaw > 120.0f, "AA turret should rotate toward target yaw");
        assertTrue(s.turretPitch < -60.0f, "AA turret should elevate steeply toward airborne targets");
    }
}
