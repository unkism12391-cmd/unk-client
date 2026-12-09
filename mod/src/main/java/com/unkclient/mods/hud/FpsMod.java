package com.unkclient.mods.hud;

import com.unkclient.mods.HudMod;
import com.unkclient.mods.Option;
import net.minecraft.client.gui.DrawContext;

public class FpsMod extends HudMod {
    private final Option.Choice style = add(new Option.Choice("style", "Style", 0, "120 FPS", "FPS: 120", "120"));

    public FpsMod() {
        super("fps", "FPS Counter", "Shows your frames per second.", 0.005, 0.30, false);
    }

    private String text() {
        int fps = mc().getCurrentFps();
        return switch (style.value) {
            case 1 -> "FPS: " + fps;
            case 2 -> String.valueOf(fps);
            default -> fps + " FPS";
        };
    }

    @Override
    public int width() {
        return textBoxWidth(text());
    }

    @Override
    public int height() {
        return 16;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview) {
        textBox(ctx, text());
    }
}
