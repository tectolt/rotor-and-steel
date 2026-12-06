package com.rotorandsteel.physics;

/**
 * Proportional homing missile steering helper with angular turn-rate clamping.
 */
public final class HomingGuidance {
    private HomingGuidance() {}

    /**
     * Rotates current velocity vector toward target position by at most maxTurnDegreesPerTick,
     * preserving the given cruise speed.
     */
    public static double[] steerVelocity(
            double curVx, double curVy, double curVz,
            double dx, double dy, double dz,
            double cruiseSpeed,
            float maxTurnDegreesPerTick
    ) {
        double distSq = dx * dx + dy * dy + dz * dz;
        if (distSq < 1e-6) {
            return new double[]{curVx, curVy, curVz};
        }
        double dist = Math.sqrt(distSq);
        double tx = dx / dist;
        double ty = dy / dist;
        double tz = dz / dist;

        double curSpeed = Math.sqrt(curVx * curVx + curVy * curVy + curVz * curVz);
        if (curSpeed < 1e-6) {
            return new double[]{tx * cruiseSpeed, ty * cruiseSpeed, tz * cruiseSpeed};
        }
        double cx = curVx / curSpeed;
        double cy = curVy / curSpeed;
        double cz = curVz / curSpeed;

        double dot = Math.max(-1.0, Math.min(1.0, cx * tx + cy * ty + cz * tz));
        double angleRad = Math.acos(dot);
        double maxRad = Math.toRadians(maxTurnDegreesPerTick);

        if (angleRad <= maxRad || angleRad < 1e-5) {
            return new double[]{tx * cruiseSpeed, ty * cruiseSpeed, tz * cruiseSpeed};
        }

        // Spherical linear interpolation (slerp) along the great circle from current dir to target dir
        double t = maxRad / angleRad;
        double sinA = Math.sin(angleRad);
        double w0 = Math.sin((1.0 - t) * angleRad) / sinA;
        double w1 = Math.sin(t * angleRad) / sinA;

        double nx = w0 * cx + w1 * tx;
        double ny = w0 * cy + w1 * ty;
        double nz = w0 * cz + w1 * tz;
        double nLen = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (nLen < 1e-6) {
            return new double[]{curVx, curVy, curVz};
        }
        return new double[]{
                (nx / nLen) * cruiseSpeed,
                (ny / nLen) * cruiseSpeed,
                (nz / nLen) * cruiseSpeed
        };
    }

    /**
     * Checks if a target vector falls within a lock-on cone (angle in degrees) and max range.
     */
    public static boolean isWithinLockCone(
            double lookX, double lookY, double lookZ,
            double toTargetX, double toTargetY, double toTargetZ,
            double maxRange,
            float coneDegrees
    ) {
        double distSq = toTargetX * toTargetX + toTargetY * toTargetY + toTargetZ * toTargetZ;
        if (distSq < 1.0 || distSq > maxRange * maxRange) {
            return false;
        }
        double lookLen = Math.sqrt(lookX * lookX + lookY * lookY + lookZ * lookZ);
        double dist = Math.sqrt(distSq);
        if (lookLen < 1e-6) return false;
        double cosAngle = (lookX * toTargetX + lookY * toTargetY + lookZ * toTargetZ) / (lookLen * dist);
        double minCos = Math.cos(Math.toRadians(coneDegrees));
        return cosAngle >= minCos;
    }
}
