package com.rotorandsteel.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Central registry for data-driven vehicle and weapon JSON definitions.
 * Loaded on the server from datapacks (data/<namespace>/vehicles/*.json & weapons/*.json)
 * and synced to clients via SyncDefinitionsPayload.
 */
public final class VehicleDataRegistry {
    private static final Logger LOGGER = LoggerFactory.getLogger("RotorAndSteel/Data");
    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final List<String> BUILTIN_WEAPON_IDS = List.of(
            "chain_gun_30mm",
            "gau8_avenger",
            "vulcan_20mm",
            "minigun_762",
            "heavy_mg_50cal",
            "hydra_70",
            "hellfire_agm114",
            "sidewinder_aim9",
            "stinger_sam",
            "mk82_bomb",
            "cannon_120mm"
    );

    public static final List<String> BUILTIN_VEHICLE_IDS = List.of(
            "ah64_apache",
            "uh60_blackhawk",
            "f16_falcon",
            "a10_warthog",
            "m1a2_abrams",
            "m163_vulcan"
    );

    private static final Map<String, WeaponDefinition> WEAPONS = new LinkedHashMap<>();
    private static final Map<String, VehicleDefinition> VEHICLES = new LinkedHashMap<>();

    private VehicleDataRegistry() {}

    public static synchronized void clear() {
        WEAPONS.clear();
        VEHICLES.clear();
    }

    public static synchronized void registerWeapon(WeaponDefinition def) {
        WEAPONS.put(def.id(), def);
    }

    public static synchronized void registerVehicle(VehicleDefinition def) {
        VEHICLES.put(def.id(), def);
    }

    public static synchronized Optional<WeaponDefinition> getWeapon(String id) {
        return Optional.ofNullable(WEAPONS.get(id));
    }

    public static synchronized Optional<VehicleDefinition> getVehicle(String id) {
        return Optional.ofNullable(VEHICLES.get(id));
    }

    public static synchronized VehicleDefinition getVehicleOrDefault(String id) {
        VehicleDefinition def = VEHICLES.get(id);
        if (def != null) return def;
        if (VEHICLES.isEmpty()) {
            loadBundledDefaults();
            def = VEHICLES.get(id);
            if (def != null) return def;
        }
        return VEHICLES.values().stream().findFirst().orElseThrow(
                () -> new IllegalStateException("No vehicles registered in VehicleDataRegistry"));
    }

    public static synchronized Collection<WeaponDefinition> allWeapons() {
        return Collections.unmodifiableCollection(new ArrayList<>(WEAPONS.values()));
    }

    public static synchronized Collection<VehicleDefinition> allVehicles() {
        return Collections.unmodifiableCollection(new ArrayList<>(VEHICLES.values()));
    }

    public static synchronized List<String> allVehicleIds() {
        return List.copyOf(VEHICLES.keySet());
    }

    public static WeaponDefinition parseWeapon(Reader reader) {
        return GSON.fromJson(reader, WeaponDefinition.class);
    }

    public static VehicleDefinition parseVehicle(Reader reader) {
        return GSON.fromJson(reader, VehicleDefinition.class);
    }

    public static WeaponDefinition parseWeapon(String json) {
        return GSON.fromJson(json, WeaponDefinition.class);
    }

    public static VehicleDefinition parseVehicle(String json) {
        return GSON.fromJson(json, VehicleDefinition.class);
    }

    public static synchronized void loadBundledDefaults() {
        ClassLoader cl = VehicleDataRegistry.class.getClassLoader();
        for (String id : BUILTIN_WEAPON_IDS) {
            String path = "data/rotorandsteel/weapons/" + id + ".json";
            try (InputStream is = cl.getResourceAsStream(path)) {
                if (is != null) {
                    WeaponDefinition def = parseWeapon(new InputStreamReader(is, StandardCharsets.UTF_8));
                    if (def != null) {
                        WEAPONS.put(def.id(), def);
                    }
                } else {
                    LOGGER.warn("Bundled weapon definition not found: {}", path);
                }
            } catch (Exception e) {
                LOGGER.error("Failed to parse bundled weapon {}", path, e);
            }
        }
        for (String id : BUILTIN_VEHICLE_IDS) {
            String path = "data/rotorandsteel/vehicles/" + id + ".json";
            try (InputStream is = cl.getResourceAsStream(path)) {
                if (is != null) {
                    VehicleDefinition def = parseVehicle(new InputStreamReader(is, StandardCharsets.UTF_8));
                    if (def != null) {
                        VEHICLES.put(def.id(), def);
                    }
                } else {
                    LOGGER.warn("Bundled vehicle definition not found: {}", path);
                }
            } catch (Exception e) {
                LOGGER.error("Failed to parse bundled vehicle {}", path, e);
            }
        }
        // Load bundled built-in Cold War Pack (DEFAULT_ENABLED built-in resource/data pack)
        loadClasspathWeapon(cl, "resourcepacks/cold_war_pack/data/hind_pack/weapons/s8_rocket.json");
        loadClasspathVehicle(cl, "resourcepacks/cold_war_pack/data/hind_pack/vehicles/mi24_hind.json");
    }

    private static void loadClasspathWeapon(ClassLoader cl, String path) {
        try (InputStream is = cl.getResourceAsStream(path)) {
            if (is != null) {
                WeaponDefinition def = parseWeapon(new InputStreamReader(is, StandardCharsets.UTF_8));
                if (def != null) WEAPONS.put(def.id(), def);
            }
        } catch (Exception e) {
            LOGGER.error("Failed to parse bundled pack weapon {}", path, e);
        }
    }

    private static void loadClasspathVehicle(ClassLoader cl, String path) {
        try (InputStream is = cl.getResourceAsStream(path)) {
            if (is != null) {
                VehicleDefinition def = parseVehicle(new InputStreamReader(is, StandardCharsets.UTF_8));
                if (def != null) VEHICLES.put(def.id(), def);
            }
        } catch (Exception e) {
            LOGGER.error("Failed to parse bundled pack vehicle {}", path, e);
        }
    }

    public static synchronized String serializeAllToJson() {
        JsonObject root = new JsonObject();
        JsonObject weaponsObj = new JsonObject();
        for (Map.Entry<String, WeaponDefinition> e : WEAPONS.entrySet()) {
            weaponsObj.add(e.getKey(), GSON.toJsonTree(e.getValue()));
        }
        JsonObject vehiclesObj = new JsonObject();
        for (Map.Entry<String, VehicleDefinition> e : VEHICLES.entrySet()) {
            vehiclesObj.add(e.getKey(), GSON.toJsonTree(e.getValue()));
        }
        root.add("weapons", weaponsObj);
        root.add("vehicles", vehiclesObj);
        return GSON.toJson(root);
    }

    public static synchronized void applySyncedJson(String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        Map<String, WeaponDefinition> nextWeapons = new LinkedHashMap<>();
        Map<String, VehicleDefinition> nextVehicles = new LinkedHashMap<>();

        if (root.has("weapons")) {
            JsonObject wObj = root.getAsJsonObject("weapons");
            for (Map.Entry<String, JsonElement> entry : wObj.entrySet()) {
                WeaponDefinition def = GSON.fromJson(entry.getValue(), WeaponDefinition.class);
                if (def != null) nextWeapons.put(def.id(), def);
            }
        }
        if (root.has("vehicles")) {
            JsonObject vObj = root.getAsJsonObject("vehicles");
            for (Map.Entry<String, JsonElement> entry : vObj.entrySet()) {
                VehicleDefinition def = GSON.fromJson(entry.getValue(), VehicleDefinition.class);
                if (def != null) nextVehicles.put(def.id(), def);
            }
        }
        if (!nextWeapons.isEmpty()) {
            WEAPONS.clear();
            WEAPONS.putAll(nextWeapons);
        }
        if (!nextVehicles.isEmpty()) {
            VEHICLES.clear();
            VEHICLES.putAll(nextVehicles);
        }
        LOGGER.info("Synced {} weapons and {} vehicles from server.", WEAPONS.size(), VEHICLES.size());
    }
}
