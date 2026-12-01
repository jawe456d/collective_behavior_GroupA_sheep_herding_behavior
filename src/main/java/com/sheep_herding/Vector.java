package com.sheep_herding;

/**
 * Immutable 2D Euclidean vector for agent positions, velocities, and steering
 * forces.
 */
public class Vector {
    private static final double EPSILON = 1e-9;

    public final double x;
    public final double y;

    public Vector() {
        this(0.0, 0.0);
    }

    public Vector(double x, double y) {
        this.x = x;
        this.y = y;
    }

    /**
     * Creates a unit direction vector from a heading angle in radians.
     */
    public static Vector fromAngle(double angleRad) {
        return new Vector(Math.cos(angleRad), Math.sin(angleRad));
    }

    public Vector add(Vector other) {
        return new Vector(this.x + other.x, this.y + other.y);
    }

    public Vector sub(Vector other) {
        return new Vector(this.x - other.x, this.y - other.y);
    }

    public Vector mult(double scalar) {
        return new Vector(this.x * scalar, this.y * scalar);
    }

    public Vector div(double scalar) {
        if (Math.abs(scalar) < EPSILON) {
            return new Vector(0.0, 0.0);
        }
        return new Vector(this.x / scalar, this.y / scalar);
    }

    public double dot(Vector other) {
        return this.x * other.x + this.y * other.y;
    }

    public double norm() {
        return Math.hypot(this.x, this.y);
    }

    public double normSq() {
        return this.x * this.x + this.y * this.y;
    }

    public double distanceTo(Vector other) {
        return Math.hypot(this.x - other.x, this.y - other.y);
    }

    /**
     * Returns a unit vector in the same direction, or (0, 0) if the vector norm is
     * near zero.
     */
    public Vector normalize() {
        double n = norm();
        if (n < EPSILON) {
            return new Vector(0.0, 0.0);
        }
        return new Vector(this.x / n, this.y / n);
    }

    /**
     * Limits the vector magnitude to maxNorm while preserving its direction.
     */
    public Vector limit(double maxNorm) {
        double n = norm();
        if (n > maxNorm && n > EPSILON) {
            return this.mult(maxNorm / n);
        }
        return this;
    }

    /**
     * Returns the heading angle in radians in [-pi, pi].
     */
    public double angle() {
        return Math.atan2(this.y, this.x);
    }

    @Override
    public String toString() {
        return String.format("Vector(%.3f, %.3f)", x, y);
    }

    public Vector barycenter(Vector[] vectors) {
        if (vectors == null || vectors.length == 0) {
            return new Vector(0.0, 0.0);
        }

        double sumX = 0.0;
        double sumY = 0.0;
        int count = 0;

        for (Vector pos : vectors) {
            if (pos != null) {
                sumX += pos.x;
                sumY += pos.y;
                count++;
            }
        }

        return (count > 0) ? new Vector(sumX / count, sumY / count) : new Vector(0.0, 0.0);
    }

}