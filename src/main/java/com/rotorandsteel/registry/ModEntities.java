package com.rotorandsteel.registry;

import com.rotorandsteel.RotorAndSteelMod;
import com.rotorandsteel.entity.FlareEntity;
import com.rotorandsteel.entity.VehicleEntity;
import com.rotorandsteel.entity.VehicleProjectileEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    private ModEntities() {}

    public static final EntityType<VehicleEntity> VEHICLE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            RotorAndSteelMod.id("vehicle"),
            EntityType.Builder.<VehicleEntity>of(VehicleEntity::new, MobCategory.MISC)
                    .sized(3.4f, 2.4f)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .build()
    );

    public static final EntityType<VehicleProjectileEntity> PROJECTILE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            RotorAndSteelMod.id("projectile"),
            EntityType.Builder.<VehicleProjectileEntity>of(VehicleProjectileEntity::new, MobCategory.MISC)
                    .sized(0.4f, 0.4f)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .build()
    );

    public static final EntityType<FlareEntity> FLARE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            RotorAndSteelMod.id("flare"),
            EntityType.Builder.<FlareEntity>of(FlareEntity::new, MobCategory.MISC)
                    .sized(0.3f, 0.3f)
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .build()
    );

    public static void register() {
        // Static initialization triggers registration
    }
}
