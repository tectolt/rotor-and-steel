package com.rotorandsteel.item;

import com.rotorandsteel.data.VehicleDataRegistry;
import com.rotorandsteel.data.VehicleDefinition;
import com.rotorandsteel.entity.VehicleEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Deploys a VehicleEntity into the world when right-clicked on a block.
 * Preserves custom vehicleId (for datapack vehicles), saved health, and saved fuel when packed via Wrench.
 */
public class VehicleSpawnItem extends Item {
    private final String defaultVehicleId;

    public VehicleSpawnItem(String defaultVehicleId, Properties properties) {
        super(properties);
        this.defaultVehicleId = defaultVehicleId;
    }

    public String getVehicleId(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null) {
            CompoundTag tag = data.copyTag();
            if (tag.contains("VehicleId")) {
                return tag.getString("VehicleId");
            }
        }
        return defaultVehicleId;
    }

    public static ItemStack createPackedStack(Item item, float health, float fuel) {
        return createPackedStack(null, item, health, fuel);
    }

    public static ItemStack createPackedStack(String vehicleId, Item item, float health, float fuel) {
        ItemStack stack = new ItemStack(item);
        CompoundTag tag = new CompoundTag();
        if (vehicleId != null && !vehicleId.isBlank()) {
            tag.putString("VehicleId", vehicleId);
        }
        tag.putFloat("SavedHealth", health);
        tag.putFloat("SavedFuel", fuel);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    public static ItemStack createCustomVehicleStack(Item item, String vehicleId) {
        ItemStack stack = new ItemStack(item);
        CompoundTag tag = new CompoundTag();
        tag.putString("VehicleId", vehicleId);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        ItemStack stack = context.getItemInHand();
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        BlockPos clicked = context.getClickedPos();
        Direction face = context.getClickedFace();
        Vec3 spawnPos = Vec3.atBottomCenterOf(clicked.relative(face));

        String vehicleId = getVehicleId(stack);
        float yaw = context.getPlayer() != null ? context.getPlayer().getYRot() : 0.0f;

        VehicleEntity vehicle = VehicleEntity.create(level, vehicleId, spawnPos.x, spawnPos.y + 0.1, spawnPos.z, yaw);

        // Restore saved health/fuel if packed up with a wrench
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null) {
            CompoundTag tag = data.copyTag();
            if (tag.contains("SavedHealth")) {
                vehicle.setVehicleHealth(tag.getFloat("SavedHealth"));
            }
            if (tag.contains("SavedFuel")) {
                vehicle.setFuel(tag.getFloat("SavedFuel"));
            }
        }

        level.addFreshEntity(vehicle);
        level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z,
                SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);

        if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public Component getName(ItemStack stack) {
        String id = getVehicleId(stack);
        return VehicleDataRegistry.getVehicle(id)
                .map(def -> (Component) Component.literal(def.displayName()))
                .orElseGet(() -> super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String id = getVehicleId(stack);
        VehicleDefinition def = VehicleDataRegistry.getVehicle(id).orElse(null);
        if (def != null) {
            tooltip.add(Component.literal("Class: " + def.category().name()).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.literal(String.format("Hull: %.0f HP | Armor: %.0f | Seats: %d",
                    def.maxHealth(), def.armor(), def.getMaxPassengers())).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.literal(String.format("Fuel: %.0f | Flares: %d | Radar: %.0fm",
                    def.maxFuel(), def.maxFlares(), def.radarRange())).withStyle(ChatFormatting.GRAY));
        }

        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null) {
            CompoundTag tag = data.copyTag();
            if (tag.contains("SavedHealth") || tag.contains("SavedFuel")) {
                tooltip.add(Component.literal(String.format("Packed State: %.0f HP, %.0f Fuel",
                        tag.getFloat("SavedHealth"), tag.getFloat("SavedFuel"))).withStyle(ChatFormatting.YELLOW));
            }
        }
        tooltip.add(Component.literal("Right-click ground to deploy").withStyle(ChatFormatting.DARK_GREEN));
    }
}
