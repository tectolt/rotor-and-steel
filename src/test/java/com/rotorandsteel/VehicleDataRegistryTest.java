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
        assertEquals(7, VehicleDataRegistry.allVehicles().size());
        assertEquals(12, VehicleDataRegistry.allWeapons().size());

        assertTrue(VehicleDataRegistry.getVehicle("ah64_apache").isPresent());
        assertTrue(VehicleDataRegistry.getVehicle("uh60_blackhawk").isPresent());
        assertTrue(VehicleDataRegistry.getVehicle("f16_falcon").isPresent());
        assertTrue(VehicleDataRegistry.getVehicle("a10_warthog").isPresent());
        assertTrue(VehicleDataRegistry.getVehicle("m1a2_abrams").isPresent());
        assertTrue(VehicleDataRegistry.getVehicle("m163_vulcan").isPresent());
        assertTrue(VehicleDataRegistry.getVehicle("mi24_hind").isPresent());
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
        assertEquals(7, VehicleDataRegistry.allVehicles().size());
        assertEquals(12, VehicleDataRegistry.allWeapons().size());

        WeaponDefinition hellfire = VehicleDataRegistry.getWeapon("hellfire_agm114").orElseThrow();
        assertTrue(hellfire.requiresLockOn());
        assertTrue(hellfire.explosionPower() > 0);
        assertTrue(hellfire.breakBlocks());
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
