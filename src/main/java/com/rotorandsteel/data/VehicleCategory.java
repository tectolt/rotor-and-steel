package com.rotorandsteel.data;

public enum VehicleCategory {
    HELICOPTER,
    PLANE,
    TANK,
    TURRET;

    public boolean isAircraft() {
        return this == HELICOPTER || this == PLANE;
    }

    public boolean isGround() {
        return this == TANK || this == TURRET;
    }
}
