package com.unkclient.mods;

import java.util.ArrayList;
import java.util.List;

/** A built-in UNK mod: a name, a description, an on/off switch and its settings. */
public abstract class Mod {
    public enum Category { HUD, VISUAL, COMBAT, WORLD, UTILITY }

    public final String id;
    public final String name;
    public final String description;
    public final Category category;
    public boolean enabled;
    public final List<Option> options = new ArrayList<>();

    protected Mod(String id, String name, Category category, String description, boolean enabledByDefault) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.description = description;
        this.enabled = enabledByDefault;
    }

    protected <T extends Option> T add(T option) {
        options.add(option);
        return option;
    }

    /** Called when switched on or off. */
    public void onToggle() {
    }

    public boolean isHud() {
        return this instanceof HudMod;
    }
}
