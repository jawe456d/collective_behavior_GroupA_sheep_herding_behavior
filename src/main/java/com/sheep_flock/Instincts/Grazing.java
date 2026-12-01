package com.sheep_flock.Instincts;

import com.sheep_flock.Action;
import com.sheep_flock.Entity;
import com.sheep_flock.Main;
import com.sheep_flock.MathUtils;

public class Grazing extends Instinct {

    @Override
    public Action compute(Entity entity) {
        float speed = entity.getCurrentSpeed();
        if (speed == 0){
            speed = 50f;
        }
        float direction = entity.getCurrentAngle();
        // first version of grazing (Gomez et al)
        float influence = 0;
        float noiseDirection = (rand.nextFloat() * 2f - 1f) * 0.15f * (float) Math.PI;
        float desiredAngle = MathUtils.normalizeAngle(entity.getCurrentAngle() + noiseDirection); //placeholder, replace with generating a random noise between 1 and 0
        float phi = (influence) + 2 * desiredAngle;
        Action grazing_formula_1 = new Action((float) Math.PI/phi, speed, 1);

        // second version of grazing (Ginelli et al)
        // get the entities in a certain range and get all their angles, the average of that is the new angle
        Entity[] all_sheep = Main.getAllEntities();
        float dollyPosX = entity.getAbsoluteX();
        float dollyPosY= entity.getAbsoluteY();
        float[] all_directions = new float[all_sheep.length];
        float[] all_speeds = new float[all_sheep.length];
        float angle_noise = (float)(Math.random() * ((0.15 * Math.PI) - (-(0.15 * Math.PI))) + (-(0.15 * Math.PI)));
        //float angle_noise = 0; // to-do: make this btwn -pin and +pin
        float speed_sum = 0;
        float angle_sum = 0;
        float newAngle = 0;
        float newSpeed = 0;
        int i = 0;
        for (Entity sheep : all_sheep) {
            if (sheep != entity && (Math.abs(sheep.getAbsoluteX() - dollyPosX) < 75) && (Math.abs(sheep.getAbsoluteY() - dollyPosY) < 75)) {
                all_speeds[i] = sheep.getCurrentSpeed();
                speed_sum += sheep.getCurrentSpeed();
                all_directions[i] = sheep.getCurrentAngle();
                angle_sum += sheep.getCurrentAngle();
                i += 1;
            }
        }
        if (i != 0){
            float averageSpeed = speed_sum / i;
            float averageAngle = angle_sum/ i;
            newAngle = (averageAngle + angle_noise);
            newSpeed = (averageSpeed + entity.getCurrentSpeed())/2;
        }
        else{
            newAngle = angle_noise;
            newSpeed = entity.getCurrentSpeed() - angle_noise;
        }
        if (newSpeed < 4){
            newSpeed = newSpeed * 2;
        }

        Action grazing_formula_2 = new Action((float) newAngle, newSpeed, 1);

        return grazing_formula_2;
        //return new Action((float) Math.PI/2f, 100, 1);
        //entity.getCurrentSpeed();
    }

    // to-do: add the spreading out for each sheep and gathering into small groups
    // gather position and nu mber of sheep

    // to-do: collision avoidance
    //gather positions of closest sheep(?)

    // test: just try to stop

    public static Action stop(Entity entity){
        return new Action((float) 0f, 0f, 1);
    }
    
}
