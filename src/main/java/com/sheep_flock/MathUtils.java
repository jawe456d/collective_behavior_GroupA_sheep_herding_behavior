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


    /** x of the unit vector for a heading (radians, 0 = north, clockwise). */
    public static float headingX(float heading) {
        return (float) Math.sin(heading);
    }

    /** y of the unit vector for a heading (radians, 0 = north, clockwise). */
    public static float headingY(float heading) {
        return (float) -Math.cos(heading);
    }

    /** Heading (radians, 0 = north, clockwise) of the movement vector (dx, dy). */
    public static float headingOf(float dx, float dy) {
        if (dx == 0f && dy == 0f) {
            return 0f;
        }
        return (float) Math.atan2(dx, -dy);
    }

    // ---- optional but handy, you almost certainly need these too ----

    /** Same as  but in radians, for physics-style maths. */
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
