package com.rotorandsteel;

import com.rotorandsteel.data.ObjMeshParser;
import com.rotorandsteel.data.VehicleDataRegistry;
import com.rotorandsteel.data.VehicleDefinition;
import com.rotorandsteel.data.WeaponDefinition;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class CustomPackAndObjTest {

    @Test
    void parsesExampleMi24HindCustomVehicleAndWeaponPack() throws Exception {
        Path packRoot = Path.of("examples/mi24-hind-custom-pack");
        assertTrue(Files.exists(packRoot.resolve("pack.mcmeta")));

        String weaponJson = Files.readString(packRoot.resolve("data/hind_pack/weapons/s8_rocket.json"));
        WeaponDefinition s8 = VehicleDataRegistry.parseWeapon(weaponJson);
        assertEquals("s8_rocket", s8.id());
        assertEquals(20, s8.magazineSize());

        String vehicleJson = Files.readString(packRoot.resolve("data/hind_pack/vehicles/mi24_hind.json"));
        VehicleDefinition hind = VehicleDataRegistry.parseVehicle(vehicleJson);
        assertEquals("mi24_hind", hind.id());
        assertEquals("Cold War Pack", hind.packName());
        assertFalse(hind.isBuiltIn());
        assertTrue(hind.hasCustomTexture());
        assertTrue(hind.hasCustomObj());
        assertEquals("hind_pack:textures/vehicles/mi24_hind.png", hind.texture());
        assertNotNull(hind.objParts());
        assertTrue(hind.objParts().hasBody());
        assertTrue(hind.objParts().hasMainRotor());
        assertTrue(hind.objParts().hasTailRotor());
        assertEquals(4, hind.getMaxPassengers());
    }

    @Test
    void parsesExampleMi24ObjMeshesWithUvsAndSmoothNormals() throws Exception {
        Path bodyPath = Path.of("examples/mi24-hind-custom-pack/assets/hind_pack/models/vehicles/mi24_hind_body.obj");
        try (BufferedReader br = Files.newBufferedReader(bodyPath)) {
            ObjMeshParser.ParsedObjMesh mesh = ObjMeshParser.parse(br);
            assertFalse(mesh.vertices().isEmpty());
            assertTrue(mesh.hasUvs(), "Mi-24V OBJ must include vt texture coordinates");
            assertTrue(mesh.triangles().size() >= 1000, "Upgraded high-poly Mi-24V mesh must have >= 1000 triangles");
            assertFalse(mesh.normals().isEmpty(), "Mi-24V mesh must have vertex normals");
            boolean hasGlass = false, hasHull = false, hasGlow = false;
            for (int m : mesh.triangleMaterials()) {
                if (m == ObjMeshParser.MAT_GLASS) hasGlass = true;
                if (m == ObjMeshParser.MAT_HULL) hasHull = true;
                if (m == ObjMeshParser.MAT_GLOW) hasGlow = true;
            }
            assertTrue(hasHull && hasGlass && hasGlow, "Mi-24V Hind should include hull, canopy glass, and cockpit glow materials");
        }
    }

    @Test
    void allBuiltInVehiclesHaveValidHighPolyObjModelsAndLiveries() throws Exception {
        Path vehiclesDir = Path.of("src/main/resources/data/rotorandsteel/vehicles");
        Path assetsRoot = Path.of("src/main/resources/assets");
        int checkedVehicles = 0;
        int totalTris = 0;

        try (var stream = Files.list(vehiclesDir)) {
            for (Path jsonPath : stream.filter(p -> p.toString().endsWith(".json")).toList()) {
                VehicleDefinition def = VehicleDataRegistry.parseVehicle(Files.readString(jsonPath));
                checkedVehicles++;

                assertTrue(def.hasCustomTexture(), def.id() + " must reference a 512x512 livery texture");
                String[] texSplit = def.texture().split(":", 2);
                Path texFile = assetsRoot.resolve(texSplit[0]).resolve(texSplit[1]);
                assertTrue(Files.exists(texFile), "Missing livery texture: " + texFile);

                assertNotNull(def.objParts(), def.id() + " must define objParts");
                assertTrue(def.objParts().hasBody(), def.id() + " must define body OBJ");

                String[] parts = {
                        def.objParts().body(),
                        def.objParts().mainRotor(),
                        def.objParts().tailRotor(),
                        def.objParts().turret(),
                        def.objParts().barrel()
                };
                for (String partRef : parts) {
                    if (partRef == null || partRef.isBlank()) continue;
                    String[] sp = partRef.split(":", 2);
                    Path objFile = assetsRoot.resolve(sp[0]).resolve(sp[1]);
                    assertTrue(Files.exists(objFile), "Missing OBJ file: " + objFile);
                    try (BufferedReader br = Files.newBufferedReader(objFile)) {
                        ObjMeshParser.ParsedObjMesh mesh = ObjMeshParser.parse(br);
                        assertFalse(mesh.triangles().isEmpty(), "Empty OBJ mesh: " + objFile);
                        assertTrue(mesh.hasUvs(), "OBJ missing UVs: " + objFile);
                        assertFalse(mesh.normals().isEmpty(), "OBJ missing normals: " + objFile);
                        assertEquals(mesh.triangles().size(), mesh.triangleMaterials().length);
                        totalTris += mesh.triangles().size();
                    }
                }
            }
        }
        assertEquals(6, checkedVehicles, "Expected all 6 built-in vehicles to be validated");
        assertTrue(totalTris >= 4000, "Expected high-poly CAD meshes across built-in fleet, got " + totalTris);
    }

    @Test
    void objParserSupportsNegativeIndicesAndFlipsVCoordinate() throws Exception {
        String obj = """
                v 0 0 0
                v 1 0 0
                v 1 1 0
                v 0 1 0
                vt 0.25 0.20
                vt 0.75 0.80
                f -4/-2 -3/-1 -2/-1 -1/-2
                """;
        ObjMeshParser.ParsedObjMesh mesh = ObjMeshParser.parse(new BufferedReader(new StringReader(obj)));
        assertEquals(4, mesh.vertices().size());
        assertEquals(2, mesh.triangles().size());
        // V coordinate should be flipped (1.0 - 0.20 = 0.80)
        assertEquals(0.80f, mesh.uvs().get(0)[1], 1e-4f);
        assertEquals(0.20f, mesh.uvs().get(1)[1], 1e-4f);
    }

    @Test
    void allCustomSoundsAndWeaponSoundIdsExist() throws Exception {
        Path soundsJsonPath = Path.of("src/main/resources/assets/rotorandsteel/sounds.json");
        assertTrue(Files.exists(soundsJsonPath), "sounds.json must exist");
        String soundsJson = Files.readString(soundsJsonPath);

        Path soundsDir = Path.of("src/main/resources/assets/rotorandsteel/sounds");
        String[] expectedOggs = {
                "engine_heli_rotor.ogg", "engine_jet_turbine.ogg", "engine_tank_diesel.ogg",
                "weapon_gau8_brrrt.ogg", "weapon_vulcan_20mm.ogg", "weapon_chaingun_30mm.ogg",
                "weapon_minigun_762.ogg", "weapon_heavy_mg_50cal.ogg", "weapon_cannon_120mm.ogg",
                "weapon_rocket_launch.ogg", "weapon_missile_launch.ogg", "weapon_bomb_release.ogg",
                "weapon_flare_pop.ogg", "ui_lock_tone.ogg"
        };
        for (String ogg : expectedOggs) {
            Path p = soundsDir.resolve(ogg);
            assertTrue(Files.exists(p) && Files.size(p) > 500, "Valid Ogg audio asset missing: " + p);
        }

        VehicleDataRegistry.clear();
        VehicleDataRegistry.loadBundledDefaults();
        for (WeaponDefinition w : VehicleDataRegistry.allWeapons()) {
            assertTrue(w.soundId().startsWith("rotorandsteel:"), w.id() + " should use custom rotorandsteel sound");
            String key = w.soundId().substring("rotorandsteel:".length());
            assertTrue(soundsJson.contains("\"" + key + "\""), "sounds.json missing entry for " + w.soundId());
        }
    }
}
