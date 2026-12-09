package com.unkclient.mods;

/** How much the zoom mod is narrowing your view right now (1 = not zoomed). Read by the FOV hook. */
public final class ZoomState {
    private static float current = 1f;

    private ZoomState() {
    }

    public static float fovFactor() {
        return current;
    }

    static void set(float factor) {
        current = factor;
    }
}
