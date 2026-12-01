package com.sheep_flock.Instincts;

import com.sheep_flock.Action;
import com.sheep_flock.Entity;
import java.util.Random;

public abstract class Instinct {

    protected Random rand;

    public Instinct(){
        rand = new Random();
    }

    /** 0 = normal instinct, >0 = may override lower priority instincts. */
    public int priority() {
        return 0;
    }

    public abstract Action compute(Entity entity);

}
