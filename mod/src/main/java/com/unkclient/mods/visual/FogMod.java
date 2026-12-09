package com.unkclient.mods.visual;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import org.joml.Vector4f;

/** Change or remove the fog. */
public class FogMod extends Mod {
    public static FogMod INSTANCE;
    private static final float FAR = 100000f;

    private final Option.Choice terrain = add(new Option.Choice("terrain", "Distance Fog", 0, "Normal", "Further Away", "None"));
    private final Option.Int distance = add(new Option.Int("distance", "Further Away By", 150, 110, 400, 10, "%"));
    private final Option.Choice liquid = add(new Option.Choice("liquid", "Water / Lava Fog", 0, "Normal", "Lighter", "None"));
    private final Option.Bool customColor = add(new Option.Bool("custom_color", "Custom Fog Color", false));
    private final Option.Color color = add(new Option.Color("color", "Fog Color", 0xFF9FC4FF, false));

    public FogMod() {
        super("fog", "Fog Customizer", Category.VISUAL, "Push the fog further away, remove it, clear up water and lava fog, or change its color.", false);
        INSTANCE = this;
    }

    /**
     * Adjusts vanilla's fog numbers in place: {environment start, environment end, render start,
     * render end, sky end, cloud end}. The "environment" pair is water, lava, blindness and so on.
     */
    public void adjust(float[] f, Vector4f fogColor) {
        if (!enabled) {
            return;
        }
        if (terrain.value == 2) {
            f[2] = FAR;
            f[3] = FAR;
            f[4] = FAR;
            f[5] = FAR;
        } else if (terrain.value == 1) {
            float m = distance.value / 100f;
            f[2] *= m;
            f[3] *= m;
            f[4] *= m;
        }
        if (liquid.value == 2) {
            f[0] = FAR;
            f[1] = FAR;
        } else if (liquid.value == 1) {
            f[0] *= 2.5f;
            f[1] *= 2.5f;
        }
        if (customColor.value && fogColor != null) {
            int c = color.value;
            fogColor.set(((c >> 16) & 0xFF) / 255f, ((c >> 8) & 0xFF) / 255f, (c & 0xFF) / 255f, fogColor.w);
        }
    }
}
