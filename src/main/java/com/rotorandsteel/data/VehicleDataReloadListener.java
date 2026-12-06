package com.rotorandsteel.data;

import com.rotorandsteel.RotorAndSteelMod;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Reloads data-driven weapon and vehicle definitions from all active datapacks:
 *   data/<namespace>/weapons/*.json
 *   data/<namespace>/vehicles/*.json
 */
public class VehicleDataReloadListener implements SimpleSynchronousResourceReloadListener {
    private static final Logger LOGGER = LoggerFactory.getLogger("RotorAndSteel/Reload");
    public static final ResourceLocation ID = RotorAndSteelMod.id("vehicle_data");

    @Override
    public ResourceLocation getFabricId() {
        return ID;
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        VehicleDataRegistry.clear();
        int weaponCount = 0;
        int vehicleCount = 0;

        Map<ResourceLocation, Resource> weaponResources =
                manager.listResources("weapons", loc -> loc.getPath().endsWith(".json"));
        for (Map.Entry<ResourceLocation, Resource> entry : weaponResources.entrySet()) {
            try (var is = entry.getValue().open();
                 var reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                WeaponDefinition def = VehicleDataRegistry.parseWeapon(reader);
                if (def != null) {
                    VehicleDataRegistry.registerWeapon(def);
                    weaponCount++;
                }
            } catch (Exception e) {
                LOGGER.error("Failed to load weapon definition {}", entry.getKey(), e);
            }
        }

        Map<ResourceLocation, Resource> vehicleResources =
                manager.listResources("vehicles", loc -> loc.getPath().endsWith(".json"));
        for (Map.Entry<ResourceLocation, Resource> entry : vehicleResources.entrySet()) {
            try (var is = entry.getValue().open();
                 var reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                VehicleDefinition def = VehicleDataRegistry.parseVehicle(reader);
                if (def != null) {
                    VehicleDataRegistry.registerVehicle(def);
                    vehicleCount++;
                }
            } catch (Exception e) {
                LOGGER.error("Failed to load vehicle definition {}", entry.getKey(), e);
            }
        }

        if (weaponCount == 0 || vehicleCount == 0) {
            VehicleDataRegistry.loadBundledDefaults();
        }
        LOGGER.info("Loaded {} weapon definitions and {} vehicle definitions.",
                VehicleDataRegistry.allWeapons().size(),
                VehicleDataRegistry.allVehicles().size());
    }
}
