package com.rotorandsteel;

import com.rotorandsteel.data.VehicleDataRegistry;
import com.rotorandsteel.data.SeatDefinition;
import com.rotorandsteel.data.VehicleCategory;
import com.rotorandsteel.data.VehicleDefinition;
import com.rotorandsteel.data.WeaponDefinition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VehicleDataRegistryTest {

    @BeforeEach
    void setup() {
        VehicleDataRegistry.clear();
        VehicleDataRegistry.loadBundledDefaults();
    }

    @Test
    void loadsAllBuiltInVehiclesAndWeapons() {
        assertEquals(6, VehicleDataRegistry.allVehicles().size());
        assertEquals(11, VehicleDataRegistry.allWeapons().size());

        assertTrue(VehicleDataRegistry.getVehicle("rh64_kestrel").isPresent());
        assertTrue(VehicleDataRegistry.getVehicle("uh60_ironhawk").isPresent());
        assertTrue(VehicleDataRegistry.getVehicle("f16s_talon").isPresent());
        assertTrue(VehicleDataRegistry.getVehicle("a10c_badger").isPresent());
        assertTrue(VehicleDataRegistry.getVehicle("mbt1a_bastion").isPresent());
        assertTrue(VehicleDataRegistry.getVehicle("aa163_sentry").isPresent());
    }

    @Test
    void everySeatWeaponExistsInRegistry() {
        for (VehicleDefinition vehicle : VehicleDataRegistry.allVehicles()) {
            assertFalse(vehicle.seats().isEmpty(), vehicle.id() + " must define at least 1 seat");
            for (SeatDefinition seat : vehicle.seats()) {
                for (String weaponId : seat.weaponIds()) {
                    assertTrue(VehicleDataRegistry.getWeapon(weaponId).isPresent(),
                            "Missing weapon '" + weaponId + "' referenced by vehicle " + vehicle.id());
                }
            }
        }
    }

    @Test
    void coversAllFourVehicleCategories() {
        for (VehicleCategory cat : VehicleCategory.values()) {
            boolean found = VehicleDataRegistry.allVehicles().stream()
                    .anyMatch(v -> v.category() == cat);
            assertTrue(found, "Expected at least one built-in vehicle of category " + cat);
        }
    }

    @Test
    void jsonSyncRoundTripPreservesAllDefinitions() {
        String snapshot = VehicleDataRegistry.serializeAllToJson();
        assertNotNull(snapshot);
        assertFalse(snapshot.isBlank());

        VehicleDataRegistry.clear();
        assertTrue(VehicleDataRegistry.allVehicles().isEmpty());

        VehicleDataRegistry.applySyncedJson(snapshot);
        assertEquals(6, VehicleDataRegistry.allVehicles().size());
        assertEquals(11, VehicleDataRegistry.allWeapons().size());

        WeaponDefinition spearhead = VehicleDataRegistry.getWeapon("atgm14_spearhead").orElseThrow();
        assertTrue(spearhead.requiresLockOn());
        assertTrue(spearhead.explosionPower() > 0);
        assertTrue(spearhead.breakBlocks());
    }

    @Test
    void explosiveWeaponsEnableBlockDamage() {
        for (WeaponDefinition weapon : VehicleDataRegistry.allWeapons()) {
            if (weapon.explosionPower() > 0.0f) {
                assertTrue(weapon.breakBlocks(), weapon.id() + " should have breakBlocks=true");
            } else {
                assertFalse(weapon.breakBlocks(), weapon.id() + " is kinetic and should have breakBlocks=false");
            }
        }
    }
}
