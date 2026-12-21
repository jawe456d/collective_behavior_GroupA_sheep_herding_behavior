package com.sheep_herding.ui;

public enum SheepColorMode {
    BEHAVIOR("Behaviour"),
    HUNGER("Hunger"),
    HEALTH("Health"),
    AGE("Age");

    public final String label;
    SheepColorMode(String label) { this.label = label; }
}