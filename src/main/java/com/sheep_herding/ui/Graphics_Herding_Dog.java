package com.sheep_herding.ui;

import com.sheep_herding.Params;
import javafx.scene.paint.Color;

public class Graphics_Herding_Dog implements Graphics_Shape {

    private final double rx;
    private final double ry;
    private final double tailLength;
    private final Color color;

    public Graphics_Herding_Dog(Params gfxParams) {
        double scaleMult = gfxParams.getDouble("window.visual_scale_multiplier", 2.5);
        this.rx = 0.5 * gfxParams.getDouble("dog.length_m", 0.95) * scaleMult;
        this.ry = 0.5 * gfxParams.getDouble("dog.width_m", 0.45) * scaleMult;
        this.tailLength = gfxParams.getDouble("dog.tail_length_m", 0.35) * scaleMult;
        this.color = Color.web(gfxParams.getString("dog.color", "#000000"));
    }

    @Override
    public void draw(MyCanvas canvas, double x, double y, double vx, double vy, int state) {
        double angle = Math.atan2(vy, vx);
        canvas.save();
        canvas.rotate(angle, x, y);

        canvas.setFillColor(color);

        // 1. Single-layer black body oval
        canvas.drawOval(x, y, rx, ry, false);

        // 2. Head oval at the front (+X)
        double headRx = rx * 0.42;
        double headRy = ry * 0.58;
        canvas.drawOval(x + rx * 0.78, y, headRx, headRy, false);

        // 3. Triangular tail at the back (-X)
        double tailBaseX = x - rx * 0.85;
        double tailHalfBase = ry * 0.42;
        double[] tx = { tailBaseX, tailBaseX, tailBaseX - tailLength };
        double[] ty = { y + tailHalfBase, y - tailHalfBase, y };
        canvas.drawPolygon(tx, ty);

        canvas.restore();
    }
}