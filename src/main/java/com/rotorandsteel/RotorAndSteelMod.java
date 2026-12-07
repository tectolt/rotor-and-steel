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
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.level.GameRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RotorAndSteelMod implements ModInitializer {
    public static final String MOD_ID = "rotorandsteel";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final GameRules.Key<GameRules.BooleanValue> RULE_EXPLOSION_BLOCK_DAMAGE =
            GameRuleRegistry.register("vehicleExplosionBlockDamage", GameRules.Category.MISC,
                    GameRuleFactory.createBooleanRule(true));

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        LOGGER.info("Initializing Rotor & Steel MCHeli-style Tactical Vehicle Mod...");

        // Load bundled JSON vehicle & weapon definitions immediately so creative tabs/tooltips work
        VehicleDataRegistry.loadBundledDefaults();

        // Register built-in Cold War Pack (Mi-24V Hind OBJ + camo skin + JSON data) enabled by default!
        FabricLoader.getInstance().getModContainer(MOD_ID).ifPresent(container -> {
            boolean ok = ResourceManagerHelper.registerBuiltinResourcePack(
                    id("cold_war_pack"),
                    container,
                    Component.literal("Rotor & Steel: Cold War Pack"),
                    ResourcePackActivationType.DEFAULT_ENABLED
            );
            LOGGER.info("Registered built-in resource/data pack 'cold_war_pack' (success={}).", ok);
        });

        // Register Entities, Items, Sounds, Creative Tab, and Networking
        ModEntities.register();
        ModItems.register();
        com.rotorandsteel.registry.ModSounds.register();
        RotorAndSteelNetworking.registerPayloadsAndServerReceivers();

        // Register datapack reload listener for custom JSON vehicle & weapon packs
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new VehicleDataReloadListener());

        // Sync definitions to all connected players after /reload
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
            if (success) {
                RotorAndSteelNetworking.syncAllPlayers(server);
            }
        });

        // Register /rotorandsteel and /rs commands
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                RotorAndSteelCommands.register(dispatcher));

        LOGGER.info("Rotor & Steel ready: {} vehicles, {} weapons loaded.",
                VehicleDataRegistry.allVehicles().size(),
                VehicleDataRegistry.allWeapons().size());
    }
}
