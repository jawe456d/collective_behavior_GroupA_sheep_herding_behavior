package com.sheep_flock.Instincts;

import com.sheep_flock.Action;
import com.sheep_flock.Entity;
import com.sheep_flock.Main;
import com.sheep_flock.MathUtils;

// collision avoidance based on Jadhav et al.'s 2023 findings
public class CollisionAvoidance extends Instinct{

    //repulsion radius, 2m in the paper, adapted to 0.5m here
    public static final float dRep = 10f;
    public static final float nominalSpeed = 25f;

    @Override
    public int priority() {
        return 1;
    }

    @Override
    public Action compute(Entity entity){
        Entity[] flock = Main.getAllEntities();
        float pushX = 0f;
        float pushY = 0f;
        int inside = 0;

        //check if there are any sheep
        if (flock == null) {
            return new Action(0f, 0f, 0f);
        }

        // check the position of each sheep in the flock
        for (Entity other : flock) {
            //ignore self
            if (other == entity) {
                continue;
            }
            float dx = other.getAbsoluteX() - entity.getAbsoluteX();
            float dy = other.getAbsoluteY() - entity.getAbsoluteY();
            //get the distance in a circle around the current shee
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            // if the other sheep is too far away then ignore it
            if (d <= 0f || d >= dRep) {
                continue;
            }
            //else change the variables and add a number to the number of sheep inside the radius
            pushX += dx / d;
            pushY += dy / d;
            inside++;
        }
        if (inside == 0) {
            return new Action(0f, 0f, 0f);
        }

        // movement vector that points away from the mean neighbour direction
        float awayX = -pushX;
        float awayY = -pushY;
        float norm = (float) Math.sqrt(awayX * awayX + awayY * awayY);

        float heading;
        if (norm < 1e-4f) {           // neighbours cancel out: keep turning on the spot
            heading = entity.getCurrentAngle() + (float) Math.PI;
        } else {
            heading = MathUtils.headingOf(awayX / norm, awayY / norm);
        }

        float speed = Math.max(entity.getCurrentSpeed(), nominalSpeed);
        return new Action(MathUtils.normalizeAngle(heading), speed, 1f);

        //return new Action(0, 100, 1);
    }
}
