package com.sheep_herding.ui;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.*;

public class ReplayData {

    public static class AgentSnapshot {
        public final int agentId;
        public final String role; // "sheep" or "dog"
        public final double x, y;
        public final double vx, vy;
        public final int state;
        public final double hunger, health, age;

        public AgentSnapshot(int agentId, String role, double x, double y, double vx, double vy, int state,
                             double hunger, double health, double age) {
            this.agentId = agentId;
            this.role = role;
            this.x = x; this.y = y; this.vx = vx; this.vy = vy; this.state = state;
            this.hunger = hunger; this.health = health; this.age= age;
        }
    }

    public static class MetricsSnapshot {
        public final int step;
        public final double timeSec;
        public final double polarization;
        public final double cohesion;
        public final double elongation;
        public final double dogLongitudinal;
        public final double dogLateral;
        public final int dogState;
        public final int dogSlow;
        public final int nGrazing, nForaging, nEscaping;

        public MetricsSnapshot(int step, double timeSec, double polarization, double cohesion,
                               double elongation, double dogLongitudinal, double dogLateral,
                               int dogState, int dogSlow, int nGrazing, int nForaging, int nEscaping) {
            this.step = step;
            this.timeSec = timeSec;
            this.polarization = polarization;
            this.cohesion = cohesion;
            this.elongation = elongation;
            this.dogLongitudinal = dogLongitudinal;
            this.dogLateral = dogLateral;
            this.dogState = dogState;
            this.dogSlow = dogSlow;
            this.nGrazing = nGrazing;
            this.nForaging = nForaging;
            this.nEscaping = nEscaping;
        }
    }

    private final List<Integer> steps = new ArrayList<>();
    private final Map<Integer, List<AgentSnapshot>> framesByStep = new LinkedHashMap<>();
    private final Map<Integer, MetricsSnapshot> metricsByStep = new LinkedHashMap<>();

    public ReplayData(File movementFile, File metricsFile) throws IOException {
        loadMovements(movementFile);
        if (metricsFile != null && metricsFile.exists()) {
            loadMetrics(metricsFile);
        }
    }

    private void loadMovements(File file) throws IOException {
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line = br.readLine(); // skip header
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] p = line.split(",");
                int step = Integer.parseInt(p[0].trim());
                int agentId = Integer.parseInt(p[1].trim());
                String role = p[2].trim();
                double x = Double.parseDouble(p[3].trim());
                double y = Double.parseDouble(p[4].trim());
                double vx = Double.parseDouble(p[5].trim());
                double vy = Double.parseDouble(p[6].trim());
                int state = Integer.parseInt(p[7].trim());

                double hunger   = (p.length > 8)  ? Double.parseDouble(p[8].trim())  : 0.0;
                double health   = (p.length > 9)  ? Double.parseDouble(p[9].trim())  : 1.0;
                double age = (p.length > 10) ? Double.parseDouble(p[10].trim()) : 0.0;

                framesByStep.computeIfAbsent(step, k -> {
                    steps.add(k);
                    return new ArrayList<>();
                }).add(new AgentSnapshot(agentId, role, x, y, vx, vy, state, hunger, health, age));
            }
        }
    }

    private void loadMetrics(File file) throws IOException {
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line = br.readLine(); // skip header
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] p = line.split(",");
                int step = Integer.parseInt(p[0].trim());
                metricsByStep.put(step, new MetricsSnapshot(
                        step,
                        Double.parseDouble(p[1].trim()),
                        Double.parseDouble(p[2].trim()),
                        Double.parseDouble(p[3].trim()),
                        Double.parseDouble(p[4].trim()),
                        Double.parseDouble(p[5].trim()),
                        Double.parseDouble(p[6].trim()),
                        Integer.parseInt(p[7].trim()),
                        Integer.parseInt(p[8].trim()),
                        Integer.parseInt(p[9].trim()),
                        Integer.parseInt(p[10].trim()),
                        Integer.parseInt(p[11].trim())
                ));
            }
        }
    }

    public int getFrameCount() { return steps.size(); }
    public int getStepAtFrame(int frameIndex) { return steps.get(frameIndex); }
    public List<AgentSnapshot> getAgentsAtFrame(int frameIndex) {
        return framesByStep.getOrDefault(steps.get(frameIndex), Collections.emptyList());
    }
    public MetricsSnapshot getMetricsAtFrame(int frameIndex) {
        return metricsByStep.get(steps.get(frameIndex));
    }
}