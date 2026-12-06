package com.rotorandsteel.data;

import java.util.List;

public record VehicleDefinition(
        String id,
        String displayName,
        VehicleCategory category,
        float maxHealth,
        float armor,
        float maxFuel,
        float fuelConsumptionPerTick,
        double maxSpeed,
        double acceleration,
        double liftPower,
        double gravityScale,
        float turnRate,
        float pitchRate,
        float rollRate,
        float hoverStability,
        double stallSpeed,
        float stepHeight,
        boolean canHover,
        float hitboxWidth,
        float hitboxHeight,
        int maxFlares,
        int flareCooldownTicks,
        double radarRange,
        boolean radarEnabled,
        float cameraDistance,
        float renderScale,
        String modelPreset,
        String objModel,
        String texture,
        ObjPartConfig objParts,
        String engineSound,
        String packName,
        int primaryColor,
        int secondaryColor,
        int accentColor,
        int rotorBlades,
        float rotorRadius,
        boolean hasTailRotor,
        boolean hasTurret,
        boolean hasWings,
        float turretSlewRate,
        List<SeatDefinition> seats
) {
    public VehicleDefinition {
        if (id == null || id.isBlank()) id = "unknown_vehicle";
        if (displayName == null || displayName.isBlank()) displayName = id;
        if (category == null) category = VehicleCategory.HELICOPTER;
        if (maxHealth <= 0) maxHealth = 100.0f;
        if (maxFuel <= 0) maxFuel = 1000.0f;
        if (maxSpeed <= 0 && category != VehicleCategory.TURRET) maxSpeed = 0.8;
        if (hitboxWidth <= 0.5f) hitboxWidth = 3.0f;
        if (hitboxHeight <= 0.5f) hitboxHeight = 2.0f;
        if (cameraDistance <= 2.0f) cameraDistance = 8.0f;
        if (renderScale <= 0.1f) renderScale = 1.0f;
        if (modelPreset == null || modelPreset.isBlank()) modelPreset = category.name().toLowerCase();
        if (packName == null || packName.isBlank()) packName = "Built-in";
        if (turretSlewRate <= 0) turretSlewRate = 6.0f;
        if (seats == null || seats.isEmpty()) {
            seats = List.of(new SeatDefinition("Pilot", SeatDefinition.SeatRole.PILOT, 0, 0.8, 0, List.of(), false, -45, 45, 0));
        }
    }

    public SeatDefinition getSeat(int index) {
        if (index < 0 || index >= seats.size()) {
            return seats.get(0);
        }
        return seats.get(index);
    }

    public int getMaxPassengers() {
        return seats.size();
    }

    public boolean hasCustomObj() {
        return (objModel != null && !objModel.isBlank())
                || (objParts != null && objParts.hasBody());
    }

    public boolean hasCustomTexture() {
        return texture != null && !texture.isBlank();
    }

    public boolean isBuiltIn() {
        return VehicleDataRegistry.BUILTIN_VEHICLE_IDS.contains(id);
    }
}
