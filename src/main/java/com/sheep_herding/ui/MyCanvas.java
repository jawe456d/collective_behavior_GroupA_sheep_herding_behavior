package com.sheep_herding.ui;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

public class MyCanvas {

    private final Canvas canvas;
    private final GraphicsContext gc;
    private final double worldWidth;
    private final double worldHeight;
    private final double zoomFactor;

    private static final double MARGIN = 24.0;
    private static final double MAX_ZOOM = 64.0;

    private Color fillColor = Color.BLACK;
    private Color strokeColor = Color.BLACK;
    private double lineWidth = 1.0;

    // Viewport transform (world meters -> screen pixels, Y-up)
    private double scale = 1.0;
    private double offsetX = 0.0;
    private double offsetY = 0.0;
    private double zoom = 1.0;
    private double panX = 0.0;
    private double panY = 0.0;

    public MyCanvas(double initialWidth, double initialHeight, double worldWidth, double worldHeight) {
        this(initialWidth, initialHeight, worldWidth, worldHeight, 1.1);
    }

    public MyCanvas(double initialWidth, double initialHeight, double worldWidth, double worldHeight,
                    double zoomFactor) {
        if (!Double.isFinite(zoomFactor) || zoomFactor <= 1.0) {
            throw new IllegalArgumentException("Zoom factor must be a finite number greater than 1");
        }
        this.canvas = new Canvas(initialWidth, initialHeight);
        this.gc = canvas.getGraphicsContext2D();
        this.worldWidth = worldWidth;
        this.worldHeight = worldHeight;
        this.zoomFactor = zoomFactor;
        updateViewport();
    }

    public Canvas getCanvas() { return canvas; }

    public void resize(double width, double height) {
        if (width <= 0 || height <= 0) return;
        canvas.setWidth(width);
        canvas.setHeight(height);
        updateViewport();
    }

    private void updateViewport() {
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        double usableW = Math.max(1.0, w - 2 * MARGIN);
        double usableH = Math.max(1.0, h - 2 * MARGIN);
        double fitScale = Math.min(usableW / worldWidth, usableH / worldHeight);
        this.scale = fitScale * zoom;
        this.offsetX = (w - worldWidth * scale) / 2.0;
        this.offsetY = (h - worldHeight * scale) / 2.0;
        constrainPan();
    }

    public double toScreenX(double worldX) {
        return offsetX + panX + worldX * scale;
    }

    public double toScreenY(double worldY) {
        // Flip Y so (0,0) is bottom-left as in standard Cartesian simulation coordinates
        return canvas.getHeight() - (offsetY + worldY * scale) + panY;
    }

    public double toScreenLength(double worldMeters) {
        return worldMeters * scale;
    }

    public void clean(Color backgroundColor) {
        gc.setFill(backgroundColor);
        gc.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());

