package com.rotorandsteel.client;

import com.rotorandsteel.client.hud.VehicleHudOverlay;
import com.rotorandsteel.client.render.FlareEntityRenderer;
import com.rotorandsteel.client.render.ObjModelLoader;
import com.rotorandsteel.client.render.ProjectileEntityRenderer;
import com.rotorandsteel.client.render.VehicleEntityRenderer;
import com.rotorandsteel.client.ui.ClientUiConfig;
import com.rotorandsteel.client.ui.VehicleHangarScreen;
import com.rotorandsteel.data.VehicleDataRegistry;
import com.rotorandsteel.item.HangarTabletItem;
import com.rotorandsteel.network.SyncDefinitionsPayload;
import com.rotorandsteel.registry.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.PackType;

public class RotorAndSteelClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientUiConfig.load();
        RotorAndSteelKeyBindings.register();

        // Bind Hangar Tablet item right-click to open the interactive Hangar UI
        HangarTabletItem.setClientScreenOpener(() ->
                Minecraft.getInstance().setScreen(new VehicleHangarScreen()));

        // Reload custom .obj models & texture checks automatically on F3 + T
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new ObjModelLoader());

        EntityRendererRegistry.register(ModEntities.VEHICLE, VehicleEntityRenderer::new);
        EntityRendererRegistry.register(ModEntities.PROJECTILE, ProjectileEntityRenderer::new);
        EntityRendererRegistry.register(ModEntities.FLARE, FlareEntityRenderer::new);

        ClientTickEvents.END_CLIENT_TICK.register(VehicleInputHandler::onClientTick);
        ClientTickEvents.END_CLIENT_TICK.register(com.rotorandsteel.client.sound.VehicleSoundManager::onClientTick);
        HudRenderCallback.EVENT.register(VehicleHudOverlay::render);

        ClientPlayNetworking.registerGlobalReceiver(SyncDefinitionsPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    VehicleDataRegistry.applySyncedJson(payload.jsonPayload());
                    ObjModelLoader.clearCache();
                }));
    }
}
