package com.sheep_herding.ui;

import com.sheep_herding.Params;
import javafx.scene.paint.Color;

public class Graphics_Sheep implements Graphics_Shape {

    private final double rx;
    private final double ry;
    private final Color bodyColor;
    private final Color headColor;
    private final Color outlineColor;
    private final double outlineThickness;

    public Graphics_Sheep(Params gfxParams) {
        double scaleMult = gfxParams.getDouble("window.visual_scale_multiplier", 2.5);
        this.rx = 0.5 * gfxParams.getDouble("sheep.length_m", 1.1) * scaleMult;
        this.ry = 0.5 * gfxParams.getDouble("sheep.width_m", 0.55) * scaleMult;
        this.bodyColor = Color.web(gfxParams.getString("sheep.body_color", "#FFFFFF"));
        this.headColor = Color.web(gfxParams.getString("sheep.head_color", "#2B2B2B"));
        this.outlineColor = Color.web(gfxParams.getString("sheep.outline_color", "#1A1A1A"));
        this.outlineThickness = gfxParams.getDouble("sheep.outline_thickness_px", 1.2);

    }

    @Override
    public void draw(MyCanvas canvas, double x, double y, double vx, double vy, int state) {
        draw(canvas, x, y, vx, vy, state, bodyColor);
    }

    public void draw(MyCanvas canvas, double x, double y, double vx, double vy, int state, Color body) {
        double angle = Math.atan2(vy, vx);
        canvas.save();
        canvas.rotate(angle, x, y);

        canvas.setFillColor(body != null ? body : bodyColor);
        canvas.setStrokeColor(outlineColor);
        canvas.setLineWidth(outlineThickness);
        canvas.drawOval(x, y, rx, ry, true);

        double headRx = rx * 0.42;
        double headRy = ry * 0.55;
        canvas.setFillColor(headColor);
        canvas.drawOval(x + rx * 0.78, y, headRx, headRy, false);

        canvas.restore();
    }


}