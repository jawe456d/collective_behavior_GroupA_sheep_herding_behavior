package com.sheep_herding;

// This class regroup common variables and methods between Sheep and Herding_Dog
// Could be removed later if turn out it is not usefull

public abstract class Entity {

    protected Vector r; // Vector 2D position
    protected Angle phi; // Scalar heading angle
    protected Vector e; // Vector 2D unit direction
    protected Double v; // Scalar max speed
    protected Vector ve; // Vector velocity = v*e
    protected int q; // Integer indice for behavioural state
    protected String[] q_names; // verbose names of states

    // A method to get the String value of current state, for example for status
    public String getVerboseState(){
        return q_names[q];
    }

    public Vector getPosition(){
        return r;
    }

}