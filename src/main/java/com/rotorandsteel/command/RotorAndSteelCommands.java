package com.rotorandsteel.command;

import com.rotorandsteel.data.VehicleDataRegistry;
import com.rotorandsteel.data.VehicleDefinition;
import com.rotorandsteel.entity.VehicleEntity;
import com.rotorandsteel.registry.ModItems;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class RotorAndSteelCommands {
    private RotorAndSteelCommands() {}

    private static final SuggestionProvider<CommandSourceStack> VEHICLE_SUGGESTIONS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(VehicleDataRegistry.allVehicleIds(), builder);

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root = dispatcher.register(Commands.literal("rotorandsteel")
                .then(Commands.literal("list")
                        .executes(ctx -> {
                            ctx.getSource().sendSuccess(() -> Component.literal("=== Rotor & Steel Registered Vehicles ===")
                                    .withStyle(ChatFormatting.GOLD), false);
                            for (VehicleDefinition def : VehicleDataRegistry.allVehicles()) {
                                ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                                        " - %s (%s) [%s | %.0f HP | %d seats]",
                                        def.id(), def.displayName(), def.category().name(),
                                        def.maxHealth(), def.getMaxPassengers()
                                )).withStyle(ChatFormatting.GREEN), false);
                            }
                            return VehicleDataRegistry.allVehicles().size();
                        }))
                .then(Commands.literal("spawn")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("vehicleId", StringArgumentType.word())
                                .suggests(VEHICLE_SUGGESTIONS)
                                .executes(ctx -> {
                                    String id = StringArgumentType.getString(ctx, "vehicleId");
                                    if (VehicleDataRegistry.getVehicle(id).isEmpty()) {
                                        ctx.getSource().sendFailure(Component.literal("Unknown vehicle ID: " + id));
                                        return 0;
                                    }
                                    Vec3 pos = ctx.getSource().getPosition();
                                    float yaw = ctx.getSource().getRotation().y;
                                    VehicleEntity vehicle = VehicleEntity.create(ctx.getSource().getLevel(), id, pos.x, pos.y + 0.5, pos.z, yaw);
                                    ctx.getSource().getLevel().addFreshEntity(vehicle);
                                    ctx.getSource().sendSuccess(() -> Component.literal("Spawned " + vehicle.getDefinition().displayName())
                                            .withStyle(ChatFormatting.GREEN), true);
                                    return 1;
                                })))
                .then(Commands.literal("give")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("vehicleId", StringArgumentType.word())
                                .suggests(VEHICLE_SUGGESTIONS)
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String id = StringArgumentType.getString(ctx, "vehicleId");
                                    if (VehicleDataRegistry.getVehicle(id).isEmpty()) {
                                        ctx.getSource().sendFailure(Component.literal("Unknown vehicle ID: " + id));
                                        return 0;
                                    }
                                    ItemStack stack = ModItems.createStackForVehicle(id);
                                    player.getInventory().add(stack);
                                    ctx.getSource().sendSuccess(() -> Component.literal("Gave " + id + " to " + player.getName().getString())
                                            .withStyle(ChatFormatting.GREEN), true);
                                    return 1;
                                })))
                .then(Commands.literal("repair")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            if (player.getVehicle() instanceof VehicleEntity v) {
                                v.setVehicleHealth(v.getDefinition().maxHealth());
                                ctx.getSource().sendSuccess(() -> Component.literal("Repaired " + v.getDefinition().displayName() + " to full HP!")
                                        .withStyle(ChatFormatting.GREEN), false);
                                return 1;
                            }
                            ctx.getSource().sendFailure(Component.literal("You must be inside a vehicle to run this command."));
                            return 0;
                        }))
                .then(Commands.literal("refuel")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            if (player.getVehicle() instanceof VehicleEntity v) {
                                v.setFuel(v.getDefinition().maxFuel());
                                ctx.getSource().sendSuccess(() -> Component.literal("Refueled " + v.getDefinition().displayName() + " to 100%!")
                                        .withStyle(ChatFormatting.GOLD), false);
                                return 1;
                            }
                            ctx.getSource().sendFailure(Component.literal("You must be inside a vehicle to run this command."));
                            return 0;
                        }))
                .then(Commands.literal("resupply")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            if (player.getVehicle() instanceof VehicleEntity v) {
                                v.resupplyAllWeapons();
                                ctx.getSource().sendSuccess(() -> Component.literal("Resupplied all weapons & flares for " + v.getDefinition().displayName() + "!")
                                        .withStyle(ChatFormatting.AQUA), false);
                                return 1;
                            }
                            ctx.getSource().sendFailure(Component.literal("You must be inside a vehicle to run this command."));
                            return 0;
                        }))
        );
        dispatcher.register(Commands.literal("rs").redirect(root));
    }
}
