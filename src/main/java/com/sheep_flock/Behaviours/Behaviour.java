package com.sheep_flock.Behaviours;

import java.util.*;

import com.sheep_flock.Action;
import com.sheep_flock.Entity;
import com.sheep_flock.Instincts.Instinct;
import com.sheep_flock.MathUtils;

public abstract class Behaviour {

    protected Set<Instinct> instincts;

    public Behaviour(){
        this.instincts = new LinkedHashSet<>();
    }

    public Action compute_before(Entity entity){
        Action aggregatedAction = new Action();
        for (Instinct instinct : instincts){
            aggregatedAction.aggregate(instinct.compute(entity));
        }
        return aggregatedAction.getAggregated();
    }

    public Action compute(Entity entity) {
        List<Instinct> active = new ArrayList<>();
        List<Action> actions = new ArrayList<>();
        int bestPriority = 0;

        for (Instinct instinct : instincts) {
            Action action = instinct.compute(entity);
            if (action.intensity() <= 0f) {
                continue;
            }
            active.add(instinct);
            actions.add(action);
            bestPriority = Math.max(bestPriority, instinct.priority());
        }
        if (actions.isEmpty()) {
            return new Action(0f, 0f, 0f);
        }

        // 1. an overriding instinct wins outright
        if (bestPriority > 0) {
            for (int i = 0; i < actions.size(); i++) {
                if (active.get(i).priority() == bestPriority) {
                    return new Action(actions.get(i).desiredAngle(),
                            actions.get(i).desiredSpeed(),
                            1f);
                }
            }
        }

        // 2. otherwise blend unit vectors (headings are radians from north)
        float x = 0f;
        float y = 0f;
        float speedSum = 0f;
        float weightSum = 0f;

        for (Action action : actions) {
            x += action.intensity() * MathUtils.headingX(action.desiredAngle());
            y += action.intensity() * MathUtils.headingY(action.desiredAngle());
            speedSum  += action.intensity() * action.desiredSpeed();
            weightSum += action.intensity();
        }
        float speed = speedSum / weightSum;

        if (Math.abs(x) < 1e-4f && Math.abs(y) < 1e-4f) {
            return new Action(entity.getCurrentAngle(), speed, weightSum);
        }
        return new Action(MathUtils.headingOf(x, y), speed, weightSum);
    }

}
