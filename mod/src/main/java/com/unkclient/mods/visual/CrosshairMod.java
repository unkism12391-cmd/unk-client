package com.unkclient.mods.visual;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import com.unkclient.ui.CrosshairEditorScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Your own crosshair: pick a preset or draw one pixel by pixel. */
public class CrosshairMod extends Mod {
    public static final int SIZE = 15;
    public static CrosshairMod INSTANCE;

    /** Each preset is 15 rows of 15 cells, '#' drawn and '.' empty. */
    public static final String[] PRESET_NAMES = {"Cross", "Small Cross", "Gap Cross", "Dot", "Circle", "X", "T", "Square", "Plus Dot", "Custom"};
    private static final String[][] PRESETS = {
        rows("...............", "...............", "...............", ".......#.......", ".......#.......", ".......#.......", ".......#.......",
            "...#########...", ".......#.......", ".......#.......", ".......#.......", ".......#.......", "...............", "...............", "..............."),
        rows("...............", "...............", "...............", "...............", "...............", ".......#.......", ".......#.......",
            ".....#####.....", ".......#.......", ".......#.......", "...............", "...............", "...............", "...............", "..............."),
        rows("...............", "...............", "...............", ".......#.......", ".......#.......", ".......#.......", "...............",
            "...###.#.###...", "...............", ".......#.......", ".......#.......", ".......#.......", "...............", "...............", "..............."),
        rows("...............", "...............", "...............", "...............", "...............", "...............", "......###......",
            "......###......", "......###......", "...............", "...............", "...............", "...............", "...............", "..............."),
        rows("...............", "...............", "...............", "...............", "......###......", ".....#...#.....", "....#.....#....",
            "....#..#..#....", "....#.....#....", ".....#...#.....", "......###......", "...............", "...............", "...............", "..............."),
        rows("...............", "...............", "...............", "....#.....#....", ".....#...#.....", "......#.#......", "...............",
            ".......#.......", "...............", "......#.#......", ".....#...#.....", "....#.....#....", "...............", "...............", "..............."),
        rows("...............", "...............", "...............", "...............", "...............", "...............", "...............",
            "...###.#.###...", "...............", ".......#.......", ".......#.......", ".......#.......", "...............", "...............", "..............."),
        rows("...............", "...............", "...............", "...............", ".....#####.....", ".....#...#.....", ".....#...#.....",
            ".....#.#.#.....", ".....#...#.....", ".....#...#.....", ".....#####.....", "...............", "...............", "...............", "..............."),
        rows("...............", "...............", "...............", ".......#.......", ".......#.......", "...............", "...............",
            "...##..#..##...", "...............", "...............", ".......#.......", ".......#.......", "...............", "...............", "..............."),
    };

    public final Option.Choice preset = add(new Option.Choice("preset", "Style", 0, PRESET_NAMES));
    public final Option.Str custom = add(new Option.Str("custom", "Custom Pattern", String.join("", PRESETS[0]), SIZE * SIZE));
    public final Option.Action editor = add(new Option.Action("editor", "Draw Your Own", CrosshairEditorScreen::new));
    public final Option.Color color = add(new Option.Color("color", "Color", 0xFFFFFFFF, true));
    public final Option.Bool outline = add(new Option.Bool("outline", "Dark Outline", true));
    public final Option.Int pixel = add(new Option.Int("pixel", "Size", 1, 1, 4, 1, "x"));
    public final Option.Bool thirdPerson = add(new Option.Bool("third_person", "Show in Third Person", false));
    public final Option.Bool cooldown = add(new Option.Bool("cooldown", "Attack Cooldown Bar", true));

    public CrosshairMod() {
        super("crosshair", "Custom Crosshair", Category.VISUAL,
            "Pick a crosshair style or draw your own on a 15x15 grid. Choose its color, size and outline.", false);
        INSTANCE = this;
    }

    private static String[] rows(String... r) {
        return r;
    }

    public static String presetPattern(int i) {
        return i >= 0 && i < PRESETS.length ? String.join("", PRESETS[i]) : null;
    }

    /** The cells to draw, as a 225-character string of '#' and '.'. */
    public String pattern() {
        String p = presetPattern(preset.value);
        if (p != null) {
            return p;
        }
        String c = custom.value == null ? "" : custom.value;
        return c.length() == SIZE * SIZE ? c : presetPattern(0);
    }

    /** Draws the crosshair centered on the screen. Returns false to let the normal crosshair draw instead. */
    public boolean draw(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!enabled) {
            return false;
        }
        if (client.options.hudHidden) {
            return true;
        }
        if (!client.options.getPerspective().isFirstPerson() && !thirdPerson.value) {
            return true;
        }
        if (client.currentScreen != null && !(client.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen)) {
            return true;
        }
        int px = pixel.value;
        int cx = ctx.getScaledWindowWidth() / 2 - SIZE * px / 2;
        int cy = ctx.getScaledWindowHeight() / 2 - SIZE * px / 2;
        drawPattern(ctx, pattern(), cx, cy, px, color.value, outline.value);
        if (cooldown.value && client.player != null) {
            float progress = client.player.getAttackCooldownProgress(0f);
            if (progress < 1f) {
                int w = 16;
                int bx = ctx.getScaledWindowWidth() / 2 - w / 2;
                int by = cy + SIZE * px + 2;
                ctx.fill(bx, by, bx + w, by + 2, 0x80000000);
                ctx.fill(bx, by, bx + Math.round(w * progress), by + 2, color.value | 0xFF000000);
            }
        }
        return true;
    }

    public static void drawPattern(DrawContext ctx, String pattern, int x, int y, int px, int color, boolean outline) {
        if (outline) {
            for (int i = 0; i < SIZE * SIZE; i++) {
                if (pattern.charAt(i) != '#') {
                    continue;
                }
                int gx = x + i % SIZE * px;
                int gy = y + i / SIZE * px;
                ctx.fill(gx - 1, gy - 1, gx + px + 1, gy + px + 1, 0xA0000000);
            }
        }
        for (int i = 0; i < SIZE * SIZE; i++) {
            if (pattern.charAt(i) == '#') {
                int gx = x + i % SIZE * px;
                int gy = y + i / SIZE * px;
                ctx.fill(gx, gy, gx + px, gy + px, color);
            }
        }
    }
}
