package com.unkclient.world;

/** A saved spot: a name, where it is, its color, and whether it's shown. */
public class Waypoint {
    public String name;
    public int x;
    public int y;
    public int z;
    public String dimension;
    /** 0xRRGGBB. */
    public int color;
    public boolean visible = true;

    public Waypoint() {
    }

    public Waypoint(String name, int x, int y, int z, String dimension, int color) {
        this.name = name;
        this.x = x;
        this.y = y;
        this.z = z;
        this.dimension = dimension;
        this.color = color & 0xFFFFFF;
    }

    public String initial() {
        return name == null || name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
    }
}
