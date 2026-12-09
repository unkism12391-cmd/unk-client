package com.unkclient.mods.visual;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Tints the edges of your screen as your health drops, so you notice when you're low. */
public class DamageTintMod extends Mod {
    public static DamageTintMod INSTANCE;

    private final Option.Int startAt = add(new Option.Int("start_at", "Start Below", 50, 10, 100, 5, "% health"));
    private final Option.Int strength = add(new Option.Int("strength", "Strength", 70, 10, 100, 5, "%"));
    private final Option.Color color = add(new Option.Color("color", "Tint Color", 0xFFFF0000, false));
    private final Option.Choice style = add(new Option.Choice("style", "Style", 0, "Edges", "Whole Screen"));

    public DamageTintMod() {
        super("damage_tint", "Damage Tint", Category.VISUAL,
            "Tints your screen red (or any color) as your health gets low. Stronger the lower you are.", false);
        INSTANCE = this;
    }

    public void draw(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!enabled || client.player == null || client.options.hudHidden || client.player.isCreative() || client.player.isSpectator()) {
            return;
        }
        float health = client.player.getHealth() / Math.max(1f, client.player.getMaxHealth());
        float start = startAt.value / 100f;
        if (health >= start) {
            return;
        }
        float amount = (start - health) / start * (strength.value / 100f);
        int alpha = Math.round(Math.min(1f, amount) * 200);
        int rgb = color.value & 0xFFFFFF;
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        if (style.value == 1) {
            ctx.fill(0, 0, w, h, alpha / 2 << 24 | rgb);
            return;
        }
        int edge = Math.max(w, h) / 4;
        int solid = alpha << 24 | rgb;
        int clear = rgb;
        ctx.fillGradient(0, 0, w, edge, solid, clear);
        ctx.fillGradient(0, h - edge, w, h, clear, solid);
        // Left and right: draw as narrow vertical strips fading in.
        int steps = 16;
        for (int i = 0; i < steps; i++) {
            int a = Math.round(alpha * (1f - (float) i / steps));
            int sw = Math.max(1, edge / steps);
            ctx.fill(i * sw, 0, (i + 1) * sw, h, a << 24 | rgb);
            ctx.fill(w - (i + 1) * sw, 0, w - i * sw, h, a << 24 | rgb);
        }
    }
}
