package com.sheep_herding.ui;

import com.sheep_herding.Params;
import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.scene.Cursor;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Slider;
import javafx.scene.image.Image;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

import java.io.File;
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
    private Slider timelineSlider;

    @Override
    public void start(Stage primaryStage) throws Exception {
        this.gfxParams = new Params("graphics_parameters.json");
        this.replayData = new ReplayData(pendingMovementFile, pendingMetricsFile);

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

        HBox bottomBar = new HBox(10, startButton, stopButton, previousButton, nextButton, timelineSlider);
        bottomBar.setAlignment(Pos.CENTER_LEFT);
        bottomBar.setPadding(new Insets(8, 12, 8, 12));
        bottomBar.setStyle("-fx-background-color: #E0E4DF; -fx-border-color: #BDBDBD; -fx-border-width: 1 0 0 0;");
        updatePlaybackControls();

        BorderPane root = new BorderPane();
        root.setCenter(canvasPane);
        root.setBottom(bottomBar);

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

        // 4. Draw Status metrics panel
        ReplayData.MetricsSnapshot metrics = replayData.getMetricsAtFrame(frameIndex);
        statusOverlay.draw(myCanvas, metrics, frameIndex, replayData.getFrameCount());
    }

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