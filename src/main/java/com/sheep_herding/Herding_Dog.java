package com.sheep_herding;

import java.util.List;

public class Herding_Dog extends Entity {

    /*
     * Dog states:
     * q = 0: Driving, leading the flock toward the target
     * q = 1: Collecting, bringing back a remote individual to the flock
     */

    private final double l_sep;                 // Dispersion threshold triggering Collecting state
    private final double l_drive;               // Driving offset behind flock barycenter
    private final double l_collect;             // Collecting offset behind stray sheep
    private final double l_a;                   // Slowdown radius around any sheep
    private final boolean lockStrayTarget;      // Extension toggle: false = exact Jadhav et al. (2024)
    private final double releaseThresholdRatio; // Multiplier on l_sep to release locked stray sheep

    private final double v_max;                 // Normal walking speed
    private final double v_slow;                // Slowdown speed when close to a sheep

    private Vector r_Pdrive;                    // Current target steering point for the dog
    private boolean slow;
    private int lockedStrayIndex = -1;

    public Herding_Dog(Params parameters, Vector initialPosition, Angle initialHeading) {

        int nSheep = parameters.getInt("simulation.n_sheep", 14);
        double r_a = parameters.getDouble("sheep.repulsion_radius", 2.0);

        this.l_sep = parameters.getDouble("dog.l_sep", r_a * Math.pow(nSheep, 2.0 / 3.0));
        this.l_drive = parameters.getDouble("dog.l_drive", r_a * Math.sqrt(nSheep));
        this.l_collect = parameters.getDouble("dog.l_collect", r_a);
        this.l_a = parameters.getDouble("dog.l_a", r_a);
        this.lockStrayTarget = parameters.getBoolean("dog.lock_stray_target", false);
        this.releaseThresholdRatio = parameters.getDouble("dog.release_threshold_ratio", 1.0);

        this.v_max = parameters.getDouble("dog.speed", 1.5);
        this.v = this.v_max;
        this.v_slow = parameters.getDouble("dog.slow_speed", 0.05);

        this.q = 0;
        this.q_names = new String[]{"Driving", "Collecting"};
        this.r = initialPosition;
        this.phi = initialHeading;
        this.e = initialHeading.toVector();
        this.ve = this.e.mult(this.v);
    }

    public void move(List<Sheep> flock, Vector r_target, double dt) {
        if (flock == null || flock.isEmpty()) return;

        Vector[] sheepPositions = new Vector[flock.size()];
        for (int i = 0; i < flock.size(); i++) {
            sheepPositions[i] = flock.get(i).getPosition();
        }

        Vector sheepBarycenter = new Vector().barycenter(sheepPositions);

        // 1. Find the most distant sheep i* from the flock barycenter
        int farthestIdx = 0;
        double maxDist = 0.0;
        for (int i = 0; i < sheepPositions.length; i++) {
            double dist = sheepPositions[i].distanceTo(sheepBarycenter);
            if (dist > maxDist) {
                maxDist = dist;
                farthestIdx = i;
            }
        }

        // 2. Determine state q and target sheep index
        int targetStrayIdx;
        if (!lockStrayTarget) {
            // Exact Jadhav et al. (2024): always target the instantaneously farthest sheep if > l_sep
            this.q = (maxDist > this.l_sep) ? 1 : 0;
            targetStrayIdx = farthestIdx;
        } else {
            // Optional extension: lock onto a stray sheep until its distance drops below releaseThresholdRatio * l_sep
            double releaseThreshold = this.releaseThresholdRatio * this.l_sep;
            if (lockedStrayIndex >= 0 && lockedStrayIndex < sheepPositions.length) {
                double lockedDist = sheepPositions[lockedStrayIndex].distanceTo(sheepBarycenter);
                if (lockedDist <= releaseThreshold) {
                    lockedStrayIndex = -1;
                }
            }
            if (lockedStrayIndex < 0 && maxDist > this.l_sep) {
                lockedStrayIndex = farthestIdx;
            }
            this.q = (lockedStrayIndex >= 0) ? 1 : 0;
            targetStrayIdx = (lockedStrayIndex >= 0) ? lockedStrayIndex : farthestIdx;
        }

        // 3. Compute steering point r_Pdrive (Jadhav et al. Eq. 7)
        if (this.q == 0) {
            // Driving: position behind barycenter opposite to r_target
            Vector toTarget = r_target.sub(sheepBarycenter);
            Vector dirToTarget = (toTarget.norm() > 1e-9) ? toTarget.normalize() : this.e;
            this.r_Pdrive = sheepBarycenter.sub(dirToTarget.mult(this.l_drive));
        } else {
            // Collecting: position behind stray sheep i* opposite to barycenter
            Vector strayPos = sheepPositions[targetStrayIdx];
            Vector toBarycenter = sheepBarycenter.sub(strayPos);
            Vector dirToBarycenter = (toBarycenter.norm() > 1e-9) ? toBarycenter.normalize() : this.e;
            this.r_Pdrive = strayPos.sub(dirToBarycenter.mult(this.l_collect));
        }

        // 4. Straight-line movement at v_max (or v_slow if within l_a of any sheep)
        double minDistToSheep = Double.MAX_VALUE;
        for (Vector sheepPos : sheepPositions) {
            double d = this.r.distanceTo(sheepPos);
            if (d < minDistToSheep) {
                minDistToSheep = d;
            }
        }

        this.slow = minDistToSheep < this.l_a;
        double currentSpeed = this.slow ? this.v_slow : this.v_max;
        Vector toSteer = this.r_Pdrive.sub(this.r);
        if (toSteer.norm() > 1e-9) {
            Vector moveDir = toSteer.normalize();
            this.phi = Angle.fromVector(moveDir);
            this.e = this.phi.toVector();
            this.v = currentSpeed;
            this.ve = this.e.mult(currentSpeed);
            this.r = this.r.add(moveDir.mult(currentSpeed * dt));
        } else {
            this.v = 0.0;
            this.ve = new Vector(0.0, 0.0);
        }
    }

    public boolean isSlow() {
        return slow;
    }
}