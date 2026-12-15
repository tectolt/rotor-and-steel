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
    void parsesCustomPackVehicleAndWeaponJsonDefinitions() {
        String weaponJson = """
                {
                  "id": "custom_rocket",
                  "displayName": "Custom Rocket",
                  "type": "ROCKET",
                  "damage": 20.0,
                  "explosionPower": 3.0,
                  "breakBlocks": true,
                  "magazineSize": 16
                }
                """;
        WeaponDefinition w = VehicleDataRegistry.parseWeapon(weaponJson);
        assertEquals("custom_rocket", w.id());
        assertEquals(16, w.magazineSize());
        assertTrue(w.breakBlocks());

        String vehicleJson = """
                {
                  "id": "custom_gunship",
                  "displayName": "Custom Gunship",
                  "category": "HELICOPTER",
                  "packName": "Community Pack",
                  "texture": "my_pack:textures/vehicles/custom_gunship.png",
                  "objParts": {
                    "body": "my_pack:models/vehicles/custom_body.obj",
                    "mainRotor": "my_pack:models/vehicles/custom_rotor.obj"
                  }
                }
                """;
        VehicleDefinition v = VehicleDataRegistry.parseVehicle(vehicleJson);
        assertEquals("custom_gunship", v.id());
        assertEquals("Community Pack", v.packName());
        assertFalse(v.isBuiltIn());
        assertTrue(v.hasCustomTexture());
        assertTrue(v.hasCustomObj());
        assertTrue(v.objParts().hasBody());
        assertTrue(v.objParts().hasMainRotor());
    }

    @Test
    void objParserParsesAllMaterialGroups() throws Exception {
        String obj = """
                v 0 0 0
                v 1 0 0
                v 0 1 0
                vt 0 0
                vt 1 0
                vt 0 1
                usemtl hull
                f 1/1 2/2 3/3
                usemtl metal
                f 1/1 2/2 3/3
                usemtl glass
                f 1/1 2/2 3/3
                usemtl glow
                f 1/1 2/2 3/3
                usemtl hud
                f 1/1 2/2 3/3
                """;
        ObjMeshParser.ParsedObjMesh mesh = ObjMeshParser.parse(new BufferedReader(new StringReader(obj)));
        assertEquals(5, mesh.triangles().size());
        assertArrayEquals(new int[]{
                ObjMeshParser.MAT_HULL,
                ObjMeshParser.MAT_METAL,
                ObjMeshParser.MAT_GLASS,
                ObjMeshParser.MAT_GLOW,
                ObjMeshParser.MAT_HUD
        }, mesh.triangleMaterials());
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
                "weapon_rotary_30mm.ogg", "weapon_rotary_20mm.ogg", "weapon_chaingun_30mm.ogg",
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
