package com.rotorandsteel.data;

public record WeaponDefinition(
        String id,
        String displayName,
        WeaponType type,
        float damage,
        float explosionPower,
        boolean breakBlocks,
        double projectileSpeed,
        double gravity,
        float spread,
        int fireIntervalTicks,
        int magazineSize,
        int reloadTicks,
        int burstCount,
        boolean requiresLockOn,
        int lockTimeTicks,
        double lockRange,
        float lockConeDegrees,
        float homingTurnRate,
        boolean canLockAir,
        boolean canLockGround,
        double recoil,
        double muzzleOffsetX,
        double muzzleOffsetY,
        double muzzleOffsetZ,
        int tracerColor,
        String soundId
) {
    public WeaponDefinition {
        if (id == null || id.isBlank()) id = "unknown_weapon";
        if (displayName == null || displayName.isBlank()) displayName = id;
        if (type == null) type = WeaponType.MACHINE_GUN;
        if (damage <= 0) damage = 4.0f;
        if (projectileSpeed <= 0.1) projectileSpeed = 2.0;
        if (fireIntervalTicks < 1) fireIntervalTicks = 2;
        if (magazineSize < 1) magazineSize = 1;
        if (reloadTicks < 5) reloadTicks = 20;
        if (burstCount < 1) burstCount = 1;
        if (lockTimeTicks < 1) lockTimeTicks = 30;
        if (lockRange <= 0) lockRange = 120.0;
        if (lockConeDegrees <= 0) lockConeDegrees = 18.0f;
        if (homingTurnRate <= 0) homingTurnRate = 8.0f;
        if (soundId == null || soundId.isBlank()) soundId = "minecraft:entity.firework_rocket.launch";
    }
}
