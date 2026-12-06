package com.rotorandsteel.data;

/**
 * Optional articulated Wavefront .obj part configuration for custom resource packs.
 * Allows pack authors to supply separate .obj meshes for the hull/body, spinning main & tail rotors,
 * rotating turret, and elevating gun barrel, along with pivot coordinates and uniform scale.
 */
public record ObjPartConfig(
        String body,
        String mainRotor,
        String tailRotor,
        String turret,
        String barrel,
        float scale,
        float offsetY,
        float rotorPivotY,
        float rotorPivotZ,
        float tailRotorPivotX,
        float tailRotorPivotY,
        float tailRotorPivotZ,
        float turretPivotY,
        float turretPivotZ,
        float barrelPivotY,
        float barrelPivotZ
) {
    public ObjPartConfig {
        if (scale <= 0.01f) scale = 1.0f;
        if (rotorPivotY == 0.0f) rotorPivotY = 2.45f;
        if (tailRotorPivotX == 0.0f) tailRotorPivotX = 0.28f;
        if (tailRotorPivotY == 0.0f) tailRotorPivotY = 2.05f;
        if (tailRotorPivotZ == 0.0f) tailRotorPivotZ = -5.2f;
        if (turretPivotY == 0.0f) turretPivotY = 1.45f;
        if (barrelPivotY == 0.0f) barrelPivotY = 0.42f;
        if (barrelPivotZ == 0.0f) barrelPivotZ = 1.65f;
    }

    public boolean hasBody() {
        return body != null && !body.isBlank();
    }

    public boolean hasMainRotor() {
        return mainRotor != null && !mainRotor.isBlank();
    }

    public boolean hasTailRotor() {
        return tailRotor != null && !tailRotor.isBlank();
    }

    public boolean hasTurret() {
        return turret != null && !turret.isBlank();
    }

    public boolean hasBarrel() {
        return barrel != null && !barrel.isBlank();
    }
}
