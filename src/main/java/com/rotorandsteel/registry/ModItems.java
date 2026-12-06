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

    public static final Item AH64_APACHE = register("ah64_apache", new VehicleSpawnItem("ah64_apache", new Item.Properties().stacksTo(1)));
    public static final Item UH60_BLACKHAWK = register("uh60_blackhawk", new VehicleSpawnItem("uh60_blackhawk", new Item.Properties().stacksTo(1)));
    public static final Item F16_FALCON = register("f16_falcon", new VehicleSpawnItem("f16_falcon", new Item.Properties().stacksTo(1)));
    public static final Item A10_WARTHOG = register("a10_warthog", new VehicleSpawnItem("a10_warthog", new Item.Properties().stacksTo(1)));
    public static final Item M1A2_ABRAMS = register("m1a2_abrams", new VehicleSpawnItem("m1a2_abrams", new Item.Properties().stacksTo(1)));
    public static final Item M163_VULCAN = register("m163_vulcan", new VehicleSpawnItem("m163_vulcan", new Item.Properties().stacksTo(1)));
    public static final Item CUSTOM_VEHICLE = register("custom_vehicle", new VehicleSpawnItem("ah64_apache", new Item.Properties().stacksTo(1)));

    private static final Map<String, Item> BUILTIN_SPAWN_ITEMS = new LinkedHashMap<>();

    static {
        BUILTIN_SPAWN_ITEMS.put("ah64_apache", AH64_APACHE);
        BUILTIN_SPAWN_ITEMS.put("uh60_blackhawk", UH60_BLACKHAWK);
        BUILTIN_SPAWN_ITEMS.put("f16_falcon", F16_FALCON);
        BUILTIN_SPAWN_ITEMS.put("a10_warthog", A10_WARTHOG);
        BUILTIN_SPAWN_ITEMS.put("m1a2_abrams", M1A2_ABRAMS);
        BUILTIN_SPAWN_ITEMS.put("m163_vulcan", M163_VULCAN);
    }

    public static final CreativeModeTab ROTORANDSTEEL_TAB = Registry.register(
            BuiltInRegistries.CREATIVE_MODE_TAB,
            RotorAndSteelMod.id("rotorandsteel_tab"),
            FabricItemGroup.builder()
                    .title(Component.translatable("itemGroup.rotorandsteel.main"))
                    .icon(() -> new ItemStack(AH64_APACHE))
                    .displayItems((params, output) -> {
                        output.accept(HANGAR_TABLET);
                        output.accept(WRENCH);
                        output.accept(FUEL_CAN);
                        output.accept(AMMO_BOX);
                        output.accept(AH64_APACHE);
                        output.accept(UH60_BLACKHAWK);
                        output.accept(F16_FALCON);
                        output.accept(A10_WARTHOG);
                        output.accept(M1A2_ABRAMS);
                        output.accept(M163_VULCAN);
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
