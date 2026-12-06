package com.rotorandsteel.data;

import java.util.List;

public record SeatDefinition(
        String name,
        SeatRole role,
        double offsetX,
        double offsetY,
        double offsetZ,
        List<String> weaponIds,
        boolean turretBound,
        float minPitch,
        float maxPitch,
        float yawLimit
) {
    public enum SeatRole {
        PILOT,
        GUNNER,
        PASSENGER
    }

    public SeatDefinition {
        if (name == null || name.isBlank()) name = "Seat";
        if (role == null) role = SeatRole.PASSENGER;
        if (weaponIds == null) weaponIds = List.of();
        if (maxPitch < minPitch) {
            float tmp = minPitch;
            minPitch = maxPitch;
            maxPitch = tmp;
        }
    }

    public boolean canFire() {
        return !weaponIds.isEmpty();
    }
}
