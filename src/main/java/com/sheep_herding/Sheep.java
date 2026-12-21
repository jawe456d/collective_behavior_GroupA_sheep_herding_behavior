package com.sheep_herding;

import java.util.ArrayList;
import java.util.Collections;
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
    private final double v_graze;

    // Perception & Jadhav neighborhood parameters
    private final double forageRadius;
    private final double perceptionRadius;
    private final double repulsionRadius;    // d_Rep (R_a)
    private final double dogDetectionRadius; // R_D
    private final int kNearest;              // K_atr: number of nearest neighbors perceived
    private final int nAtt;                  // n_Att: random subset of K_atr used for attraction
    private final int nAli;                  // n_Ali: random subset of n_Att used for alignment

    // Jadhav et al. behavioral weights
    private final double w_inertia; // alpha
    private final double w_att;     // w_Att
    private final double w_ali;     // w_Ali
    private final double w_rep;     // w_Rep
    private final double w_dog;     // w_Dog
    private final double w_noise;   // epsilon
    private final double w_flockGrazing;

    // Ginelli et al. grazing noise and other parameters
    private final double grazingNoise;
    private final double ginelliK;
    private final double ginelliRhoC;
    private final double ginelliEta;      // η  (noise amplitude, paper: 0.13)
    private final double ginelliR0;       // r0 (metric interaction distance, paper: 1 m)
    private final double tau01, tau10;    // τ0→1 = 35 s, τ1→0 = 8 s
    private final double alphaMim;        // α = 15

    // Spontaneous transition probability for combined model (Grazing <-> Foraging)
    private final double p_01;
    private final double p_10;

    // Double-buffering fields for synchronous flock update
    private Vector nextPosition;
    private Angle nextPhi;
    private int nextState;

    // add the changing paramters
    private float hunger;
    private float fear;
    private float age;
    private int gender;
    private float health;

    // Vital dynamics parameters
    private final double hungerSpeedPenalty;        // speed loss at hunger = 1
    private final double healthSpeedFloor;          // speed fraction at health = 0
    private final double hungerBaseRate;            // hunger gained per second at rest
    private final double hungerRunRate;             // extra hunger per second while escaping
    private final double hungerGrazingRelief;       // hunger lost per second while grazing
    private final double starvationThreshold;
    private final double healthDecayRate;
    private final double healthRecoveryRate;

    private final Random random;

    public Sheep(Params parameters, Vector initialPosition, Angle initialHeading, Random random) {
        this.q_names = new String[]{"Grazing", "Foraging", "Escaping"};
        this.jadhavOnly = parameters.getBoolean("modes.jadhav_only", false);
        this.enableContagion = parameters.getBoolean("modes.enable_contagion", true);

        this.r = initialPosition;
        this.phi = initialHeading;
        this.e = initialHeading.toVector();

        // Speeds
        this.v_graze = parameters.getDouble("sheep.graze_speed", 0.1);
        this.v_walk = parameters.getDouble("sheep.walk_speed", 0.3);
        this.v_run = parameters.getDouble("sheep.run_speed", 1.0);

        // Neighborhood & radii (Jadhav et al. defaults)
        this.forageRadius = parameters.getDouble("sheep.forage_radius", 5.0);
        this.perceptionRadius = parameters.getDouble("sheep.perception_radius", 25.0);
        this.repulsionRadius = parameters.getDouble("sheep.repulsion_radius", 2.0);
        this.dogDetectionRadius = parameters.getDouble("sheep.dog_detection_radius", 12.0);
        this.kNearest = parameters.getInt("sheep.jadhav_k_nearest", 10);
        this.nAtt = parameters.getInt("sheep.jadhav_n_att", 4);
        this.nAli = parameters.getInt("sheep.jadhav_n_ali", 1);

        // Neighborhood radius and noise (Ginelli et al. values)
        // use same perception radius as Jadhav?
        this.grazingNoise = parameters.getDouble("sheep.graze_noise", 0.05) * Math.PI;
        this.ginelliK = parameters.getDouble("sheep.ginelliK", 0.5);
        this.ginelliRhoC = parameters.getDouble("sheep.ginelliRho", 0.5);
        this.ginelliEta = parameters.getDouble("sheep.ginelli_eta", 0.13);
        this.ginelliR0  = parameters.getDouble("sheep.ginelli_r0", 15.0);
        this.tau01      = parameters.getDouble("sheep.tau_0to1", 35.0);
        this.tau10      = parameters.getDouble("sheep.tau_1to0", 8.0);
        this.alphaMim   = parameters.getDouble("sheep.mimetic_alpha", 15.0);

        // Weights
        this.w_inertia = parameters.getDouble("sheep.w_inertia", 0.5);
        this.w_att = parameters.getDouble("sheep.w_att", 1.5);
        this.w_ali = parameters.getDouble("sheep.w_ali", 1.3);
        this.w_rep = parameters.getDouble("sheep.w_rep", 2.0);
        this.w_dog = parameters.getDouble("sheep.w_dog", 1.0);
        this.w_noise = parameters.getDouble("sheep.w_noise", 0.3);
        this.w_flockGrazing = parameters.getDouble("sheep.w_flock", 0.7);

        // Spontaneous grazing/foraging transition rates (per second)
        this.p_01 = parameters.getDouble("sheep.p_grazing_to_foraging", 0.05);
        this.p_10 = parameters.getDouble("sheep.p_foraging_to_grazing", 0.05);

        // Initial state
        this.q = this.jadhavOnly ? STATE_ESCAPING : STATE_GRAZING;
        this.v = (this.q == STATE_ESCAPING) ? this.v_run : this.v_graze;
        this.ve = this.e.mult(this.v);

        this.nextPosition = this.r;
        this.nextPhi = this.phi;
        this.nextState = this.q;

        // the parameters
        this.age = 0.2f  + (random.nextFloat() * 0.3f);
        this.health = 0.5f  + (random.nextFloat() * 0.5f);
        this.gender = 1;
        this.hunger = (random.nextFloat() * 0.3f);

        // ai params :(
        this.hungerSpeedPenalty   = parameters.getDouble("sheep.hunger_speed_penalty", 0.4);
        this.healthSpeedFloor     = parameters.getDouble("sheep.health_speed_floor", 0.3);
        this.hungerBaseRate       = parameters.getDouble("sheep.hunger_base_rate", 0.0015);
        this.hungerRunRate        = parameters.getDouble("sheep.hunger_run_rate", 0.005);
        this.hungerGrazingRelief  = parameters.getDouble("sheep.hunger_grazing_relief", 0.004);
        this.starvationThreshold  = parameters.getDouble("sheep.starvation_threshold", 0.8);
        this.healthDecayRate      = parameters.getDouble("sheep.health_decay_rate", 0.01);
        this.healthRecoveryRate   = parameters.getDouble("sheep.health_recovery_rate", 0.005);


        this.random = random;
    }

    /**
     * Computes next state and position at t + dt without mutating current state yet.
     */
    public void computeNextStep(List<Sheep> allSheep, Vector dogPosition, double dt) {
        List<Sheep> sortedOthers = getSortedOtherSheep(allSheep);
        List<Sheep> perceivedNeighbors = getPerceivedNeighbors(sortedOthers);
        updateVitals(dt);

        this.nextState = evaluateState(perceivedNeighbors, dogPosition, dt);


        if (this.nextState != STATE_ESCAPING) {
            ginelliStep(perceivedNeighbors, dt);
            return;
        }

        //if (this.nextState == STATE_GRAZING) {
        //    Vector grazeDesire = computeDesireVector(sortedOthers, perceivedNeighbors, dogPosition, this.nextState);
        //    if (grazeDesire.norm() > 1e-9) {
        //        this.nextPhi = Angle.fromVector(grazeDesire);
        //    }
        //    this.v = this.v_graze;                          // was: 0.0
        //    this.nextPosition = this.r.add(this.nextPhi.toVector().mult(this.v * dt));
        //    return;
        //}

        Vector desireVector = computeDesireVector(sortedOthers, perceivedNeighbors, dogPosition, this.nextState);
        this.nextPhi = (desireVector.norm() > 1e-9) ? Angle.fromVector(desireVector) : this.phi;
        this.v = (this.nextState == STATE_ESCAPING) ? this.v_run : this.v_walk * this.speedFactor();

        Vector nextDir = this.nextPhi.toVector();
        this.nextPosition = this.r.add(nextDir.mult(this.v * dt));
    }

    private void updateVitals(double dt) {
        // running burns more than resting; grazing replenishes
        double dh;                                   // hunger change per second
        if (this.q == STATE_GRAZING) {
            dh = -this.hungerGrazingRelief;          // head down, eating
        } else if (this.q == STATE_ESCAPING) {
            dh = this.hungerBaseRate + this.hungerRunRate;        // running
        } else {                                     // STATE_FORAGING: walking, searching
            dh = this.hungerBaseRate + 0.3 * this.hungerRunRate;
        }

        this.hunger = (float)Math.max(0.0, Math.min(1.0, this.hunger + dh * dt));

        //this.age += dt / (365.25 * 24.0 * 3600.0);   // seconds -> years
    }

    private double speedFactor() {
        double ageFactor = 1.0;

        double hungerFactor = 1.0 - hungerSpeedPenalty * hunger;
        double healthFactor = healthSpeedFloor + (1.0 - healthSpeedFloor) * health;

        return Math.max(0.1, Math.min(1.0, ageFactor * hungerFactor * healthFactor));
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


    private List<Sheep> getSortedOtherSheep(List<Sheep> allSheep) {
        List<Sheep> others = new ArrayList<>(allSheep.size());
        for (Sheep other : allSheep) {
            if (other != this) {
                others.add(other);
            }
        }
        others.sort(Comparator.comparingDouble(other -> this.r.distanceTo(other.r)));
        return others;
    }

    private List<Sheep> getPerceivedNeighbors(List<Sheep> sortedOthers) {
        List<Sheep> neighbors = new ArrayList<>();
        for (Sheep other : sortedOthers) {
            if (this.r.distanceTo(other.r) <= this.perceptionRadius) {
                neighbors.add(other);
            } else {
                break; // sorted by distance
            }
        }
        return neighbors;
    }

    private int evaluateState(List<Sheep> perceivedNeighbors, Vector dogPosition, double dt) {
        // Pure Jadhav mode: all sheep are continuously in the Escaping/active herding state
        if (this.jadhavOnly) {
            return STATE_ESCAPING;
        }

        boolean dogNearby = (dogPosition != null && this.r.distanceTo(dogPosition) <= this.dogDetectionRadius);
        boolean neighborEscaping = enableContagion
                && perceivedNeighbors.stream().anyMatch(s -> s.q == STATE_ESCAPING);

        // Threat detection or social contagion triggers Escaping (q2)
        if (dogNearby || neighborEscaping) {
            return STATE_ESCAPING;
        }

        int nWalk = 0, nRest = 0;
        for (Sheep s : perceivedNeighbors) {
            if (this.r.distanceTo(s.r) > this.ginelliR0) continue;
            if (s.q == STATE_GRAZING) nRest++; else nWalk++;
        }

        if (this.q == STATE_GRAZING) {
            double rate = (1.0 + this.alphaMim * nWalk) / this.tau01;
            return (random.nextDouble() < Math.min(1.0, rate * dt)) ? STATE_FORAGING : STATE_GRAZING;
        } else {
            double rate = (1.0 + this.alphaMim * nRest) / this.tau10;
            return (random.nextDouble() < Math.min(1.0, rate * dt)) ? STATE_GRAZING : STATE_FORAGING;
        }
    }

    private Vector computeDesireVector(List<Sheep> sortedOthers, List<Sheep> metricNeighbors, Vector dogPosition, int state) {
        // Inertial persistence: alpha * e(phi_i^n)
        Vector u = this.e.mult(this.w_inertia);

        if (state == STATE_FORAGING) {
            // Metric neighborhood: local repulsion to spread out while grazing
            Vector rep = new Vector();
            int countRep = 0;
            for (Sheep other : metricNeighbors) {
                double d = this.r.distanceTo(other.r);
                if (d < this.forageRadius && d > 1e-9) {
                    rep = rep.add(this.r.sub(other.r).normalize());
                    countRep++;
                }
            }
            if (countRep > 0) {
                u = u.add(rep.div(countRep).mult(this.w_rep));
            }

        } else if (state == STATE_GRAZING) {
            // circular mean over self + perceived neighbours (respects perceptionRadius)
            double sumCos = this.e.x;
            double sumSin = this.e.y;
            for (Sheep other : metricNeighbors) {
                sumCos += Math.cos(other.phi.toRadians());
                sumSin += Math.sin(other.phi.toRadians());
            }
            Vector flockHeading = new Vector(sumCos, sumSin).normalize();   // never zero now
            double noiseAngle = (random.nextDouble() * 2.0 - 1.0) * this.grazingNoise;

            return this.e.mult(this.w_flockGrazing)
                    .add(flockHeading.mult(1.0 - this.w_flockGrazing))
                    .add(Vector.fromAngle(noiseAngle).mult(this.w_flockGrazing))
                    .mult(this.v_graze);

            //return u;
        } else if (state == STATE_ESCAPING) {
            // Exact Jadhav et al. (2024) selective attention neighborhood (Section III.C & Fig. 8):
            // 1. Consider K_atr nearest neighbors (topological, independent of metric cutoff in jadhav_only)
            List<Sheep> candidatePool = this.jadhavOnly ? sortedOthers : metricNeighbors;
            int poolSize = Math.min(this.kNearest, candidatePool.size());

            if (poolSize > 0) {
                List<Sheep> kNearestPool = new ArrayList<>(candidatePool.subList(0, poolSize));
                Collections.shuffle(kNearestPool, this.random);

                // 2. Randomly select n_Att neighbors from the K_atr nearest for attraction
                int attLimit = Math.min(this.nAtt, kNearestPool.size());
                List<Sheep> attNeighbors = kNearestPool.subList(0, attLimit);
                Vector att = new Vector();
                for (Sheep target : attNeighbors) {
                    Vector diff = target.r.sub(this.r);
                    if (diff.norm() > 1e-9) {
                        att = att.add(diff.normalize());
                    }
                }
                u = u.add(att.div(attLimit).mult(this.w_att));

                // 3. Randomly sample n_Ali <= n_Att neighbors FROM the chosen n_Att set for alignment
                int aliLimit = Math.min(this.nAli, attNeighbors.size());
                if (aliLimit > 0) {
                    List<Sheep> aliPool = new ArrayList<>(attNeighbors);
                    Collections.shuffle(aliPool, this.random);
                    Vector ali = new Vector();
                    for (int i = 0; i < aliLimit; i++) {
                        ali = ali.add(aliPool.get(i).e);
                    }
                    u = u.add(ali.div(aliLimit).mult(this.w_ali));
                }
            }

            // 4. Short-range repulsion over all neighbors closer than d_Rep (R_a)
            Vector rep = new Vector();
            int countRep = 0;
            for (Sheep other : sortedOthers) {
                double d = this.r.distanceTo(other.r);
                if (d < this.repulsionRadius) {
                    if (d > 1e-9) {
                        rep = rep.add(this.r.sub(other.r).normalize());
                        countRep++;
                    }
                } else {
                    break;
                }
            }
            if (countRep > 0) {
                u = u.add(rep.div(countRep).mult(this.w_rep));
            }

            // 5. Radial repulsion from herding dog within R_D
            if (dogPosition != null) {
                double distDog = this.r.distanceTo(dogPosition);
                if (distDog <= this.dogDetectionRadius && distDog > 1e-9) {
                    Vector awayFromDog = this.r.sub(dogPosition).normalize();
                    u = u.add(awayFromDog.mult(this.w_dog));
                }
            }
        }

        // Stochastic angular noise: epsilon * N_i^n
        double randomAngle = (random.nextDouble() * 2.0 - 1.0) * Math.PI;
        u = u.add(Vector.fromAngle(randomAngle).mult(this.w_noise));

        return u;
    }

    private void ginelliStep(List<Sheep> nb, double dt) {
        double sx = this.e.x, sy = this.e.y;                // drop this line if self is excluded
        int n = 0;
        for (Sheep o : nb) {
            if (this.r.distanceTo(o.r) <= this.ginelliR0) { sx += o.e.x; sy += o.e.y; n++; }
        }

        if (this.nextState == STATE_GRAZING) {              // stationary: no motion, no turning
            this.nextPhi = this.phi;
            this.v = 0.0;
            this.nextPosition = this.r;
            return;
        }

        double meanHeading = (n == 0) ? this.phi.toRadians() : Math.atan2(sy, sx);
        double psi = (random.nextDouble() * 2.0 - 1.0) * this.ginelliEta * Math.PI;
        this.nextPhi = new Angle(meanHeading + psi);

        this.v = this.v_walk * this.speedFactor();                               // v1 = 0.15 m/s, no rho ramp
        this.nextPosition = this.r.add(this.nextPhi.toVector().mult(this.v * dt));
    }


    public Vector getPosition() { return this.r; }
    public Vector getDirection() { return this.e; }
    public int getState() { return this.q; }

    // return the paramteres
    public double getHunger()   { return hunger; }
    public double getHealth()   { return health; }
    public double getAgeYears() { return age; }
}