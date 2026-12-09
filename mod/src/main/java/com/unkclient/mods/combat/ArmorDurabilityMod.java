package com.unkclient.mods.combat;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import net.minecraft.item.ItemStack;

/**
 * Tints EVERYONE's armor by how much durability it has left, so you can see who's about to
 * lose a piece. Client side only: only you see it.
 */
public class ArmorDurabilityMod extends Mod {
    public static ArmorDurabilityMod INSTANCE;

    private final Option.Choice mode = add(new Option.Choice("mode", "Count By", 0, "Durability Points", "Percent"));
    private final Option.Color healthy = add(new Option.Color("healthy", "Healthy", 0xFF55FF55, false));
    private final Option.Int yellowAt = add(new Option.Int("yellow_at", "Yellow At", 200, 10, 500, 10, ""));
    private final Option.Color yellow = add(new Option.Color("yellow", "Yellow", 0xFFFFFF55, false));
    private final Option.Int orangeAt = add(new Option.Int("orange_at", "Orange At", 150, 10, 500, 10, ""));
    private final Option.Color orange = add(new Option.Color("orange", "Orange", 0xFFFFAA00, false));
    private final Option.Int redAt = add(new Option.Int("red_at", "Red At", 75, 5, 500, 5, ""));
    private final Option.Color red = add(new Option.Color("red", "Red", 0xFFFF5555, false));
    private final Option.Color darkRed = add(new Option.Color("dark_red", "Almost Broken", 0xFFAA0000, false));
    private final Option.Bool tintHealthy = add(new Option.Bool("tint_healthy", "Tint Healthy Armor Too", false));

    public ArmorDurabilityMod() {
        super("armor_durability", "Armor Durability Colors", Category.COMBAT,
            "Colors everyone's armor by durability left. Healthy: normal (or green). 200 left: yellow. 150: orange. 75: red. "
                + "Nearly broken: dark red. It fades smoothly between them. Points or percent, and every color and number can be changed.",
            false);
        INSTANCE = this;
    }

    /** The tint for this armor piece, or 0 to leave vanilla's color alone. */
    public int tint(ItemStack stack) {
        if (!enabled || stack == null || !stack.isDamageable() || stack.getMaxDamage() <= 0) {
            return 0;
        }
        int max = stack.getMaxDamage();
        int left = max - stack.getDamage();
        // In percent mode the thresholds read as percent of max durability.
        float value = mode.value == 1 ? 100f * left / max : left;
        float y = yellowAt.value;
        float o = orangeAt.value;
        float r = redAt.value;
        if (value >= y) {
            if (!tintHealthy.value) {
                // Fade from untinted (white) to yellow over the last stretch, so it's not a sudden jump.
                float span = Math.max(1f, y * 0.25f);
                if (value >= y + span) {
                    return 0;
                }
                return lerp(0xFFFFFFFF, yellow.value, 1f - (value - y) / span);
            }
            float span = Math.max(1f, y * 0.5f);
            return value >= y + span ? healthy.value | 0xFF000000 : lerp(healthy.value, yellow.value, 1f - (value - y) / span);
        }
        if (value >= o) {
            return lerp(orange.value, yellow.value, (value - o) / Math.max(1f, y - o));
        }
        if (value >= r) {
            return lerp(red.value, orange.value, (value - r) / Math.max(1f, o - r));
        }
        return lerp(darkRed.value, red.value, value / Math.max(1f, r));
    }

    private static int lerp(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = (int) (((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = (int) (((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = (int) ((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }
}
