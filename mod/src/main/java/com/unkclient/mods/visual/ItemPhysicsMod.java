package com.unkclient.mods.visual;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;

/** Dropped items lie flat on the ground instead of floating and spinning. */
public class ItemPhysicsMod extends Mod {
    public static ItemPhysicsMod INSTANCE;

    public final Option.Choice style = add(new Option.Choice("style", "Style", 0, "Lie Flat", "No Bobbing"));
    public final Option.Bool spin = add(new Option.Bool("spin", "Keep Spinning", false));
    public final Option.Bool randomTurn = add(new Option.Bool("random_turn", "Random Angle Each Item", true));

    public ItemPhysicsMod() {
        super("item_physics", "Item Physics", Category.VISUAL, "Dropped items lie flat on the ground like real objects, instead of bobbing and spinning.", false);
        INSTANCE = this;
    }
}
