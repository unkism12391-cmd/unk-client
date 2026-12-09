package com.unkclient.ui;

import com.unkclient.mods.Mods;
import com.unkclient.mods.visual.CrosshairMod;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** Draw a crosshair: click or drag on the grid. Start from any preset. */
public class CrosshairEditorScreen extends Screen {
    private static final int N = CrosshairMod.SIZE;

    private final Screen parent;
    private final char[] cells;
    private char painting;

    public CrosshairEditorScreen(Screen parent) {
        super(Text.literal("Draw Your Crosshair"));
        this.parent = parent;
        this.cells = CrosshairMod.INSTANCE.pattern().toCharArray();
    }

    private int cell() {
        return Math.max(6, Math.min(14, (this.height - 110) / N));
    }

    private int gridX() {
        return this.width / 2 - N * cell() / 2;
    }

    private int gridY() {
        return 30;
    }

    @Override
    protected void init() {
        int y = gridY() + N * cell() + 8;
        int per = 5;
        int bw = 60;
        int left = this.width / 2 - (per * (bw + 4) - 4) / 2;
        for (int i = 0; i < CrosshairMod.PRESET_NAMES.length - 1; i++) {
            int idx = i;
            this.addDrawableChild(ButtonWidget.builder(Text.literal(CrosshairMod.PRESET_NAMES[i]), b -> {
                String p = CrosshairMod.presetPattern(idx);
                System.arraycopy(p.toCharArray(), 0, cells, 0, cells.length);
            }).dimensions(left + i % per * (bw + 4), y + i / per * 22, bw, 20).build());
        }
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Clear"), b -> java.util.Arrays.fill(cells, '.'))
            .dimensions(left + 4 * (bw + 4), y + 22, bw, 20).build());
        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> save()).dimensions(this.width / 2 - 155, this.height - 27, 150, 20).build());
        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.CANCEL, b -> this.close()).dimensions(this.width / 2 + 5, this.height - 27, 150, 20).build());
    }

    private void save() {
        CrosshairMod m = CrosshairMod.INSTANCE;
        m.custom.value = new String(cells);
        m.preset.value = CrosshairMod.PRESET_NAMES.length - 1; // Custom
        Mods.save();
        this.close();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFFFF);
        int c = cell();
        int gx = gridX();
        int gy = gridY();
        ctx.fill(gx - 1, gy - 1, gx + N * c + 1, gy + N * c + 1, 0xFF000000);
        for (int i = 0; i < N * N; i++) {
            int x = gx + i % N * c;
            int y = gy + i / N * c;
            boolean center = i % N == N / 2 && i / N == N / 2;
            int bg = (i % N + i / N) % 2 == 0 ? 0xFF2A2A2A : 0xFF333333;
            ctx.fill(x, y, x + c, y + c, cells[i] == '#' ? (CrosshairMod.INSTANCE.color.value | 0xFF000000) : (center ? 0xFF4A3A3A : bg));
        }
        // Real-size preview on the right.
        int px = gx + N * c + 20;
        ctx.drawTextWithShadow(this.textRenderer, "Preview", px, gy, 0xFFA0A0A0);
        ctx.fill(px, gy + 12, px + 40, gy + 52, 0xFF6F9E4C);
        CrosshairMod.drawPattern(ctx, new String(cells), px + 20 - N / 2, gy + 32 - N / 2, 1, CrosshairMod.INSTANCE.color.value, CrosshairMod.INSTANCE.outline.value);
    }

    private int cellAt(double mx, double my) {
        int c = cell();
        int col = (int) Math.floor((mx - gridX()) / c);
        int row = (int) Math.floor((my - gridY()) / c);
        return col >= 0 && col < N && row >= 0 && row < N ? row * N + col : -1;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int i = cellAt(click.x(), click.y());
        if (i >= 0) {
            painting = cells[i] == '#' ? '.' : '#';
            cells[i] = painting;
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        int i = cellAt(click.x(), click.y());
        if (i >= 0 && painting != 0) {
            cells[i] = painting;
            return true;
        }
        return super.mouseDragged(click, dx, dy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        painting = 0;
        return super.mouseReleased(click);
    }

    @Override
    public void close() {
        this.client.setScreen(parent);
    }
}
