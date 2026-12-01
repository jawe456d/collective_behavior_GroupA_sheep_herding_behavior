package com.sheep_herding;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class Sheep extends Entity {

    /*
     * Behavioral states:
     * q = 0: Grazing  (stationary, v = 0)
     * q = 1: Foraging (slow walking, metric neighborhood — disabled when jadhavOnly = true)
     * q = 2: Escaping (fast running, Jadhav vector summation model)
     */
    public static final int STATE_GRAZING = 0;
    public static final int STATE_FORAGING = 1;
    public static final int STATE_ESCAPING = 2;

    private final boolean jadhavOnly;
    private final boolean enableContagion;

    // Speeds
    private final double v_walk;
    private final double v_run;

    // Perception & Jadhav neighborhood parameters
    private final double forageRadius;
    private final double perceptionRadius;
    private final double repulsionRadius;    // d_Rep
    private final double dogDetectionRadius; // R_D
    private final int nAtt;                  // n_Att: topological neighbors for attraction
    private final int nAli;                  // n_Ali: topological neighbors for alignment

    // Jadhav et al. behavioral weights
    private final double w_inertia; // alpha
    private final double w_att;     // w_Att
    private final double w_ali;     // w_Ali
    private final double w_rep;     // w_Rep
    private final double w_dog;     // w_Dog
    private final double w_noise;   // epsilon

    // Spontaneous transition probability for combined model (Grazing <-> Foraging)
    private final double p_01;
    private final double p_10;

    // Double-buffering fields for synchronous flock update
    private Vector nextPosition;
    private Angle nextPhi;
    private int nextState;

    private Random random;

    public Sheep(Params parameters, Vector initialPosition, Angle initialHeading, Random random) {
        this.q_names = new String[]{"Grazing", "Foraging", "Escaping"};
        this.jadhavOnly = parameters.getBoolean("modes.jadhav_only", false);
        this.enableContagion = parameters.getBoolean("modes.enable_contagion", true);

        this.r = initialPosition;
        this.phi = initialHeading;
        this.e = initialHeading.toVector();

        // Speeds
        this.v_walk = parameters.getDouble("sheep.walk_speed", 0.3);
        this.v_run = parameters.getDouble("sheep.run_speed", 1.2);

        // Neighborhood & radii (Jadhav et al. defaults)
        this.forageRadius = parameters.getDouble("sheep.forage_radius", 5.0);
        this.perceptionRadius = parameters.getDouble("sheep.perception_radius", 25.0);
        this.repulsionRadius = parameters.getDouble("sheep.repulsion_radius", 2.0);
        this.dogDetectionRadius = parameters.getDouble("sheep.dog_detection_radius", 15.0);
        this.nAtt = parameters.getInt("sheep.jadhav_n_att", 7);
        this.nAli = parameters.getInt("sheep.jadhav_n_ali", 7);

        // Weights
        this.w_inertia = parameters.getDouble("sheep.w_inertia", 1.0);
        this.w_att = parameters.getDouble("sheep.w_att", 1.0);
        this.w_ali = parameters.getDouble("sheep.w_ali", 1.0);
        this.w_rep = parameters.getDouble("sheep.w_rep", 1.5);
        this.w_dog = parameters.getDouble("sheep.w_dog", 2.0);
        this.w_noise = parameters.getDouble("sheep.w_noise", 0.2);

        // Spontaneous grazing/foraging transition rates (per second)
        this.p_01 = parameters.getDouble("sheep.p_grazing_to_foraging", 0.05);
        this.p_10 = parameters.getDouble("sheep.p_foraging_to_grazing", 0.05);

        // Initial state
        this.q = this.jadhavOnly ? STATE_ESCAPING : STATE_GRAZING;
        this.v = (this.q == STATE_ESCAPING) ? this.v_run : 0.0;
        this.ve = this.e.mult(this.v);

        this.nextPosition = this.r;
        this.nextPhi = this.phi;
        this.nextState = this.q;

        this.random = random;
    }

    /**
     * Computes next state and position at t + dt without mutating current state yet.
     */
    public void computeNextStep(List<Sheep> allSheep, Vector dogPosition, double dt) {
        List<Sheep> perceivedNeighbors = getPerceivedNeighbors(allSheep);

        this.nextState = evaluateState(perceivedNeighbors, dogPosition, dt);

        if (this.nextState == STATE_GRAZING) {
            this.v = 0.0;
            this.nextPhi = this.phi;
            this.nextPosition = this.r;
            return;
        }

        Vector desireVector = computeDesireVector(perceivedNeighbors, dogPosition, this.nextState);
        this.nextPhi = (desireVector.norm() > 1e-9) ? Angle.fromVector(desireVector) : this.phi;
        this.v = (this.nextState == STATE_ESCAPING) ? this.v_run : this.v_walk;

        Vector nextDir = this.nextPhi.toVector();
        this.nextPosition = this.r.add(nextDir.mult(this.v * dt));
    }

    /**
     * Commits the buffered state and kinematics at the end of the simulation tick.
     */
    public void commitMove() {
        this.q = this.nextState;
        this.r = this.nextPosition;
        this.phi = this.nextPhi;
        this.e = this.phi.toVector();
        this.ve = this.e.mult(this.v);
    }

    private List<Sheep> getPerceivedNeighbors(List<Sheep> allSheep) {
        List<Sheep> neighbors = new ArrayList<>();
        for (Sheep other : allSheep) {
            if (other != this && this.r.distanceTo(other.r) <= this.perceptionRadius) {
                neighbors.add(other);
            }
        }
        neighbors.sort(Comparator.comparingDouble(other -> this.r.distanceTo(other.r)));
        return neighbors;
    }

    private int evaluateState(List<Sheep> perceivedNeighbors, Vector dogPosition, double dt) {
        boolean dogNearby = (dogPosition != null && this.r.distanceTo(dogPosition) <= this.dogDetectionRadius);
        boolean neighborEscaping = enableContagion
                && perceivedNeighbors.stream().anyMatch(s -> s.q == STATE_ESCAPING);

        // Threat detection or social contagion triggers Escaping (q2)
        if (dogNearby || neighborEscaping) {
            return STATE_ESCAPING;
        }

        // Pure Jadhav mode: q1 (Foraging) is forbidden; only q0 (Grazing) or q2 (Escaping) exist
        if (this.jadhavOnly) {
            return STATE_GRAZING;
        }

        // Combined model: stochastic transitions between Grazing (q0) and Foraging (q1)
        if (this.q == STATE_ESCAPING) {
            return STATE_GRAZING; // Settle back to grazing once threat is gone
        }
        if (this.q == STATE_GRAZING) {
            return (random.nextDouble() < this.p_01 * dt) ? STATE_FORAGING : STATE_GRAZING;
        }
        if (this.q == STATE_FORAGING) {
            return (random.nextDouble() < this.p_10 * dt) ? STATE_GRAZING : STATE_FORAGING;
        }
        return STATE_GRAZING;
    }

    private Vector computeDesireVector(List<Sheep> neighbors, Vector dogPosition, int state) {
        // Inertial persistence: alpha * e(phi_i^n)
        Vector u = this.e.mult(this.w_inertia);

        if (state == STATE_FORAGING) {
            // Metric neighborhood: local repulsion to spread out while grazing
            Vector rep = new Vector();
            int countRep = 0;
            for (Sheep other : neighbors) {
                double d = this.r.distanceTo(other.r);
                if (d < this.forageRadius) {
                    rep = rep.add(this.r.sub(other.r).normalize());
                    countRep++;
                }
            }
            if (countRep > 0) {
                u = u.add(rep.div(countRep).mult(this.w_rep));
            }
        } else if (state == STATE_ESCAPING) {
            // Exact Jadhav et al. (2024) vector summation in q2:
            // 1. Attraction over n_Att nearest neighbors
            int attLimit = Math.min(this.nAtt, neighbors.size());
            if (attLimit > 0) {
                Vector att = new Vector();
                for (int i = 0; i < attLimit; i++) {
                    att = att.add(neighbors.get(i).r.sub(this.r).normalize());
                }
                u = u.add(att.div(attLimit).mult(this.w_att));
            }

            // 2. Alignment over n_Ali nearest neighbors
            int aliLimit = Math.min(this.nAli, neighbors.size());
            if (aliLimit > 0) {
                Vector ali = new Vector();
                for (int i = 0; i < aliLimit; i++) {
                    ali = ali.add(neighbors.get(i).e);
                }
                u = u.add(ali.div(aliLimit).mult(this.w_ali));
            }

            // 3. Short-range repulsion over all neighbors within d_Rep
            Vector rep = new Vector();
            int countRep = 0;
            for (Sheep other : neighbors) {
                if (this.r.distanceTo(other.r) < this.repulsionRadius) {
                    rep = rep.add(this.r.sub(other.r).normalize());
                    countRep++;
                }
            }
            if (countRep > 0) {
                u = u.add(rep.div(countRep).mult(this.w_rep));
            }

            // 4. Radial repulsion from herding dog within R_D
            if (dogPosition != null && this.r.distanceTo(dogPosition) <= this.dogDetectionRadius) {
                Vector awayFromDog = this.r.sub(dogPosition).normalize();
                u = u.add(awayFromDog.mult(this.w_dog));
            }
        }

        // Stochastic angular noise: epsilon * N_i^n
        double randomAngle = (random.nextDouble() * 2.0 - 1.0) * Math.PI;
        u = u.add(Vector.fromAngle(randomAngle).mult(this.w_noise));

        return u;
    }

    public Vector getPosition() { return this.r; }
    public Vector getDirection() { return this.e; }
    public int getState() { return this.q; }
}