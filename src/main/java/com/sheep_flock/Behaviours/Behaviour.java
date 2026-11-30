package com.sheep_flock.Behaviours;

import java.util.HashSet;
import java.util.Set;

import com.sheep_flock.Action;
import com.sheep_flock.Entity;
import com.sheep_flock.Instincts.Instinct;
import com.sheep_flock.MathUtils;

public abstract class Behaviour {

    protected Set<Instinct> instincts;

    public Behaviour(){
        this.instincts = new HashSet<Instinct>();
    }

    public Action compute_before(Entity entity){
        Action aggregatedAction = new Action();
        for (Instinct instinct : instincts){
            aggregatedAction.aggregate(instinct.compute(entity));
        }
        return aggregatedAction.getAggregated();
    }

    public Action compute(Entity entity) {
        float x = 0f;
        float y = 0f;
        float speedSum = 0f;
        float weightSum = 0f;

        for (Instinct instinct : instincts) {
            Action action = instinct.compute(entity);
            if (action.intensity() <= 0f) {
                continue;
            }
            x += action.intensity() * MathUtils.directionX(action.desiredAngle());
            y += action.intensity() * MathUtils.directionY(action.desiredAngle());
            speedSum  += action.intensity() * action.desiredSpeed();
            weightSum += action.intensity();
        }
        if (weightSum <= 0f) {
            return new Action(0f, 0f, 0f);
        }
        if (Math.abs(x) < 1e-4f && Math.abs(y) < 1e-4f) {
            // instincts cancel out exactly: keep the current heading
            return new Action(entity.getCurrentAngle(), speedSum / weightSum, weightSum);
        }
        return new Action((float)MathUtils.angleOf(x, y), speedSum / weightSum, weightSum);
    }

}
