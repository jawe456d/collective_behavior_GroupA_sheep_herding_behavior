package com.sheep_herding;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class Simulation {

    private final Params parameters;
    private final long seed;
    private final Random random;
    private final String conditionName;

    private final double dt;
    private final double maxTimeSec;
    private final double delayDogApparition;
    private final double fieldX;
    private final double fieldY;
    private final Vector targetPosition;
    private final boolean dogAllowed;
    private boolean enableDog;
    private final boolean canCrossBoundaries;

    private final List<Sheep> flock;
    private Herding_Dog dog;

    private int stepCount;
    private double elapsedTime;
    private boolean finished;

    // Logging configuration
    private final boolean logMetrics;
    private final boolean logMovement;
    private final int logIntervalSteps;
    private final String logFolder;
    private final String logName;
    private BufferedWriter metricsWriter;
    private BufferedWriter movementWriter;
    private File movementFile;
    private File metricsFile;

    public Simulation(Params parameters, long seed, boolean logMovement) {
        this.parameters = parameters;
        this.seed = seed;
        this.random = new Random(seed);

        boolean jadhavOnly = parameters.getBoolean("modes.jadhav_only", false);
        this.conditionName = jadhavOnly ? "jadhav" : "combined";

        this.dt = parameters.getDouble("simulation.dt", 1.0);
        this.maxTimeSec = parameters.getDouble("simulation.max_time_sec", 370.0);
        this.delayDogApparition = parameters.getDouble("simulation.delay_dog_apparition", 0.0);
        this.fieldX = parameters.getDouble("simulation.field_x", 250.0);
        this.fieldY = parameters.getDouble("simulation.field_y", 250.0);
        this.targetPosition = new Vector(
                parameters.getDouble("simulation.target_x", 210.0),
                parameters.getDouble("simulation.target_y", 210.0)
        );
        this.dogAllowed = parameters.getBoolean("modes.enable_dog", true);
        this.enableDog = dogAllowed;
        this.canCrossBoundaries = parameters.getBoolean("modes.can_cross_boundaries", true);

        this.logMetrics = parameters.getBoolean("logging.log_metrics", true);
        this.logMovement = logMovement;
        this.logIntervalSteps = Math.max(1, parameters.getInt("logging.log_interval_steps", 1));
        this.logFolder = parameters.getString("logging.log_folder", "log");
        this.logName = parameters.getString("logging.log_name", "").trim();

        this.flock = new ArrayList<>();
        this.stepCount = 0;
        this.elapsedTime = 0.0;
        this.finished = false;

        initializeEntities();
        initializeLoggers();
    }

    private void initializeEntities() {
        int nSheep = parameters.getInt("simulation.n_sheep", 14);
        double initFlockX = parameters.getDouble("simulation.initial_flock_x", 40.0);
        double initFlockY = parameters.getDouble("simulation.initial_flock_y", 40.0);
        double initRadius = parameters.getDouble("simulation.initial_flock_radius", 8.0);
        //Vector flockCenter = new Vector(initFlockX, initFlockY);

        // Keep the spawn disk inside the pasture. With can_cross_boundaries=false a sheep
        // placed outside would be clamped on the very first step, which stacks the flock
        // against the fence, so the disk is clipped here instead.
        double[] clip = clipSpawnDisk(initFlockX, initFlockY, initRadius);
        double centerX = clip[0];
        double centerY = clip[1];
        double radius = clip[2];
        Vector flockCenter = new Vector(centerX, centerY);


        // Spawn sheep uniformly within disk of radius initial_flock_radius
        for (int i = 0; i < nSheep; i++) {
            double r = initRadius * Math.sqrt(random.nextDouble());
            double theta = (random.nextDouble() * 2.0 - 1.0) * Math.PI;
            Vector pos = new Vector(
                    initFlockX + r * Math.cos(theta),
                    initFlockY + r * Math.sin(theta)
            );
            Angle heading = new Angle((random.nextDouble() * 2.0 - 1.0) * Math.PI);
            flock.add(new Sheep(parameters, pos, heading, random));
        }

        // Spawn herding dog behind the flock along the target -> flock axis
        if (enableDog && delayDogApparition <= 0.0) {
            initializeDog(flockCenter);
        }
    }

    // the dog will appear at "initial_dog_distance" of the flock barycenter
    private void initializeDog(Vector flockCenter) {
        double dogDist = parameters.getDouble("simulation.initial_dog_distance", 15.0);
        Vector flockToTarget = targetPosition.sub(flockCenter);
        Vector behindDir = (flockToTarget.norm() > 1e-9)
                ? flockToTarget.normalize().mult(-1.0)
                : new Vector(-1.0, -1.0).normalize();
        Vector dogStartPos = flockCenter.add(behindDir.mult(dogDist));
        Angle dogHeading = Angle.fromVector(flockToTarget);
        this.dog = new Herding_Dog(parameters, dogStartPos, dogHeading);
    }
    /**
     * Returns {centerX, centerY, radius} for the spawn disk, guaranteed to lie inside
     * [0, fieldX] x [0, fieldY] when boundaries are closed.
     *
     * <p>The radius is first reduced to what the pasture can hold around the requested
     * centre; if that leaves less than 2 m of spread (centre hugging an edge or corner),
     * the centre is pulled inside first.
     */
    private double[] clipSpawnDisk(double requestedX, double requestedY, double requestedRadius) {
        final double minRadius = 2.0;

        double cx = requestedX;
        double cy = requestedY;
        double radius = Math.max(0.0, requestedRadius);

        if (canCrossBoundaries) {
            return new double[]{cx, cy, radius};   // open field: nothing to clip against
        }

        // Largest radius that still fits around (cx, cy) without leaving the pasture
        double maxRadius = Math.max(0.0, Math.min(Math.min(cx, fieldX - cx), Math.min(cy, fieldY - cy)));
        if (maxRadius >= minRadius) {
            return new double[]{cx, cy, Math.min(radius, maxRadius)};
        }

        // Centre too close to an edge or corner: move it inward, then keep what fits
        cx = Math.max(radius, Math.min(cx, fieldX - radius));
        cy = Math.max(radius, Math.min(cy, fieldY - radius));
        radius = Math.min(radius, Math.max(0.0, Math.min(Math.min(cx, fieldX - cx), Math.min(cy, fieldY - cy))));
        return new double[]{cx, cy, radius};
    }

    /**
     * Largest useful initial_flock_radius for the configured flock centre. The UI clamps
     * its text field against the same limit.
     */
    public double getMaxSpawnRadius() {
        double cx = parameters.getDouble("simulation.initial_flock_x", 40.0);
        double cy = parameters.getDouble("simulation.initial_flock_y", 40.0);
        if (canCrossBoundaries) {
            return 0.5 * Math.hypot(fieldX, fieldY);
        }
        return Math.max(0.0, Math.min(Math.min(cx, fieldX - cx), Math.min(cy, fieldY - cy)));
    }

    private void initializeLoggers() {
        File dir = new File(logFolder);
        if (!dir.exists()) {
            dir.mkdirs();
        }

        try {
            if (logMetrics) {
                metricsFile = new File(dir, buildLogFileName("metrics"));
                metricsWriter = new BufferedWriter(new FileWriter(metricsFile));
                metricsWriter.write("step,time_s,polarization,cohesion,elongation,dog_longitudinal,dog_lateral,dog_state,dog_slow,n_grazing,n_foraging,n_escaping\n");
            }

            if (logMovement) {
                movementFile = new File(dir, buildLogFileName("trajectories"));
                movementWriter = new BufferedWriter(new FileWriter(movementFile));
                movementWriter.write("step,agent_id,role,x,y,vx,vy,state\n");
            }

            // Record initial t = 0 snapshot
            recordLogs();
        } catch (IOException e) {
            throw new RuntimeException("Failed to initialize simulation log files", e);
        }
    }

    private String buildLogFileName(String logType) {
        String name = logName.isEmpty() ? conditionName : logName;
        return String.format("%s_%s_seed%d.csv", logType, name, seed);
    }

    /**
     * Advances the simulation by one discrete time step dt.
     */
    public void step() {
        if (finished) {
            return;
        }

        Vector dogPos = (enableDog && dog != null) ? dog.getPosition() : null;

        // 1. Synchronous sheep state & desire computation
        for (Sheep sheep : flock) {
            sheep.computeNextStep(flock, dogPos, dt);
        }
        for (Sheep sheep : flock) {
            sheep.commitMove();
            applyBoundaryConditions(sheep);
        }

        // 2. Herding dog update based on updated flock positions
        if (enableDog && dog != null) {
            dog.move(flock, targetPosition, dt);
        }

        stepCount++;
        elapsedTime = stepCount * dt;

        if (enableDog && dog == null && elapsedTime >= delayDogApparition) {
            initializeDog(computeFlockBarycenter());
        }

        if (stepCount % logIntervalSteps == 0) {
            recordLogs();
        }

        // Check stopping criteria: max duration or flock centroid reached target
        Vector barycenter = computeFlockBarycenter();
        double lDrive = parameters.getDouble("dog.l_drive", 7.48);
        // We end if we reached the target of the end of available time
        if (elapsedTime >= maxTimeSec
                || (enableDog && dog != null && barycenter.distanceTo(targetPosition) <= lDrive)) {
            finished = true;
            closeLoggers();
        }
    }

    /**
     * Runs the simulation until completion (headless batch execution).
     */
    public void runAll() {
        while (!finished) {
            step();
        }
    }

    private void applyBoundaryConditions(Sheep sheep) {
        if (canCrossBoundaries) {
            return; // Open field: sheep can cross boundaries freely
        }

        Vector pos = sheep.getPosition();
        double x = pos.x;
        double y = pos.y;

        // Blocked by pasture fences [0, fieldX] x [0, fieldY]
        double clampedX = Math.max(0.0, Math.min(fieldX, x));
        double clampedY = Math.max(0.0, Math.min(fieldY, y));

        if (clampedX != x || clampedY != y) {
            sheep.r = new Vector(clampedX, clampedY);
            // Reflect heading inward when hitting a fence
            double hx = (clampedX != x) ? -sheep.e.x : sheep.e.x;
            double hy = (clampedY != y) ? -sheep.e.y : sheep.e.y;
            sheep.phi = Angle.fromVector(new Vector(hx, hy));
            sheep.e = sheep.phi.toVector();
        }
    }

    private void recordLogs() {
        try {
            if (logMetrics && metricsWriter != null) {
                writeMetricsRow();
            }
            if (logMovement && movementWriter != null) {
                writeMovementRows();
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed writing simulation logs at step " + stepCount, e);
        }
    }

    private void writeMetricsRow() throws IOException {
        int n = flock.size();
        Vector barycenter = computeFlockBarycenter();

        // 1. Polarization P(t) & state counts
        Vector sumDir = new Vector(0.0, 0.0);
        int nGrazing = 0;
        int nForaging = 0;
        int nEscaping = 0;

        for (Sheep s : flock) {
            sumDir = sumDir.add(s.getDirection());
            if (s.getState() == Sheep.STATE_GRAZING) nGrazing++;
            else if (s.getState() == Sheep.STATE_FORAGING) nForaging++;
            else if (s.getState() == Sheep.STATE_ESCAPING) nEscaping++;
        }
        double polarization = (n > 0) ? sumDir.norm() / n : 0.0;

        // 2. Cohesion C(t): mean distance to flock barycenter
        double sumDist = 0.0;
        for (Sheep s : flock) {
            sumDist += s.getPosition().distanceTo(barycenter);
        }
        double cohesion = (n > 0) ? sumDist / n : 0.0;

        // 3. Elongation E(t) projected along collective flock heading
        Vector uLong = (sumDir.norm() > 1e-9) ? sumDir.normalize() : new Vector(1.0, 0.0);
        Vector uLat = new Vector(-uLong.y, uLong.x);

        double minLong = Double.POSITIVE_INFINITY, maxLong = Double.NEGATIVE_INFINITY;
        double minLat = Double.POSITIVE_INFINITY, maxLat = Double.NEGATIVE_INFINITY;
        for (Sheep s : flock) {
            Vector rel = s.getPosition().sub(barycenter);
            double projLong = rel.dot(uLong);
            double projLat = rel.dot(uLat);
            minLong = Math.min(minLong, projLong);
            maxLong = Math.max(maxLong, projLong);
            minLat = Math.min(minLat, projLat);
            maxLat = Math.max(maxLat, projLat);
        }
        double spanLong = (n > 1) ? (maxLong - minLong) : 0.0;
        double spanLat = (n > 1) ? (maxLat - minLat) : 0.0;
        double elongation = (spanLong + spanLat > 1e-9) ? (spanLong - spanLat) / (spanLong + spanLat) : 0.0;

        // 4. Dog relative coordinates in flock reference frame & dog states
        double dogLong = 0.0;
        double dogLat = 0.0;
        int dogState = -1;
        int dogSlow = 0;
        if (enableDog && dog != null) {
            Vector relDog = dog.getPosition().sub(barycenter);
            dogLong = relDog.dot(uLong);
            dogLat = relDog.dot(uLat);
            dogState = dog.q;
            dogSlow = dog.isSlow() ? 1 : 0;
        }

        metricsWriter.write(String.format(Locale.US,
                "%d,%.2f,%.5f,%.5f,%.5f,%.5f,%.5f,%d,%d,%d,%d,%d\n",
                stepCount, elapsedTime, polarization, cohesion, elongation,
                dogLong, dogLat, dogState, dogSlow, nGrazing, nForaging, nEscaping));
    }

    private void writeMovementRows() throws IOException {
        for (int i = 0; i < flock.size(); i++) {
            Sheep s = flock.get(i);
            movementWriter.write(String.format(Locale.US,
                    "%d,%d,sheep,%.4f,%.4f,%.5f,%.5f,%d\n",
                    stepCount, i, s.getPosition().x, s.getPosition().y,
                    s.getDirection().x, s.getDirection().y, s.getState()));
        }

        if (enableDog && dog != null) {
            movementWriter.write(String.format(Locale.US,
                    "%d,%d,dog,%.4f,%.4f,%.5f,%.5f,%d\n",
                    stepCount, flock.size(), dog.getPosition().x, dog.getPosition().y,
                    dog.e.x, dog.e.y, dog.q));
        }
    }

    public Vector computeFlockBarycenter() {
        if (flock.isEmpty()) return new Vector(0.0, 0.0);
        Vector sum = new Vector(0.0, 0.0);
        for (Sheep s : flock) {
            sum = sum.add(s.getPosition());
        }
        return sum.div(flock.size());
    }

    public void closeLoggers() {
        try {
            if (metricsWriter != null) {
                metricsWriter.flush();
                metricsWriter.close();
                metricsWriter = null;
            }
            if (movementWriter != null) {
                movementWriter.flush();
                movementWriter.close();
                movementWriter = null;
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public List<Sheep> getFlock() { return flock; }
    public Herding_Dog getDog() { return dog; }
    public Vector getTargetPosition() { return targetPosition; }
    public double getFieldX() { return fieldX; }
    public double getFieldY() { return fieldY; }
    public boolean isFinished() { return finished; }
    /**
     * Enables/disables the dog at any point, including mid-run. The next step stops
     * updating the dog and stops applying the dog-repulsion term (dogPos = null).
     */
    public void setDogEnabled(boolean enabled) {
        this.enableDog = dogAllowed && enabled;
    }

    public boolean isDogEnabled() { return enableDog; }

    /** Releases the log handles and leaves the loop before max_time_sec. */
    public void stop() {
        if (!finished) {
            finished = true;
            closeLoggers();
        }
    }
    public File getMovementFile() { return movementFile; }
    public File getMetricsFile() { return metricsFile; }
}