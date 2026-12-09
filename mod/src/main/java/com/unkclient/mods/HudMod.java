package com.unkclient.mods;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/**
 * A mod that draws something on the HUD. Where it sits and how big it is are set by dragging it
 * in the HUD editor. Position is kept as a fraction of the screen, so it stays put at any size.
 */
public abstract class HudMod extends Mod {
    public double x;
    public double y;
    public float scale = 1f;

    protected final Option.Bool background;
    protected final Option.Color backgroundColor;
    protected final Option.Color textColor;
    protected final Option.Bool shadow;

    protected HudMod(String id, String name, String description, double x, double y, boolean enabledByDefault) {
        super(id, name, Category.HUD, description, enabledByDefault);
        this.x = x;
        this.y = y;
        background = add(new Option.Bool("background", "Background", true));
        backgroundColor = add(new Option.Color("background_color", "Background Color", 0x80000000, true));
        textColor = add(new Option.Color("text_color", "Text Color", 0xFFFFFFFF, false));
        shadow = add(new Option.Bool("shadow", "Text Shadow", true));
    }

    /** Size at scale 1, in GUI pixels. */
    public abstract int width();

    public abstract int height();

    /**
     * Draws at (0, 0), already moved and scaled. {@code preview} is true in the HUD editor,
     * where mods should show sample content even if there's nothing to show right now.
     */
    public abstract void draw(DrawContext ctx, boolean preview);

    /** False hides it this frame (e.g. no item to count), unless the editor is open. */
    public boolean visible() {
        return true;
    }

    protected static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    protected static TextRenderer font() {
        return MinecraftClient.getInstance().textRenderer;
    }

    /** A plain text box: background (if on), then the text, padded by 4. */
    protected void textBox(DrawContext ctx, String text) {
        int w = width();
        int h = height();
        if (background.value) {
            ctx.fill(0, 0, w, h, backgroundColor.value);
        }
        ctx.drawText(font(), text, (w - font().getWidth(text)) / 2, (h - 8) / 2, textColor.value, shadow.value);
    }

    protected int textBoxWidth(String text) {
        return Math.max(font().getWidth(text) + 8, 20);
    }

    /** Top-left corner on screen, in GUI pixels. */
    public int screenX(int screenW) {
        return (int) Math.round(x * screenW);
    }

    public int screenY(int screenH) {
        return (int) Math.round(y * screenH);
    }
}
