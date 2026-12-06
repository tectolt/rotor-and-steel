package com.rotorandsteel.data;

public enum WeaponType {
    MACHINE_GUN,
    ROCKET,
    MISSILE,
    BOMB,
    CANNON;

    public boolean isExplosive() {
        return this != MACHINE_GUN;
    }
}
