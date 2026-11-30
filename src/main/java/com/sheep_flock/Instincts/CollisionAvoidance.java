package com.sheep_flock.Instincts;

import com.sheep_flock.Action;
import com.sheep_flock.Entity;
import com.sheep_flock.Main;
import com.sheep_flock.MathUtils;

// collision avoidance based on Jadhav et al.'s 2023 findings
public class CollisionAvoidance extends Instinct{

    //repulsion radius, 2m in the paper
    public static final float dRep = 40f;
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

        float norm = (float) Math.sqrt(pushX * pushX + pushY * pushY);
        float away = norm < 1e-4f
                ? entity.getCurrentAngle() + (float) Math.PI
                : (float)MathUtils.angleOf(-pushX / norm, -pushY / norm);

        // rho_a = 2 saturating: one neighbour -> 0.66, three or more -> 1.0
        float intensity = Math.min(1f, inside * (2f / 3f));
        float speed = Math.max(entity.getCurrentSpeed(), 25f);
        return new Action(MathUtils.normalizeAngle(away), speed, intensity);

        //return new Action(0, 100, 1);
    }
}
