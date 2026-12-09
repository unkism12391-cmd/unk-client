package com.unkclient.mods.visual;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.math.MathHelper;

/** Hold (or toggle) a key to bring up a real compass: a dial that turns as you turn, needle to north. */
public class CompassMod extends Mod {
    public static CompassMod INSTANCE;
    public static KeyBinding key;

    private final Option.Choice mode = add(new Option.Choice("mode", "Key", 0, "Hold", "Toggle"));
    private final Option.Int size = add(new Option.Int("size", "Size", 70, 40, 140, 5, " px"));
    private final Option.Choice where = add(new Option.Choice("where", "Position", 0, "Center", "Top", "Bottom Right"));

    private boolean toggled;

    public CompassMod() {
        super("compass", "Compass", Category.UTILITY, "Press the Compass key (Z by default, change it in Controls) to pull up a compass that turns with you.", true);
        INSTANCE = this;
    }

    private boolean showing() {
        if (!enabled || key == null) {
            return false;
        }
        if (mode.value == 1) {
            while (key.wasPressed()) {
                toggled = !toggled;
            }
            return toggled;
        }
        return key.isPressed();
    }

    public void draw(DrawContext ctx) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || c.options.hudHidden || c.currentScreen != null || !showing()) {
            return;
        }
        int r = size.value;
        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();
        int cx = switch (where.value) {
            case 2 -> sw - r - 10;
            default -> sw / 2;
        };
        int cy = switch (where.value) {
            case 1 -> r + 10;
            case 2 -> sh - r - 30;
            default -> sh / 2;
        };
        float yaw = MathHelper.wrapDegrees(c.player.getYaw());
        var font = c.textRenderer;
        // Dial: dark face and a ring of tick marks.
        for (int a = 0; a < 360; a += 3) {
            double rad = Math.toRadians(a);
            int x = cx + (int) Math.round(Math.cos(rad) * r);
            int y = cy + (int) Math.round(Math.sin(rad) * r);
            ctx.fill(x - 1, y - 1, x + 2, y + 2, 0xFF2A2A2A);
        }
        for (int rr = r - 1; rr > 0; rr -= 2) {
            ctx.fill(cx - (int) (rr * 0.71), cy - (int) (rr * 0.71), cx + (int) (rr * 0.71), cy + (int) (rr * 0.71), 0x10000000);
        }
        // Letters and ticks placed by the direction they point, relative to where you face (up = forward).
        String[] names = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        for (int i = 0; i < 16; i++) {
            float worldDeg = i * 22.5f; // Minecraft yaw: 0 = south, 90 = west, 180 = north
            double screen = Math.toRadians(worldDeg - yaw - 90);
            int tick = i % 2 == 0 ? r - 10 : r - 5;
            int x = cx + (int) Math.round(Math.cos(screen) * tick);
            int y = cy + (int) Math.round(Math.sin(screen) * tick);
            if (i % 2 == 0) {
                String n = names[i / 2];
                int color = n.equals("N") ? 0xFFFF5555 : n.length() == 1 ? 0xFFFFFFFF : 0xFFA0A0A0;
                ctx.drawCenteredTextWithShadow(font, n, x, y - 4, color);
            } else {
                ctx.fill(x - 1, y - 1, x + 1, y + 1, 0xFFA0A0A0);
            }
        }
        // Needle to north.
        double north = Math.toRadians(180 - yaw - 90);
        for (int d = 0; d < r - 18; d++) {
            int x = cx + (int) Math.round(Math.cos(north) * d);
            int y = cy + (int) Math.round(Math.sin(north) * d);
            ctx.fill(x - 1, y - 1, x + 1, y + 1, 0xFFFF3030);
            int bx = cx - (int) Math.round(Math.cos(north) * d * 0.6);
            int by = cy - (int) Math.round(Math.sin(north) * d * 0.6);
            ctx.fill(bx - 1, by - 1, bx + 1, by + 1, 0xFFE0E0E0);
        }
        ctx.fill(cx - 2, cy - 2, cx + 2, cy + 2, 0xFF000000);
        // Heading under the dial.
        float heading = (yaw + 180f) % 360f; // 0 = north, clockwise
        String face = names[Math.floorMod(Math.round((MathHelper.wrapDegrees(c.player.getYaw())) / 45f), 8)];
        ctx.drawCenteredTextWithShadow(font, Math.round(heading) + "°  " + face, cx, cy + r + 6, 0xFFFFFF55);
    }
}
