package com.unkclient.mods.hud;

import com.unkclient.mods.HudMod;
import com.unkclient.mods.Option;
import net.minecraft.client.gui.DrawContext;

/** Your speed: how fast you're moving, in blocks per second. */
public class MomentumMod extends HudMod {
    private final Option.Choice mode = add(new Option.Choice("mode", "Measure", 0, "Horizontal", "Full (with falling)"));
    private final Option.Choice unit = add(new Option.Choice("unit", "Unit", 0, "blocks/s", "km/h"));
    private final Option.Bool colored = add(new Option.Bool("colored", "Color by Speed", true));

    private double shown;

    public MomentumMod() {
        super("momentum", "Momentum (Speed)", "Shows how fast you're moving: walking is about 4.3 blocks/s, sprinting 5.6.", 0.005, 0.46, false);
    }

    private double speed() {
        var p = mc().player;
        if (p == null) {
            return 0;
        }
        double dx = p.getX() - p.lastX;
        double dy = p.getY() - p.lastY;
        double dz = p.getZ() - p.lastZ;
        double perTick = mode.value == 0 ? Math.sqrt(dx * dx + dz * dz) : Math.sqrt(dx * dx + dy * dy + dz * dz);
        double bps = perTick * 20;
        shown += (bps - shown) * 0.2; // smooth it so the number doesn't flicker
        return shown;
    }

    private String text() {
        double s = speed();
        return unit.value == 0 ? String.format("%.2f b/s", s) : String.format("%.1f km/h", s * 3.6);
    }

    @Override
    public int width() {
        return textBoxWidth("00.00 b/s ");
    }

    @Override
    public int height() {
        return 16;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview) {
        String t = text();
        int w = width();
        if (background.value) {
            ctx.fill(0, 0, w, 16, backgroundColor.value);
        }
        int color = textColor.value;
        if (colored.value) {
            color = shown < 4.5 ? 0xFFFFFFFF : shown < 6 ? 0xFF55FF55 : shown < 10 ? 0xFFFFFF55 : 0xFFFF5555;
        }
        ctx.drawText(font(), t, (w - font().getWidth(t)) / 2, 4, color, shadow.value);
    }
}
