package com.sheep_flock;

public class MathUtils {

    // normalize an angle between minus pi and pi
    public static float normalizeAngle(float angle) {
        while (angle > Math.PI) angle -= 2 * Math.PI;
        while (angle < -Math.PI) angle += 2 * Math.PI;
        return angle;
    }

    // compute the shorter difference between two angles
    public static float getShortestAngleDiff(float currentAngle, float targetAngle) {
        // Le cas extrême de pile 180° est géré naturellement par les flottants
        // (ça donnera toujours un côté ou l'autre).
        return normalizeAngle(targetAngle - currentAngle);
    }

    // clamping a value
    public static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    /** x-component of the unit vector at angle {@code degrees}. */
    public static double directionX(double degrees) {
        return Math.cos(Math.toRadians(degrees));
    }

    /** y-component of the unit vector at angle {@code degrees}. */
    public static double directionY(double degrees) {
        return Math.sin(Math.toRadians(degrees));
    }

    /** Angle (degrees, in (-180, 180]) of the vector (dx, dy). Zero vector -> 0. */
    public static double angleOf(double dx, double dy) {
        if (dx == 0.0 && dy == 0.0) {
            return 0.0;
        }
        return Math.toDegrees(Math.atan2(dy, dx));
    }

    // ---- optional but handy, you almost certainly need these too ----

    /** Same as {@link #angleOf} but in radians, for physics-style maths. */
    public static double angleOfRadians(double dx, double dy) {
        return Math.atan2(dy, dx);
    }

    /** Length of (dx, dy). */
    public static double length(double dx, double dy) {
        return Math.hypot(dx, dy);
    }

    /** Normalises an angle into (-180, 180]. */
    public static double wrapDegrees(double degrees) {
        double a = degrees % 360.0;
        if (a <= -180.0) a += 360.0;
        if (a >  180.0)  a -= 360.0;
        return a;
    }

}