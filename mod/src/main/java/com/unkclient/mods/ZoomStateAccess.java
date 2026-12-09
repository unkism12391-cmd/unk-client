package com.unkclient.mods;

/** Lets the zoom mod (in another package) set the zoom amount. */
public final class ZoomStateAccess {
    private ZoomStateAccess() {
    }

    public static void set(float factor) {
        ZoomState.set(factor);
    }
}
