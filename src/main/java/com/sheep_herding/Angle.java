package com.sheep_herding;

/**
 * Immutable representation of a 2D orientation angle in radians,
 * automatically wrapped to the principal interval [-pi, pi].
 */
public class Angle {
    public static final double TWO_PI = 2.0 * Math.PI;

    private final double radians;

    public Angle() {
        this(0.0);
    }

    public Angle(double radians) {
        this.radians = wrap(radians);
    }

    /**
     * Creates an Angle from degrees.
     */
    public static Angle fromDegrees(double degrees) {
        return new Angle(Math.toRadians(degrees));
    }

    /**
     * Creates an Angle from a 2D direction vector.
     */
    public static Angle fromVector(Vector v) {
        return new Angle(Math.atan2(v.y, v.x));
    }

    /**
     * Wraps any angle in radians into [-pi, pi].
     */
    public static double wrap(double rad) {
        double wrapped = (rad + Math.PI) % TWO_PI;
        if (wrapped < 0.0) {
            wrapped += TWO_PI;
        }
        return wrapped - Math.PI;
    }

    public double toRadians() {
        return this.radians;
    }

    public double toDegrees() {
        return Math.toDegrees(this.radians);
    }

    /**
     * Converts this angle into its unit heading vector e(phi) = (cos(phi), sin(phi)).
     */
    public Vector toVector() {
        return new Vector(Math.cos(this.radians), Math.sin(this.radians));
    }

    public Angle add(double deltaRadians) {
        return new Angle(this.radians + deltaRadians);
    }

    public Angle add(Angle other) {
        return new Angle(this.radians + other.radians);
    }

    public Angle sub(Angle other) {
        return new Angle(this.radians - other.radians);
    }

    /**
     * Computes the shortest signed angular difference (target - this) in [-pi, pi].
     * Essential for turning rate equations (e.g., Gomez-Nava's sin(alpha_ij - theta_i)).
     */
    public double shortestSignedDiffTo(Angle target) {
        return wrap(target.radians - this.radians);
    }

    /**
     * Computes the circular mean of an array of angles via vector summation.
     * Prevents wrap-around artifacts around +-pi (e.g., average of +179 deg and -179 deg is 180 deg, not 0).
     */
    public static Angle circularMean(Angle[] angles) {
        if (angles == null || angles.length == 0) {
            return new Angle(0.0);
        }
        double sumCos = 0.0;
        double sumSin = 0.0;
        for (Angle a : angles) {
            sumCos += Math.cos(a.radians);
            sumSin += Math.sin(a.radians);
        }
        return new Angle(Math.atan2(sumSin, sumCos));
    }

    @Override
    public String toString() {
        return String.format("Angle(%.3f rad / %.1f deg)", radians, toDegrees());
    }
}