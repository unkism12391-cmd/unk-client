package com.unkclient.mods.visual;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;

/** The outline around the block you're looking at: your color and thickness. */
public class BlockOutlineMod extends Mod {
    public static BlockOutlineMod INSTANCE;

    private final Option.Color color = add(new Option.Color("color", "Color", 0xFF55FFFF, true));
    private final Option.Int width = add(new Option.Int("width", "Thickness", 3, 1, 10, 1, ""));
    private final Option.Bool rainbow = add(new Option.Bool("rainbow", "Rainbow", false));

    public BlockOutlineMod() {
        super("block_outline", "Block Outline", Category.VISUAL, "Changes the color and thickness of the outline on the block you're looking at.", false);
        INSTANCE = this;
    }

    public int color(int vanilla) {
        if (!enabled) {
            return vanilla;
        }
        if (rainbow.value) {
            float hue = (System.currentTimeMillis() % 4000L) / 4000f;
            return (color.value & 0xFF000000) | (net.minecraft.util.math.MathHelper.hsvToRgb(hue, 1f, 1f) & 0xFFFFFF);
        }
        return color.value;
    }

    public float width(float vanilla) {
        return enabled ? width.value : vanilla;
    }
}
