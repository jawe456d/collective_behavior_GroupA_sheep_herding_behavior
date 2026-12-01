package com.sheep_herding;

import java.io.File;

import com.sheep_herding.ui.Graphics;

public class Main {

    public static void main(String[] args) {
        String configPath = (args.length > 0) ? args[0] : "parameters.json";
        Params parameters = new Params(configPath);

        long minSeed = parameters.getInt("simulation.min_seed", 42);
        int nRepetitions = parameters.getInt("logging.n_repetitions", 1);
        int nLogMovement = parameters.getInt("logging.n_log_movement", 1);
        boolean computeVideo = parameters.getBoolean("logging.compute_video", false);

        // If compute_video is enabled, guarantee at least the first run records movement
        int effectiveLogMovement = Math.max(nLogMovement, computeVideo ? 1 : 0);

        File firstMovementFile = null;
        File firstMetricsFile = null;

        System.out.printf("Starting %d simulation run(s) [condition: %s, min_seed: %d]...%n",
                nRepetitions,
                parameters.getBoolean("modes.jadhav_only", false) ? "jadhav_only" : "combined",
                minSeed);

        for (int rep = 0; rep < nRepetitions; rep++) {
            long currentSeed = minSeed + rep;
            boolean recordMovement = (rep < effectiveLogMovement);

            Simulation sim = new Simulation(parameters, currentSeed, recordMovement);
            sim.runAll();

            if (rep == 0 && sim.getMovementFile() != null) {
                firstMovementFile = sim.getMovementFile();
                firstMetricsFile = sim.getMetricsFile();
            }

            if ((rep + 1) % 10 == 0 || rep == nRepetitions - 1) {
                System.out.printf("Completed run %d / %d (seed=%d)%n", rep + 1, nRepetitions, currentSeed);
            }
        }

        System.out.println("All simulation runs completed.");

        // Automatically launch JavaFX replay/video visualization if requested
        if (computeVideo && firstMovementFile != null) {
            double dt = parameters.getDouble("simulation.dt", 1.0);
            Graphics.launchReplay(firstMovementFile, firstMetricsFile, parameters, dt);
        }
    }
}