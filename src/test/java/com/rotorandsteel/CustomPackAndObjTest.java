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
    void parsesExampleMi24ObjMeshesWithUvsAndAutoNormals() throws Exception {
        Path bodyPath = Path.of("examples/mi24-hind-custom-pack/assets/hind_pack/models/vehicles/mi24_hind_body.obj");
        try (BufferedReader br = Files.newBufferedReader(bodyPath)) {
            ObjMeshParser.ParsedObjMesh mesh = ObjMeshParser.parse(br);
            assertFalse(mesh.vertices().isEmpty());
            assertTrue(mesh.hasUvs(), "Example OBJ must include vt texture coordinates");
            assertEquals(8 * 6 * 2, mesh.triangles().size(), "8 boxes * 6 quads * 2 tris = 96 triangles");
            assertFalse(mesh.normals().isEmpty(), "Missing vn should auto-generate face normals");
        }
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
}
