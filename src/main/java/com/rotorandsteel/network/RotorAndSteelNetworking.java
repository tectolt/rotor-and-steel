package com.rotorandsteel.network;

import com.rotorandsteel.data.VehicleDataRegistry;
import com.rotorandsteel.entity.VehicleEntity;
import com.rotorandsteel.registry.ModItems;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class RotorAndSteelNetworking {
    private RotorAndSteelNetworking() {}

    public static void registerPayloadsAndServerReceivers() {
        PayloadTypeRegistry.playC2S().register(VehicleControlPayload.TYPE, VehicleControlPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(VehicleActionPayload.TYPE, VehicleActionPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(HangarSpawnPayload.TYPE, HangarSpawnPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncDefinitionsPayload.TYPE, SyncDefinitionsPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(VehicleControlPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> {
                Entity entity = player.level().getEntity(payload.vehicleEntityId());
                if (entity instanceof VehicleEntity vehicle && vehicle.hasPassenger(player)) {
                    vehicle.receiveControlInput(player, payload.toInput());
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(VehicleActionPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> {
                Entity entity = player.level().getEntity(payload.vehicleEntityId());
                if (entity instanceof VehicleEntity vehicle && vehicle.hasPassenger(player)) {
                    vehicle.handleAction(player, payload.action());
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(HangarSpawnPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> {
                if (!player.getAbilities().instabuild && !player.hasPermissions(2)) {
                    player.displayClientMessage(Component.literal("Requires Creative mode or OP permissions to deploy from Hangar.")
                            .withStyle(ChatFormatting.RED), true);
                    return;
                }
                var optDef = VehicleDataRegistry.getVehicle(payload.vehicleId());
                if (optDef.isEmpty()) return;

                if (payload.spawnInWorld()) {
                    Vec3 forward = player.getLookAngle().multiply(1, 0, 1).normalize().scale(5.5);
                    Vec3 pos = player.position().add(forward);
                    VehicleEntity vehicle = VehicleEntity.create(player.level(), payload.vehicleId(), pos.x, pos.y + 0.5, pos.z, player.getYRot());
                    player.level().addFreshEntity(vehicle);
                    player.displayClientMessage(Component.literal("Deployed " + optDef.get().displayName() + " ahead of you!")
                            .withStyle(ChatFormatting.GREEN), true);
                } else {
                    ItemStack stack = ModItems.createStackForVehicle(payload.vehicleId());
                    if (!player.getInventory().add(stack)) {
                        player.drop(stack, false);
                    }
                    player.displayClientMessage(Component.literal("Received " + optDef.get().displayName() + " blueprint!")
                            .withStyle(ChatFormatting.AQUA), true);
                }
            });
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            String json = VehicleDataRegistry.serializeAllToJson();
            ServerPlayNetworking.send(handler.getPlayer(), new SyncDefinitionsPayload(json));
        });
    }

    public static void syncAllPlayers(MinecraftServer server) {
        String json = VehicleDataRegistry.serializeAllToJson();
        SyncDefinitionsPayload payload = new SyncDefinitionsPayload(json);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, payload);
        }
    }
}
