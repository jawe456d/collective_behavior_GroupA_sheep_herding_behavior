package com.sheep_herding;

import java.util.List;

public class Herding_Dog extends Entity {

    /*
     * Dog states:
     * q = 0: Driving, leading the flock toward the target
     * q = 1: Collecting, bringing back a remote individual to the flock
     */

    private final double l_sep;     // Dispersion threshold triggering Collecting state
    private final double l_drive;   // Driving offset behind flock barycenter
    private final double l_collect; // Collecting offset behind stray sheep
    private final double l_a;       // Slowdown radius around any sheep

    private final double v_max;     // Normal walking speed
    private final double v_slow;    // Slowdown speed when close to a sheep

    private Vector r_Pdrive;        // Current target steering point for the dog
    private boolean slow;

    public Herding_Dog(Params parameters, Vector initialPosition, Angle initialHeading) {

        int nSheep = parameters.getInt("simulation.n_sheep", 14);
        double r_a = parameters.getDouble("sheep.repulsion_radius", 2.0);

        this.l_sep = parameters.getDouble("dog.l_sep", r_a * Math.pow(nSheep, 2.0 / 3.0));
        this.l_drive = parameters.getDouble("dog.l_drive", r_a * Math.sqrt(nSheep));
        this.l_collect = parameters.getDouble("dog.l_collect", r_a);
        this.l_a = parameters.getDouble("dog.l_a", r_a);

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
        Vector[] sheepPositions = new Vector[flock.size()];
        for (int i = 0; i < flock.size(); i++) {
            sheepPositions[i] = flock.get(i).getPosition();
        }

        Vector sheepBarycenter = new Vector().barycenter(sheepPositions);

        // 1. Find the farthest sheep from the flock barycenter & update state q
        int farthestIdx = 0;
        double maxDist = 0.0;
        for (int i = 0; i < sheepPositions.length; i++) {
            double dist = sheepPositions[i].distanceTo(sheepBarycenter);
            if (dist > maxDist) {
                maxDist = dist;
                farthestIdx = i;
            }
        }

        this.q = (maxDist > this.l_sep) ? 1 : 0;

        // 2. Compute target position r_Pdrive
        if (this.q == 0) {
            // Driving: position behind barycenter opposite to r_target
            Vector dirToTarget = r_target.sub(sheepBarycenter).normalize();
            this.r_Pdrive = sheepBarycenter.sub(dirToTarget.mult(this.l_drive));
        } else {
            // Collecting: position behind farthest sheep i* opposite to barycenter
            Vector strayPos = sheepPositions[farthestIdx];
            Vector dirToBarycenter = sheepBarycenter.sub(strayPos).normalize();
            this.r_Pdrive = strayPos.sub(dirToBarycenter.mult(this.l_collect));
        }

        // 3. Determine speed (slowdown check) and update position
        double minDistToSheep = Double.MAX_VALUE;
        for (Vector sheepPos : sheepPositions) {
            double d = this.r.distanceTo(sheepPos);
            if (d < minDistToSheep) {
                minDistToSheep = d;
            }
        }

        this.slow = minDistToSheep < this.l_a;
        double currentSpeed = this.slow ? this.v_slow : this.v_max;
        Vector moveDir = this.r_Pdrive.sub(this.r).normalize();
        if (moveDir.norm() > 1e-9) {
            this.phi = Angle.fromVector(moveDir);
            this.e = this.phi.toVector();
        }
        this.v = currentSpeed;
        this.ve = this.e.mult(currentSpeed);
        this.r = this.r.add(moveDir.mult(currentSpeed * dt));
    }

    public boolean isSlow() {
        return slow;
    }
}