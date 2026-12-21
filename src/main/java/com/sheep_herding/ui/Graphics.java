package com.sheep_herding.ui;

import com.sheep_herding.Params;
import com.sheep_herding.Simulation;
import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.scene.Cursor;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class Graphics extends Application {

    // Static launch context passed from Main
    private static File pendingMovementFile;
    private static File pendingMetricsFile;
    private static Params pendingSimParams;
    private static double pendingDt;

    public static void launchReplay(File movementFile, File metricsFile, Params simParams, double dt) {
        pendingMovementFile = movementFile;
        pendingMetricsFile = metricsFile;
        pendingSimParams = simParams;
        pendingDt = dt;
        Application.launch(Graphics.class);
    }

    private ReplayData replayData;
    private Params gfxParams;
    private MyCanvas myCanvas;
    private Graphics_Sheep sheepShape;
    private Graphics_Herding_Dog dogShape;
    private Status statusOverlay;

    private Color bgColor;
    private Color targetColor;
    private double targetX;
    private double targetY;
    private double targetRadius;

    // Pencil settings
    private boolean pencilEnabled;
    private boolean pencilMulticolor;
    private Color pencilSheepColor;
    private Color pencilDogColor;
    private double pencilLineWidth;
    private double pencilOpacity;

    // Playback state
    private int currentFrame = 0;
    private boolean isPlaying = false;
    private boolean userDraggingSlider = false;
    private boolean panningCanvas = false;
    private double lastPanX;
    private double lastPanY;
    private double accumulatedSec = 0.0;
    private long lastNanoTime = 0L;

    private Button startButton;
    private Button stopButton;
    private Button previousButton;
    private Button nextButton;
    private Button disableDogButton;
    private Button rerunButton;
    private Button respawnButton;
    private TextField spawnRadiusField;
    private Label runInfoLabel;
    private Slider timelineSlider;

    private SheepColorMode colorMode = SheepColorMode.BEHAVIOR;
    private Color colorHungerLow, colorHungerHigh;
    private Color colorHealthLow, colorHealthHigh;
    private Color colorAgeLow, colorAgeHigh;
    private double ageMin, ageMax;

    // Live re-run state
    private Params simParams;
    private long currentSeed;
    private long rerunCounter = 0L;
    private boolean dogEnabled;
    private double spawnRadius;
    private boolean rerunning = false;
    // Live (non-blocking) simulation handle, used by the "apply now" dog toggle
    private Simulation liveSim;

    @Override
    public void start(Stage primaryStage) throws Exception {
        this.gfxParams = new Params("graphics_parameters.json");
        this.replayData = new ReplayData(pendingMovementFile, pendingMetricsFile);

        // Copy so UI overrides never leak into the batch config or into parameters.json
        this.simParams = (pendingSimParams != null) ? new Params(pendingSimParams) : null;
        this.currentSeed = (simParams != null) ? simParams.getInt("simulation.min_seed", 42) : 42L;
        this.dogEnabled = (simParams != null) && simParams.getBoolean("modes.enable_dog", true);
        this.spawnRadius = (simParams != null) ? simParams.getDouble("simulation.initial_flock_radius", 8.0) : 8.0;

        double winW = gfxParams.getDouble("window.width", 1000.0);
        double winH = gfxParams.getDouble("window.height", 900.0);
        String title = gfxParams.getString("window.title", "Sheep Herding Simulation Replay");

        double fieldX = (pendingSimParams != null) ? pendingSimParams.getDouble("simulation.field_x", 250.0) : 250.0;
        double fieldY = (pendingSimParams != null) ? pendingSimParams.getDouble("simulation.field_y", 250.0) : 250.0;
        this.targetX = (pendingSimParams != null) ? pendingSimParams.getDouble("simulation.target_x", 210.0) : 210.0;
        this.targetY = (pendingSimParams != null) ? pendingSimParams.getDouble("simulation.target_y", 210.0) : 210.0;
        this.targetRadius = gfxParams.getDouble("window.target_radius_m", 3.0);

        this.bgColor = Color.web(gfxParams.getString("window.background_color", "#F4F7F2"));
        this.targetColor = Color.web(gfxParams.getString("window.target_color", "#2E7D32"));

        this.pencilEnabled = gfxParams.getBoolean("pencil.enabled", true);
        this.pencilMulticolor = gfxParams.getBoolean("pencil.multicolor", false);
        this.pencilSheepColor = Color.web(gfxParams.getString("pencil.color_sheep", "#1E88E5"));
        this.pencilDogColor = Color.web(gfxParams.getString("pencil.color_dog", "#E53935"));
        this.pencilLineWidth = gfxParams.getDouble("pencil.line_width_px", 1.5);
        this.pencilOpacity = gfxParams.getDouble("pencil.opacity", 0.75);

        this.sheepShape = new Graphics_Sheep(gfxParams);
        this.dogShape = new Graphics_Herding_Dog(gfxParams);
        this.statusOverlay = new Status(gfxParams);

        this.colorHungerLow  = Color.web(gfxParams.getString("display.hunger_low_color",  "#D6E4F7"));
        this.colorHungerHigh = Color.web(gfxParams.getString("display.hunger_high_color", "#0D2E6B"));
        this.colorHealthLow  = Color.web(gfxParams.getString("display.health_low_color",  "#F5C9C9"));
        this.colorHealthHigh = Color.web(gfxParams.getString("display.health_high_color", "#6B0D0D"));
        this.colorAgeLow     = Color.web(gfxParams.getString("display.age_low_color",     "#E4EED2"));
        this.colorAgeHigh    = Color.web(gfxParams.getString("display.age_high_color",    "#2E4D0D"));
        this.ageMin = (simParams != null) ? simParams.getDouble("sheep.age_min_years", 1.0) : 1.0;
        this.ageMax = (simParams != null) ? simParams.getDouble("sheep.age_max_years", 8.0) : 8.0;

        double zoomFactor = gfxParams.getDouble("window.zoom_factor", 1.1);
        this.myCanvas = new MyCanvas(winW, winH - 50, fieldX, fieldY, zoomFactor);
        Canvas canvas = myCanvas.getCanvas();
        canvas.setOnScroll(event -> {
            if (myCanvas.zoom(event.getDeltaY(), event.getX(), event.getY())) {
                renderFrame(currentFrame);
            }
            updateCanvasCursor(canvas);
            event.consume();
        });
        canvas.setOnMousePressed(event -> {
            if (event.getButton() == MouseButton.PRIMARY && myCanvas.isFieldClipped()) {
                panningCanvas = true;
                lastPanX = event.getX();
                lastPanY = event.getY();
                updateCanvasCursor(canvas);
                event.consume();
            }
        });
        canvas.setOnMouseDragged(event -> {
            if (panningCanvas && event.isPrimaryButtonDown()) {
                double deltaX = event.getX() - lastPanX;
                double deltaY = event.getY() - lastPanY;
                myCanvas.panBy(deltaX, deltaY);
                lastPanX = event.getX();
                lastPanY = event.getY();
                renderFrame(currentFrame);
            }
        });
        canvas.setOnMouseReleased(event -> {
            if (event.getButton() == MouseButton.PRIMARY && panningCanvas) {
                panningCanvas = false;
                updateCanvasCursor(canvas);
                event.consume();
            }
        });
        canvas.setOnMouseEntered(event -> updateCanvasCursor(canvas));
        canvas.setOnMouseExited(event -> {
            if (!panningCanvas) {
                canvas.setCursor(Cursor.DEFAULT);
            }
        });

        // Canvas container that automatically resizes the canvas on window resize
        Pane canvasPane = new Pane(myCanvas.getCanvas());
        canvasPane.widthProperty().addListener((obs, oldV, newV) -> {
            myCanvas.resize(newV.doubleValue(), canvasPane.getHeight());
            renderFrame(currentFrame);
            updateCanvasCursor(canvas);
        });
        canvasPane.heightProperty().addListener((obs, oldV, newV) -> {
            myCanvas.resize(canvasPane.getWidth(), newV.doubleValue());
            renderFrame(currentFrame);
            updateCanvasCursor(canvas);
        });

        // Bottom control bar: [Start] [Stop] [Previous] [Next] [---- Slider ----]
        startButton = new Button("Start");
        stopButton = new Button("Stop");
        previousButton = new Button("Previous");
        nextButton = new Button("Next");
        startButton.setPrefWidth(70);
        stopButton.setPrefWidth(70);
        previousButton.setPrefWidth(85);
        nextButton.setPrefWidth(70);

        int maxFrame = Math.max(0, replayData.getFrameCount() - 1);
        timelineSlider = new Slider(0, maxFrame, 0);
        timelineSlider.setBlockIncrement(1);
        HBox.setHgrow(timelineSlider, Priority.ALWAYS);

        startButton.setOnAction(e -> {
            if (currentFrame >= maxFrame) {
                selectFrame(0);
            }
            isPlaying = true;
            lastNanoTime = 0L;
            accumulatedSec = 0.0;
            updatePlaybackControls();
        });

        stopButton.setOnAction(e -> stopPlayback());
        previousButton.setOnAction(e -> {
            stopPlayback();
            selectFrame(currentFrame - 1);
        });
        nextButton.setOnAction(e -> {
            stopPlayback();
            selectFrame(currentFrame + 1);
        });

        // Re-run controls: [Dog ON/OFF] [Rerun] [spawn r] [Rerun spread out]  <info>
        disableDogButton = new Button(dogEnabled ? "Dog: ON" : "Dog: OFF");
        disableDogButton.setPrefWidth(90);
        disableDogButton.setOnAction(e -> toggleDog());

        rerunButton = new Button("Rerun");
        rerunButton.setPrefWidth(70);
        rerunButton.setOnAction(e -> rerun(Collections.emptyMap(), "same"));

        spawnRadiusField = new TextField(String.format(java.util.Locale.US, "%.1f", spawnRadius));
        spawnRadiusField.setPrefWidth(60);
        spawnRadiusField.setPromptText("spawn r (m)");

        respawnButton = new Button("Rerun spread out");
        respawnButton.setPrefWidth(140);
        respawnButton.setOnAction(e -> rerunWithSpreadSpawn());

        runInfoLabel = new Label();
        runInfoLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: #555555;");
        updateRunInfo();

        // Freeze playback while user holds/drags slider; jump immediately on click/drag
        timelineSlider.setOnMousePressed(e -> userDraggingSlider = true);
        timelineSlider.setOnMouseReleased(e -> {
            userDraggingSlider = false;
            lastNanoTime = 0L;
            accumulatedSec = 0.0;
        });
        timelineSlider.valueProperty().addListener((obs, oldV, newV) -> {
            selectFrame((int) Math.round(newV.doubleValue()));
        });

        HBox runBar = new HBox(8, disableDogButton, rerunButton, spawnRadiusField, respawnButton, runInfoLabel);
        runBar.setAlignment(Pos.CENTER_LEFT);
        runBar.setPadding(new Insets(6, 12, 6, 12));
        runBar.setStyle("-fx-background-color: #EAEDE9; -fx-border-color: #BDBDBD; -fx-border-width: 1 0 0 0;");

        ToggleGroup colorGroup = new ToggleGroup();
        HBox colorBar = new HBox(6);
        colorBar.setAlignment(Pos.CENTER_LEFT);
        colorBar.setPadding(new Insets(6, 12, 6, 12));
        colorBar.setStyle("-fx-background-color: #EAEDE9; -fx-border-color: #BDBDBD; -fx-border-width: 1 0 0 0;");
        for (SheepColorMode mode : SheepColorMode.values()) {
            ToggleButton b = new ToggleButton(mode.label);
            b.setUserData(mode);
            b.setToggleGroup(colorGroup);
            b.setSelected(mode == colorMode);
            colorBar.getChildren().add(b);
        }


        colorGroup.selectedToggleProperty().addListener((obs, oldT, newT) -> {
            if (newT == null) {                       // never allow "nothing selected"
                if (oldT != null) oldT.setSelected(true);
                return;
            }
            colorMode = (SheepColorMode) newT.getUserData();
            renderFrame(currentFrame);
        });


        HBox bottomBar = new HBox(10, startButton, stopButton, previousButton, nextButton, timelineSlider);
        bottomBar.setAlignment(Pos.CENTER_LEFT);
        bottomBar.setPadding(new Insets(8, 12, 8, 12));
        bottomBar.setStyle("-fx-background-color: #E0E4DF; -fx-border-color: #BDBDBD; -fx-border-width: 1 0 0 0;");
        updatePlaybackControls();

        VBox topBars = new VBox(runBar, colorBar);
        BorderPane root = new BorderPane();
        root.setCenter(canvasPane);
        root.setBottom(bottomBar);
        root.setTop(topBars);


        Scene scene = new Scene(root, winW, winH);
        primaryStage.setTitle(title);
        primaryStage.setScene(scene);
        primaryStage.getIcons().add(new Image(Graphics.class.getResource("/logo.png").toExternalForm()));
        primaryStage.show();

        // Draw initial frame 0
        renderFrame(0);

        // Real-time playback timer driven by physical dt
        AnimationTimer timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (!isPlaying || userDraggingSlider || replayData.getFrameCount() <= 1) {
                    lastNanoTime = now;
                    return;
                }
                if (lastNanoTime == 0L) {
                    lastNanoTime = now;
                    return;
                }
                double elapsedRealSec = (now - lastNanoTime) / 1_000_000_000.0;
                lastNanoTime = now;
                accumulatedSec += elapsedRealSec;

                if (isPlaying && currentFrame < maxFrame) {
                    double frameDurationSec = getFrameDurationSeconds(currentFrame);
                    if (accumulatedSec >= frameDurationSec) {
                        accumulatedSec -= frameDurationSec;
                        selectFrame(currentFrame + 1);
                    }
                }

                if (currentFrame >= maxFrame) {
                    isPlaying = false;
                    updatePlaybackControls();
                }
            }
        };
        timer.start();
    }

    // ------------------------------------------------------------------
    // Live re-run and live dog toggle
    // ------------------------------------------------------------------

    /**
     * Applies the dog setting immediately: hides the dog in the current view (replay is
     * data-driven, so nothing can be removed retroactively) and, if a run is in flight,
     * switches it off for that run as well. Then re-runs headlessly so the recorded
     * frames already reflect the new setting.
     */
    private void toggleDog() {
        dogEnabled = !dogEnabled;
        disableDogButton.setText(dogEnabled ? "Dog: ON" : "Dog: OFF");
        applyDogVisibility();
        if (liveSim != null) {
            liveSim.setDogEnabled(dogEnabled);
        }
        rerun(Collections.emptyMap(), dogEnabled ? "dog-on" : "dog-off");
    }

    /** Greys out the dog in the HUD and skips dog glyphs in the current frame. */
    private void applyDogVisibility() {
        statusOverlay.setDogVisible(dogEnabled);
        renderFrame(currentFrame);
        updateRunInfo();
    }

    /** Re-runs with a larger initial spawn disk, so the flock starts spread out. */
    private void rerunWithSpreadSpawn() {
        double requested = spawnRadius;
        try {
            requested = Double.parseDouble(spawnRadiusField.getText().trim().replace(',', '.'));
        } catch (NumberFormatException ignored) {
            // keep the previous radius
        }
        // Largest disk that still fits inside the pasture around the flock centre, so the
        // spawned sheep never start outside the visible field.
        double maxRadius = spawnLimitFor(simParams);
        spawnRadius = (Double.isFinite(requested) && requested > 0.0)
                ? Math.min(requested, maxRadius)
                : Math.min(Math.max(8.0, 0.25 * maxRadius), maxRadius);
        spawnRadiusField.setText(String.format(java.util.Locale.US, "%.1f", spawnRadius));

        Map<String, Object> overrides = new LinkedHashMap<>();
        overrides.put("simulation.initial_flock_radius", spawnRadius);
        rerun(overrides, "spread" + (int) spawnRadius);
    }
    /**
     * Builds a parameter copy with the overrides, runs a fresh Simulation headlessly and
     * replaces the replay frame source. The stage stays open - no second Application.launch.
     */
    private void rerun(Map<String, Object> overrides, String tag) {
        if (rerunning || simParams == null) {
            return;
        }
        rerunning = true;
        stopPlayback();
        setReRunControlsDisabled(true);

        try {
            rerunCounter++;
            Params runParams = new Params(simParams)
                    .set("modes.enable_dog", dogEnabled)
                    .set("logging.compute_video", false)   // headless: never launch a nested JavaFX app
                    .set("logging.n_repetitions", 1)
                    .set("logging.n_log_movement", 1)
                    .set("logging.run_tag", "_ui" + rerunCounter + "_" + tag);
            for (Map.Entry<String, Object> override : overrides.entrySet()) {
                runParams.set(override.getKey(), override.getValue());
            }

            if (runParams.getBoolean("simulation.new_seed_on_rerun", true)) {
                currentSeed = 1 + java.util.concurrent.ThreadLocalRandom.current().nextInt(999_999);
            }

            Simulation sim = new Simulation(runParams, currentSeed, true);
            this.liveSim = sim;              // so the toggle can reach it mid-run
            sim.runAll();
            this.liveSim = null;

            File movementFile = sim.getMovementFile();
            File metricsFile = sim.getMetricsFile();
            if (movementFile == null) {
                throw new IllegalStateException("re-run produced no movement log");
            }

            this.simParams = runParams;
            this.replayData = new ReplayData(movementFile, metricsFile);
            this.pendingDt = runParams.getDouble("simulation.dt", pendingDt);
            this.currentFrame = 0;

            timelineSlider.setMax(Math.max(0, replayData.getFrameCount() - 1));
            timelineSlider.setValue(0);
            updatePlaybackControls();
            renderFrame(0);
            updateRunInfo();
        } catch (RuntimeException | IOException ex) {
            runInfoLabel.setText("Re-run failed: " + ex.getMessage());
            ex.printStackTrace();
        } finally {
            this.liveSim = null;
            setReRunControlsDisabled(false);
            rerunning = false;
        }
    }

    /**
     * Mirror of Simulation.clipSpawnDisk: largest initial_flock_radius that keeps the whole
     * spawn disk inside [0, fieldX] x [0, fieldY]. Returns the diagonal half-length when
     * boundaries are open, which is the point where a disk stops being meaningful.
     */
    private double spawnLimitFor(Params p) {
        if (p == null) {
            return 0.0;
        }
        double fieldX = p.getDouble("simulation.field_x", 250.0);
        double fieldY = p.getDouble("simulation.field_y", 250.0);
        if (p.getBoolean("modes.can_cross_boundaries", true)) {
            return 0.5 * Math.hypot(fieldX, fieldY);
        }
        double cx = p.getDouble("simulation.initial_flock_x", 40.0);
        double cy = p.getDouble("simulation.initial_flock_y", 40.0);
        return Math.max(0.0, Math.min(Math.min(cx, fieldX - cx), Math.min(cy, fieldY - cy)));
    }


    private void setReRunControlsDisabled(boolean disabled) {
        disableDogButton.setDisable(disabled);
        rerunButton.setDisable(disabled);
        spawnRadiusField.setDisable(disabled);
        respawnButton.setDisable(disabled);
    }

    private void updateRunInfo() {
        if (runInfoLabel == null) {
            return;
        }
        runInfoLabel.setText(String.format(java.util.Locale.US,
                "dog %s | spawn r=%.1f m | seed %d | run #%d",
                dogEnabled ? "ON" : "OFF", spawnRadius, currentSeed, rerunCounter));
    }


    private void stopPlayback() {
        isPlaying = false;
        lastNanoTime = 0L;
        accumulatedSec = 0.0;
        updatePlaybackControls();
    }

    private void selectFrame(int requestedFrame) {
        int maxFrame = replayData.getFrameCount() - 1;
        if (maxFrame < 0) {
            return;
        }

        int frame = Math.max(0, Math.min(requestedFrame, maxFrame));
        if (frame == currentFrame) {
            updatePlaybackControls();
            return;
        }

        currentFrame = frame;
        if (timelineSlider.getValue() != frame) {
            timelineSlider.setValue(frame);
        }
        renderFrame(currentFrame);
        updatePlaybackControls();
    }

    private void updatePlaybackControls() {
        int frameCount = replayData.getFrameCount();
        startButton.setDisable(isPlaying || frameCount <= 1);
        stopButton.setDisable(!isPlaying);
        previousButton.setDisable(frameCount == 0 || currentFrame == 0);
        nextButton.setDisable(frameCount == 0 || currentFrame >= frameCount - 1);
    }

    private void updateCanvasCursor(Canvas canvas) {
        if (panningCanvas) {
            canvas.setCursor(Cursor.CLOSED_HAND);
        } else if (myCanvas.isFieldClipped()) {
            canvas.setCursor(Cursor.OPEN_HAND);
        } else {
            canvas.setCursor(Cursor.DEFAULT);
        }
    }

    private double getFrameDurationSeconds(int frameIdx) {
        if (frameIdx + 1 < replayData.getFrameCount()) {
            ReplayData.MetricsSnapshot m0 = replayData.getMetricsAtFrame(frameIdx);
            ReplayData.MetricsSnapshot m1 = replayData.getMetricsAtFrame(frameIdx + 1);
            if (m0 != null && m1 != null && m1.timeSec > m0.timeSec) {
                return m1.timeSec - m0.timeSec;
            }
            int stepDiff = replayData.getStepAtFrame(frameIdx + 1) - replayData.getStepAtFrame(frameIdx);
            return Math.max(0.01, stepDiff * pendingDt);
        }
        return Math.max(0.01, pendingDt);
    }

    private void renderFrame(int frameIndex) {
        if (replayData.getFrameCount() == 0) return;

        myCanvas.clean(bgColor);

        // 1. Draw target destination marker
        myCanvas.setFillColor(targetColor);
        myCanvas.drawOval(targetX, targetY, targetRadius, targetRadius, false);

        // 2. Recompute and draw trajectories from frame 0 up to frameIndex (handles backward scrub cleanly)
        if (pencilEnabled && frameIndex > 0) {
            drawTrajectoriesUpTo(frameIndex);
        }

        // 3. Draw all entities at frameIndex
        List<ReplayData.AgentSnapshot> agents = replayData.getAgentsAtFrame(frameIndex);
        for (ReplayData.AgentSnapshot agent : agents) {
            if ("dog".equals(agent.role)) {
                dogShape.draw(myCanvas, agent.x, agent.y, agent.vx, agent.vy, agent.state);
            } else {
                sheepShape.draw(myCanvas, agent.x, agent.y, agent.vx, agent.vy, agent.state);
            }
        }

        // draw color for sheep
        for (ReplayData.AgentSnapshot agent : agents) {
            if ("dog".equals(agent.role)) {
                dogShape.draw(myCanvas, agent.x, agent.y, agent.vx, agent.vy, agent.state);
            } else {
                sheepShape.draw(myCanvas, agent.x, agent.y, agent.vx, agent.vy, agent.state,
                        bodyColorFor(agent));
            }
        }

        // 4. Draw Status metrics panel
        ReplayData.MetricsSnapshot metrics = replayData.getMetricsAtFrame(frameIndex);
        double sumHunger = 0.0, sumHealth = 0.0;
        int nSheep = 0;
        for (ReplayData.AgentSnapshot a : agents) {
            if ("sheep".equals(a.role)) {
                sumHunger += a.hunger;
                sumHealth += a.health;
                nSheep++;
            }
        }
        double meanHunger = (nSheep > 0) ? sumHunger / nSheep : 0.0;
        double meanHealth = (nSheep > 0) ? sumHealth / nSheep : 0.0;

        statusOverlay.draw(myCanvas, metrics, frameIndex, replayData.getFrameCount(),
                meanHunger, meanHealth);
        //statusOverlay.draw(myCanvas, metrics, frameIndex, replayData.getFrameCount());
    }

    /** null = keep the configured sheep body colour (Behaviour view). */
    private Color bodyColorFor(ReplayData.AgentSnapshot agent) {
        switch (colorMode) {
            case HUNGER: return colorHungerLow.interpolate(colorHungerHigh, clamp01(agent.hunger));
            case HEALTH: return colorHealthLow.interpolate(colorHealthHigh, clamp01(agent.health));
            case AGE:    return colorAgeLow.interpolate(colorAgeHigh,
                    clamp01((agent.age - ageMin) / Math.max(1e-9, ageMax - ageMin)));
            default:     return null;
        }
    }

    private static double clamp01(double t) { return Math.max(0.0, Math.min(1.0, t)); }

    private void drawTrajectoriesUpTo(int endFrame) {
        Map<Integer, List<double[]>> pathsByAgent = new LinkedHashMap<>();
        Map<Integer, String> roleByAgent = new HashMap<>();

        for (int f = 0; f <= endFrame; f++) {
            for (ReplayData.AgentSnapshot a : replayData.getAgentsAtFrame(f)) {
                pathsByAgent.computeIfAbsent(a.agentId, k -> new ArrayList<>()).add(new double[]{a.x, a.y});
                roleByAgent.putIfAbsent(a.agentId, a.role);
            }
        }

        // Count sheep for regular HSV hue spacing if multicolor is active
        int sheepCount = 0;
        for (String role : roleByAgent.values()) {
            if ("sheep".equals(role)) sheepCount++;
        }

        myCanvas.setLineWidth(pencilLineWidth);
        int sheepColorIdx = 0;

        for (Map.Entry<Integer, List<double[]>> entry : pathsByAgent.entrySet()) {
            int agentId = entry.getKey();
            List<double[]> pts = entry.getValue();
            if (pts.size() < 2) continue;

            String role = roleByAgent.get(agentId);
            Color trailColor;
            if (pencilMulticolor) {
                if ("dog".equals(role)) {
                    trailColor = Color.BLACK;
                } else {
                    double hue = (sheepCount > 0) ? (360.0 * sheepColorIdx / sheepCount) : 0.0;
                    trailColor = Color.hsb(hue, 0.85, 0.88);
                    sheepColorIdx++;
                }
            } else {
                trailColor = "dog".equals(role) ? pencilDogColor : pencilSheepColor;
            }

            double[] xs = new double[pts.size()];
            double[] ys = new double[pts.size()];
            for (int i = 0; i < pts.size(); i++) {
                xs[i] = pts.get(i)[0];
                ys[i] = pts.get(i)[1];
            }

            myCanvas.setStrokeColor(trailColor);
            myCanvas.drawPolyline(xs, ys, pencilOpacity);
        }
    }
}