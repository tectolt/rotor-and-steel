package com.rotorandsteel.registry;

import com.rotorandsteel.RotorAndSteelMod;
import com.rotorandsteel.data.VehicleDataRegistry;
import com.rotorandsteel.data.VehicleDefinition;
import com.rotorandsteel.item.AmmoBoxItem;
import com.rotorandsteel.item.FuelCanItem;
import com.rotorandsteel.item.HangarTabletItem;
import com.rotorandsteel.item.VehicleSpawnItem;
import com.rotorandsteel.item.WrenchItem;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ModItems {
    private ModItems() {}

    public static final Item HANGAR_TABLET = register("hangar_tablet", new HangarTabletItem(new Item.Properties().stacksTo(1)));
    public static final Item WRENCH = register("wrench", new WrenchItem(new Item.Properties().stacksTo(1)));
    public static final Item FUEL_CAN = register("fuel_can", new FuelCanItem(new Item.Properties().durability(4)));
    public static final Item AMMO_BOX = register("ammo_box", new AmmoBoxItem(new Item.Properties().stacksTo(16)));

    public static final Item RH64_KESTREL = register("rh64_kestrel", new VehicleSpawnItem("rh64_kestrel", new Item.Properties().stacksTo(1)));
    public static final Item UH60_IRONHAWK = register("uh60_ironhawk", new VehicleSpawnItem("uh60_ironhawk", new Item.Properties().stacksTo(1)));
    public static final Item F16S_TALON = register("f16s_talon", new VehicleSpawnItem("f16s_talon", new Item.Properties().stacksTo(1)));
    public static final Item A10C_BADGER = register("a10c_badger", new VehicleSpawnItem("a10c_badger", new Item.Properties().stacksTo(1)));
    public static final Item MBT1A_BASTION = register("mbt1a_bastion", new VehicleSpawnItem("mbt1a_bastion", new Item.Properties().stacksTo(1)));
    public static final Item AA163_SENTRY = register("aa163_sentry", new VehicleSpawnItem("aa163_sentry", new Item.Properties().stacksTo(1)));
    public static final Item CUSTOM_VEHICLE = register("custom_vehicle", new VehicleSpawnItem("rh64_kestrel", new Item.Properties().stacksTo(1)));

    private static final Map<String, Item> BUILTIN_SPAWN_ITEMS = new LinkedHashMap<>();

    static {
        BUILTIN_SPAWN_ITEMS.put("rh64_kestrel", RH64_KESTREL);
        BUILTIN_SPAWN_ITEMS.put("uh60_ironhawk", UH60_IRONHAWK);
        BUILTIN_SPAWN_ITEMS.put("f16s_talon", F16S_TALON);
        BUILTIN_SPAWN_ITEMS.put("a10c_badger", A10C_BADGER);
        BUILTIN_SPAWN_ITEMS.put("mbt1a_bastion", MBT1A_BASTION);
        BUILTIN_SPAWN_ITEMS.put("aa163_sentry", AA163_SENTRY);
    }

    public static final CreativeModeTab ROTORANDSTEEL_TAB = Registry.register(
            BuiltInRegistries.CREATIVE_MODE_TAB,
            RotorAndSteelMod.id("rotorandsteel_tab"),
            FabricItemGroup.builder()
                    .title(Component.translatable("itemGroup.rotorandsteel.main"))
                    .icon(() -> new ItemStack(RH64_KESTREL))
                    .displayItems((params, output) -> {
                        output.accept(HANGAR_TABLET);
                        output.accept(WRENCH);
                        output.accept(FUEL_CAN);
                        output.accept(AMMO_BOX);
                        output.accept(RH64_KESTREL);
                        output.accept(UH60_IRONHAWK);
                        output.accept(F16S_TALON);
                        output.accept(A10C_BADGER);
                        output.accept(MBT1A_BASTION);
                        output.accept(AA163_SENTRY);
                        // Also include any custom datapack vehicles automatically!
                        for (VehicleDefinition def : VehicleDataRegistry.allVehicles()) {
                            if (!BUILTIN_SPAWN_ITEMS.containsKey(def.id())) {
                                output.accept(VehicleSpawnItem.createCustomVehicleStack(CUSTOM_VEHICLE, def.id()));
                            }
                        }
                    })
                    .build()
    );

    public static Item getVehicleSpawnItem(String vehicleId) {
        return BUILTIN_SPAWN_ITEMS.getOrDefault(vehicleId, CUSTOM_VEHICLE);
    }

    public static ItemStack createStackForVehicle(String vehicleId) {
        Item item = BUILTIN_SPAWN_ITEMS.get(vehicleId);
        if (item != null) {
            return new ItemStack(item);
        }
        return VehicleSpawnItem.createCustomVehicleStack(CUSTOM_VEHICLE, vehicleId);
    }

    private static Item register(String name, Item item) {
        return Registry.register(BuiltInRegistries.ITEM, RotorAndSteelMod.id(name), item);
    }

    public static void register() {
        // Static initialization triggers registration
    }
}
