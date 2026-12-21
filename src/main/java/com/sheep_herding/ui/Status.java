package com.sheep_herding.ui;

import com.sheep_herding.Params;
import javafx.scene.paint.Color;

import java.util.Locale;

public class Status {

    private final boolean visible;
    private final double fontSize;
    private final Color textColor;
    private final Color bgColor;

    private final boolean showTime;
    private final boolean showPolarization;
    private final boolean showCohesion;
    private final boolean showElongation;
    private final boolean showDogMetrics;
    private final boolean showStates;
    private boolean dogVisible = true;   // view filter set by the Dog ON/OFF button
    private final boolean showVitals;

    public Status(Params gfxParams) {
        this.visible = gfxParams.getBoolean("status.visible", true);
        this.fontSize = gfxParams.getDouble("status.font_size_px", 13.0);
        this.textColor = Color.web(gfxParams.getString("status.text_color", "#111111"));
        this.bgColor = Color.web(gfxParams.getString("status.panel_bg_color", "rgba(255, 255, 255, 0.82)"));

        this.showTime = gfxParams.getBoolean("status.show_time", true);
        this.showPolarization = gfxParams.getBoolean("status.show_polarization", true);
        this.showCohesion = gfxParams.getBoolean("status.show_cohesion", true);
        this.showElongation = gfxParams.getBoolean("status.show_elongation", true);
        this.showDogMetrics = gfxParams.getBoolean("status.show_dog_metrics", true);
        this.showStates = gfxParams.getBoolean("status.show_states", true);
        this.showVitals = gfxParams.getBoolean("status.show_vitals", true);
    }

    /** Hides the dog block in the HUD without touching the recorded data. */
    public void setDogVisible(boolean visible) {
        this.dogVisible = visible;
    }

    public void draw(MyCanvas canvas, ReplayData.MetricsSnapshot m, int frameIndex, int totalFrames,
                     double meanHunger, double meanHealth) {
        if (!visible || m == null) return;

        StringBuilder sb = new StringBuilder();
        if (showTime) {
            sb.append(String.format(Locale.US, "Time: %.1fs (step %d | %d/%d)%n",
                    m.timeSec, m.step, frameIndex + 1, totalFrames));
        }
        if (showPolarization) {
            sb.append(String.format(Locale.US, "Polarization P: %.3f%n", m.polarization));
        }
        if (showCohesion) {
            sb.append(String.format(Locale.US, "Cohesion C:     %.2f m%n", m.cohesion));
        }
        if (showElongation) {
            sb.append(String.format(Locale.US, "Elongation E:   %.3f%n", m.elongation));
        }
        if (showDogMetrics && m.dogState >= 0) {
            String dogMode = (m.dogState == 0) ? "DRIVING" : "COLLECTING";
            String slowTag = (m.dogSlow == 1) ? " [SLOW]" : "";
            sb.append(String.format(Locale.US, "Dog: %s%s (lat=%.1fm)%n", dogMode, slowTag, m.dogLateral));
        }
        if (showStates) {
            sb.append(String.format(Locale.US, "States: G=%d | F=%d | E=%d",
                    m.nGrazing, m.nForaging, m.nEscaping));
        }

        if (showVitals) {
            sb.append(String.format(Locale.US, "%nHunger %.2f | Health %.2f (mean)",
                    meanHunger, meanHealth));
        }

        canvas.drawStatusOverlay(sb.toString().trim(), fontSize, textColor, bgColor);
    }
}