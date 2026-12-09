package com.unkclient.ui;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/** UNK's look in game: kept close to vanilla Minecraft (its gray and white text, dark panels and textures). */
public final class Ui {
    public static final int WINDOW = 0xC0000000;
    public static final int SIDEBAR = 0x60000000;
    public static final int RAISE = 0x30FFFFFF;
    public static final int RAISE_HOVER = 0x50FFFFFF;
    public static final int LINE = 0xFF555555;
    /** Vanilla's green (like the XP bar), for progress and "now" markers. */
    public static final int ACCENT = 0xFF55FF55;
    public static final int ACCENT_HOVER = 0xFF7FFF7F;
    /** Vanilla's yellow, for highlights. */
    public static final int ACCENT_SOFT = 0xFFFFFF55;
    public static final int TEXT = 0xFFFFFFFF;
    public static final int MUTED = 0xFFA0A0A0;
    public static final int DIM = 0xFF707070;
    public static final int GREEN = 0xFF55FF55;
    public static final int RED = 0xFFFF5555;
    public static final int OFFLINE = 0xFF555555;
    public static final int AVATAR = 0xFF404040;

    private static final Identifier LIST_BACKGROUND = Identifier.ofVanilla("textures/gui/inworld_menu_list_background.png");
    private static final Identifier HEADER = Identifier.ofVanilla("textures/gui/inworld_header_separator.png");
    private static final Identifier FOOTER = Identifier.ofVanilla("textures/gui/inworld_footer_separator.png");

    private Ui() {
    }

    public static void box(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x, y, x + w, y + h, color);
    }

    public static void outline(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.drawStrokedRectangle(x, y, w, h, color);
    }

    /** A dark see-through panel, like vanilla's chat and tooltips. */
    public static void panel(DrawContext ctx, int x, int y, int w, int h) {
        box(ctx, x, y, w, h, WINDOW);
    }

    /** Vanilla's options-list background, tiled. */
    public static void listBackground(DrawContext ctx, int x, int y, int w, int h) {
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, LIST_BACKGROUND, x, y, 0, 0, w, h, 32, 32);
    }

    public static void headerLine(DrawContext ctx, int x, int y, int w) {
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, HEADER, x, y, 0, 0, w, 2, 32, 2);
    }

    public static void footerLine(DrawContext ctx, int x, int y, int w) {
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, FOOTER, x, y, 0, 0, w, 2, 32, 2);
    }

    private static final Identifier BUTTON = Identifier.ofVanilla("widget/button");
    private static final Identifier BUTTON_HOVER = Identifier.ofVanilla("widget/button_highlighted");

    /** A vanilla button background, for small buttons drawn by hand. */
    public static void button(DrawContext ctx, int x, int y, int w, int h, boolean hover) {
        ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, hover ? BUTTON_HOVER : BUTTON, x, y, w, h);
    }

    public static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Text cut to fit, with "..." when it had to be shortened. */
    public static String fit(TextRenderer font, String text, int width) {
        if (font.getWidth(text) <= width) {
            return text;
        }
        return font.trimToWidth(text, Math.max(0, width - font.getWidth("..."))) + "...";
    }

    public static void dot(DrawContext ctx, int cx, int cy, int color) {
        ctx.fill(cx - 2, cy - 2, cx + 2, cy + 2, 0xFF000000);
        ctx.fill(cx - 1, cy - 1, cx + 1, cy + 1, color);
    }

    public static String duration(long seconds) {
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }
}
