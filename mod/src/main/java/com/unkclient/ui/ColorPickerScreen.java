package com.unkclient.ui;

import java.util.function.IntConsumer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** Pick a color: red / green / blue (and see-through) sliders, a hex box, and Minecraft's 16 dye colors. */
public class ColorPickerScreen extends Screen {
    private static final int[] DYES = {
        0xFFF9FFFE, 0xFFF9801D, 0xFFC74EBD, 0xFF3AB3DA, 0xFFFED83D, 0xFF80C71F, 0xFFF38BAA, 0xFF474F52,
        0xFF9D9D97, 0xFF169C9C, 0xFF8932B8, 0xFF3C44AA, 0xFF835432, 0xFF5E7C16, 0xFFB02E26, 0xFF1D1D21,
    };
    private static final int SWATCH = 14;

    private final Screen parent;
    private final boolean alpha;
    private final IntConsumer onDone;
    private int color;
    private TextFieldWidget hex;
    private boolean syncing;

    public ColorPickerScreen(Screen parent, String label, int color, boolean alpha, IntConsumer onDone) {
        super(Text.literal(label));
        this.parent = parent;
        this.color = alpha ? color : color | 0xFF000000;
        this.alpha = alpha;
        this.onDone = onDone;
    }

    private int channel(int shift) {
        return color >>> shift & 0xFF;
    }

    private void setChannel(int shift, int v) {
        color = color & ~(0xFF << shift) | (v & 0xFF) << shift;
        syncHex();
    }

    @Override
    protected void init() {
        int x = this.width / 2 - 75;
        int y = 40;
        String[] names = {"Red", "Green", "Blue", "See-through"};
        int[] shifts = {16, 8, 0, 24};
        int count = alpha ? 4 : 3;
        for (int i = 0; i < count; i++) {
            int shift = shifts[i];
            String name = names[i];
            int value = shift == 24 ? 255 - channel(24) : channel(shift);
            this.addDrawableChild(new IntSlider(x, y, 150, 20, 0, 255, 1, value, v -> name + ": " + v, v -> {
                setChannel(shift, shift == 24 ? 255 - v : v);
            }));
            y += 24;
        }
        hex = new TextFieldWidget(this.textRenderer, x, y, 150, 20, Text.literal("Hex"));
        hex.setMaxLength(alpha ? 9 : 7);
        syncHex();
        hex.setChangedListener(this::onHex);
        this.addDrawableChild(hex);

        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> {
            onDone.accept(color);
            this.client.setScreen(parent);
        }).dimensions(this.width / 2 - 155, this.height - 27, 150, 20).build());
        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.CANCEL, b -> this.client.setScreen(parent))
            .dimensions(this.width / 2 + 5, this.height - 27, 150, 20).build());
    }

    private void syncHex() {
        if (hex == null) {
            return;
        }
        syncing = true;
        hex.setText(alpha ? String.format("#%08X", color) : String.format("#%06X", color & 0xFFFFFF));
        syncing = false;
    }

    private void onHex(String text) {
        if (syncing) {
            return;
        }
        String s = text.replace("#", "").trim();
        try {
            if (s.length() == 6) {
                color = color & 0xFF000000 | Integer.parseInt(s, 16);
                rebuildKeepingHex();
            } else if (alpha && s.length() == 8) {
                color = (int) Long.parseLong(s, 16);
                rebuildKeepingHex();
            }
        } catch (NumberFormatException ignored) {
            // still typing
        }
    }

    private void rebuildKeepingHex() {
        String typed = hex.getText();
        this.clearAndInit();
        syncing = true;
        hex.setText(typed);
        syncing = false;
        this.setFocused(hex);
    }

    private int paletteX() {
        return this.width / 2 - DYES.length / 2 * (SWATCH + 2) / 2;
    }

    private int paletteY() {
        return 40 + (alpha ? 4 : 3) * 24 + 30;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 15, 0xFFFFFFFF);
        // Preview on a checkerboard, so see-through colors show as see-through.
        int px = this.width / 2 + 85;
        int py = 40;
        for (int cy = 0; cy < 4; cy++) {
            for (int cx = 0; cx < 4; cx++) {
                ctx.fill(px + cx * 10, py + cy * 10, px + cx * 10 + 10, py + cy * 10 + 10, (cx + cy) % 2 == 0 ? 0xFFAAAAAA : 0xFF666666);
            }
        }
        ctx.fill(px, py, px + 40, py + 40, color);
        ctx.drawStrokedRectangle(px - 1, py - 1, 42, 42, 0xFF000000);

        int sx = paletteX();
        int sy = paletteY();
        for (int i = 0; i < DYES.length; i++) {
            int x = sx + i % 8 * (SWATCH + 2);
            int y = sy + i / 8 * (SWATCH + 2);
            ctx.fill(x - 1, y - 1, x + SWATCH + 1, y + SWATCH + 1, Ui.inside(mouseX, mouseY, x, y, SWATCH, SWATCH) ? 0xFFFFFFFF : 0xFF000000);
            ctx.fill(x, y, x + SWATCH, y + SWATCH, DYES[i]);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int sx = paletteX();
        int sy = paletteY();
        for (int i = 0; i < DYES.length; i++) {
            int x = sx + i % 8 * (SWATCH + 2);
            int y = sy + i / 8 * (SWATCH + 2);
            if (Ui.inside(click.x(), click.y(), x, y, SWATCH, SWATCH)) {
                color = color & 0xFF000000 | DYES[i] & 0xFFFFFF;
                this.clearAndInit();
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public void close() {
        this.client.setScreen(parent);
    }
}
