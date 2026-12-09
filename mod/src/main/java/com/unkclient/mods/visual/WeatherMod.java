package com.unkclient.mods.visual;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;

/** Shows the weather you want, only for you. The server's real weather doesn't change. */
public class WeatherMod extends Mod {
    public static WeatherMod INSTANCE;

    private final Option.Choice weather = add(new Option.Choice("weather", "Weather", 0, "Clear", "Rain", "Thunder"));

    public WeatherMod() {
        super("weather", "Weather Changer", Category.VISUAL, "Pick the weather you see: clear, rain or thunder. Only changes what you see.", false);
        INSTANCE = this;
    }

    /** Rain amount to show (0 to 1), or -1 to leave it alone. */
    public float rain() {
        return !enabled ? -1f : weather.value == 0 ? 0f : 1f;
    }

    public float thunder() {
        return !enabled ? -1f : weather.value == 2 ? 1f : 0f;
    }
}