        // Draw pasture boundary frame
        gc.setStroke(Color.gray(0.65));
        gc.setLineWidth(1.2);
        gc.strokeRect(offsetX + panX, offsetY + panY, worldWidth * scale, worldHeight * scale);
    }

    public boolean zoom(double scrollDeltaY, double anchorX, double anchorY) {
        if (scrollDeltaY == 0.0) {
            return false;
        }

        double anchorWorldX = (anchorX - offsetX - panX) / scale;
        double anchorWorldY = (canvas.getHeight() + panY - offsetY - anchorY) / scale;
        double previousZoom = zoom;
        zoom = (scrollDeltaY > 0.0)
                ? Math.min(MAX_ZOOM, zoom * zoomFactor)
                : Math.max(1.0, zoom / zoomFactor);
        if (zoom == previousZoom) {
            return false;
        }

        updateViewport();
        panX = anchorX - offsetX - anchorWorldX * scale;
        panY = anchorY - canvas.getHeight() + offsetY + anchorWorldY * scale;
        constrainPan();
        return true;
    }

    public void panBy(double deltaX, double deltaY) {
        panX += deltaX;
        panY += deltaY;
        constrainPan();
    }

    private void constrainPan() {
        double width = canvas.getWidth();
        double height = canvas.getHeight();
        double fieldWidth = worldWidth * scale;
        double fieldHeight = worldHeight * scale;

        if (fieldWidth <= width - 2 * MARGIN) {
            panX = 0.0;
        } else {
            double minPanX = width - MARGIN - offsetX - fieldWidth;
            double maxPanX = MARGIN - offsetX;
            panX = Math.max(minPanX, Math.min(maxPanX, panX));
        }

        if (fieldHeight <= height - 2 * MARGIN) {
            panY = 0.0;
        } else {
            double minPanY = height - MARGIN - offsetY - fieldHeight;
            double maxPanY = MARGIN - offsetY;
            panY = Math.max(minPanY, Math.min(maxPanY, panY));
        }
    }

    public boolean isFieldClipped() {
        double left = toScreenX(0.0);
        double right = toScreenX(worldWidth);
        double top = toScreenY(worldHeight);
        double bottom = toScreenY(0.0);
        return left < 0.0 || right > canvas.getWidth()
                || top < 0.0 || bottom > canvas.getHeight();
    }

    public void save() { gc.save(); }
    public void restore() { gc.restore(); }

    public void setFillColor(Color c) { this.fillColor = c; }
    public void setStrokeColor(Color c) { this.strokeColor = c; }
    public void setLineWidth(double w) { this.lineWidth = w; }

    public void rotate(double angleRadians, double worldPivotX, double worldPivotY) {
        double px = toScreenX(worldPivotX);
        double py = toScreenY(worldPivotY);
        gc.translate(px, py);
        // Negative angle in screen space because screen Y points downward
        gc.rotate(-Math.toDegrees(angleRadians));
        gc.translate(-px, -py);
    }

    public void drawOval(double worldX, double worldY, double worldRx, double worldRy, boolean stroke) {
        double cx = toScreenX(worldX);
        double cy = toScreenY(worldY);
        double rx = toScreenLength(worldRx);
        double ry = toScreenLength(worldRy);
        gc.setFill(fillColor);
        gc.fillOval(cx - rx, cy - ry, 2 * rx, 2 * ry);
        if (stroke) {
            gc.setStroke(strokeColor);
            gc.setLineWidth(lineWidth);
            gc.strokeOval(cx - rx, cy - ry, 2 * rx, 2 * ry);
        }
    }

    public void drawPolygon(double[] worldXs, double[] worldYs) {
        int n = worldXs.length;
        double[] sx = new double[n];
        double[] sy = new double[n];
        for (int i = 0; i < n; i++) {
            sx[i] = toScreenX(worldXs[i]);
            sy[i] = toScreenY(worldYs[i]);
        }
        gc.setFill(fillColor);
        gc.fillPolygon(sx, sy, n);
    }

    public void drawPolyline(double[] worldXs, double[] worldYs, double opacity) {
        if (worldXs.length < 2) return;
        gc.save();
        gc.setGlobalAlpha(opacity);
        gc.setStroke(strokeColor);
        gc.setLineWidth(lineWidth);
        double[] sx = new double[worldXs.length];
        double[] sy = new double[worldYs.length];
        for (int i = 0; i < worldXs.length; i++) {
            sx[i] = toScreenX(worldXs[i]);
            sy[i] = toScreenY(worldYs[i]);
        }
        gc.strokePolyline(sx, sy, sx.length);
        gc.restore();
    }

    public void drawStatusOverlay(String text, double fontSize, Color textColor, Color bgColor) {
        if (text == null || text.isEmpty()) return;
        String[] lines = text.split("\\R");
        double lineHeight = fontSize + 5.0;
        double boxW = 290.0;
        double boxH = lines.length * lineHeight + 14.0;

        gc.save();
        gc.setFill(bgColor);
        gc.fillRoundRect(12, 12, boxW, boxH, 8, 8);
        gc.setFill(textColor);
        gc.setFont(Font.font("Monospaced", fontSize));
        for (int i = 0; i < lines.length; i++) {
            gc.fillText(lines[i], 20, 12 + fontSize + 4 + i * lineHeight);
        }
        gc.restore();
    }
}