package com.rotorandsteel;

import com.rotorandsteel.command.RotorAndSteelCommands;
import com.rotorandsteel.data.VehicleDataRegistry;
import com.rotorandsteel.data.VehicleDataReloadListener;
import com.rotorandsteel.network.RotorAndSteelNetworking;
import com.rotorandsteel.registry.ModEntities;
import com.rotorandsteel.registry.ModItems;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RotorAndSteelMod implements ModInitializer {
    public static final String MOD_ID = "rotorandsteel";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        LOGGER.info("Initializing Rotor & Steel MCHeli-style Tactical Vehicle Mod...");

        // Load bundled JSON vehicle & weapon definitions immediately so creative tabs/tooltips work
        VehicleDataRegistry.loadBundledDefaults();

        // Register Entities, Items, Creative Tab, and Networking
        ModEntities.register();
        ModItems.register();
        RotorAndSteelNetworking.registerPayloadsAndServerReceivers();

        // Register datapack reload listener for custom JSON vehicle & weapon packs
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new VehicleDataReloadListener());

        // Sync definitions to all connected players after /reload
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
            if (success) {
                RotorAndSteelNetworking.syncAllPlayers(server);
            }
        });

        // Register /rotorandsteel commands
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                RotorAndSteelCommands.register(dispatcher));

        LOGGER.info("Rotor & Steel ready: {} vehicles, {} weapons loaded.",
                VehicleDataRegistry.allVehicles().size(),
                VehicleDataRegistry.allWeapons().size());
    }
}
