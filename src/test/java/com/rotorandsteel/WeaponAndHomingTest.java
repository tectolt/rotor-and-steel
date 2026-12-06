package com.rotorandsteel;

import com.rotorandsteel.data.VehicleDataRegistry;
import com.rotorandsteel.data.WeaponDefinition;
import com.rotorandsteel.physics.HomingGuidance;
import com.rotorandsteel.physics.WeaponSlotState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WeaponAndHomingTest {

    @BeforeAll
    static void init() {
        VehicleDataRegistry.clear();
        VehicleDataRegistry.loadBundledDefaults();
    }

    @Test
    void weaponSlotConsumesAmmoReloadsAndResupplies() {
        WeaponDefinition stinger = VehicleDataRegistry.getWeapon("stinger_sam").orElseThrow();
        WeaponSlotState slot = new WeaponSlotState(stinger);
        assertEquals(stinger.magazineSize(), slot.getAmmo());

        // Drain full magazine
        for (int i = 0; i < stinger.magazineSize(); i++) {
            assertTrue(slot.canFire());
            assertTrue(slot.consumeShot(stinger));
            // Wait out fire interval
            for (int t = 0; t < stinger.fireIntervalTicks(); t++) {
                if (!slot.isReloading()) slot.tick(stinger);
            }
        }

        assertEquals(0, slot.getAmmo());
        assertTrue(slot.isReloading(), "Empty magazine should automatically begin reloading");
        assertFalse(slot.canFire());

        // Tick through reload
        for (int t = 0; t < stinger.reloadTicks(); t++) {
            slot.tick(stinger);
        }
        assertFalse(slot.isReloading());
        assertEquals(stinger.magazineSize(), slot.getAmmo());
        assertTrue(slot.canFire());
    }

    @Test
    void homingMissileSteersTowardTargetRespectingTurnRate() {
        double[] vel = {0.0, 0.0, 2.0}; // moving +Z at speed 2.0
        double[] targetDelta = {20.0, 0.0, 0.0}; // target directly to +X (90 deg turn needed)

        double[] next = HomingGuidance.steerVelocity(
                vel[0], vel[1], vel[2],
                targetDelta[0], targetDelta[1], targetDelta[2],
                2.0, 15.0f);

        double speed = Math.sqrt(next[0] * next[0] + next[1] * next[1] + next[2] * next[2]);
        assertEquals(2.0, speed, 1e-4, "Cruise speed should be preserved");
        assertTrue(next[0] > 0.4, "Missile should begin turning toward +X");
        assertTrue(next[2] > 1.8, "Turn should be clamped to 15 degrees per tick");
    }

    @Test
    void lockConeValidationChecksAngleAndRange() {
        // Looking along +Z (0, 0, 1)
        assertTrue(HomingGuidance.isWithinLockCone(0, 0, 1, 5, 0, 50, 100.0, 20.0f));
        // Outside cone (directly sideways +X)
        assertFalse(HomingGuidance.isWithinLockCone(0, 0, 1, 50, 0, 0, 100.0, 20.0f));
        // Beyond max range
        assertFalse(HomingGuidance.isWithinLockCone(0, 0, 1, 0, 0, 150, 100.0, 20.0f));
    }
}
