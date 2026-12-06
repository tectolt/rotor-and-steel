package com.rotorandsteel.physics;

import com.rotorandsteel.data.WeaponDefinition;

/**
 * Runtime state for one weapon slot on a vehicle (ammo, fire cooldown, reload progress).
 */
public class WeaponSlotState {
    private final String weaponId;
    private int ammo;
    private int maxAmmo;
    private int fireCooldown;
    private int reloadRemaining;
    private int reloadTotal;

    public WeaponSlotState(WeaponDefinition def) {
        this.weaponId = def.id();
        this.maxAmmo = def.magazineSize();
        this.ammo = def.magazineSize();
        this.fireCooldown = 0;
        this.reloadRemaining = 0;
        this.reloadTotal = def.reloadTicks();
    }

    public String getWeaponId() {
        return weaponId;
    }

    public int getAmmo() {
        return ammo;
    }

    public int getMaxAmmo() {
        return maxAmmo;
    }

    public int getFireCooldown() {
        return fireCooldown;
    }

    public int getReloadRemaining() {
        return reloadRemaining;
    }

    public int getReloadTotal() {
        return reloadTotal;
    }

    public boolean isReloading() {
        return reloadRemaining > 0;
    }

    public float getReloadProgress() {
        if (reloadRemaining <= 0 || reloadTotal <= 0) return 1.0f;
        return 1.0f - ((float) reloadRemaining / (float) reloadTotal);
    }

    public void tick(WeaponDefinition def) {
        if (fireCooldown > 0) {
            fireCooldown--;
        }
        if (reloadRemaining > 0) {
            reloadRemaining--;
            if (reloadRemaining == 0) {
                ammo = def.magazineSize();
                maxAmmo = def.magazineSize();
            }
        }
    }

    public boolean canFire() {
        return ammo > 0 && fireCooldown <= 0 && reloadRemaining <= 0;
    }

    public boolean consumeShot(WeaponDefinition def) {
        if (!canFire()) return false;
        ammo = Math.max(0, ammo - 1);
        fireCooldown = def.fireIntervalTicks();
        if (ammo == 0) {
            startReload(def);
        }
        return true;
    }

    public void startReload(WeaponDefinition def) {
        if (reloadRemaining > 0 || ammo >= def.magazineSize()) return;
        this.reloadTotal = def.reloadTicks();
        this.reloadRemaining = def.reloadTicks();
    }

    public void resupply(WeaponDefinition def) {
        this.maxAmmo = def.magazineSize();
        this.ammo = def.magazineSize();
        this.reloadRemaining = 0;
        this.fireCooldown = 0;
    }

    public void setAmmo(int ammo) {
        this.ammo = Math.max(0, Math.min(maxAmmo, ammo));
    }
}
