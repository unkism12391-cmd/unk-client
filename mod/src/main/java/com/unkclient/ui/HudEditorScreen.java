package com.unkclient.ui;

import com.unkclient.mods.HudMod;
import com.unkclient.mods.Mods;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/**
 * Move your HUD mods around: drag to move, scroll over one to resize it, right-click for its
 * settings. Edges and the middle of the screen pull things into line.
 */
public class HudEditorScreen extends Screen {
    private static final int SNAP = 4;

    private final Screen parent;
    private HudMod dragging;
    private double grabX;
    private double grabY;
    private boolean snapX;
    private boolean snapY;

    public HudEditorScreen(Screen parent) {
        super(Text.literal("Edit HUD"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> this.close()).dimensions(this.width / 2 - 50, this.height / 2 + 30, 100, 20).build());
    }

    private HudMod at(double mx, double my) {
        var list = Mods.huds();
        for (int i = list.size() - 1; i >= 0; i--) {
            HudMod h = list.get(i);
            if (!h.enabled) {
                continue;
            }
            int x = h.screenX(this.width);
            int y = h.screenY(this.height);
            if (Ui.inside(mx, my, x - 2, y - 2, Math.round(h.width() * h.scale) + 4, Math.round(h.height() * h.scale) + 4)) {
                return h;
            }
        }
        return null;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (snapX) {
            ctx.fill(this.width / 2, 0, this.width / 2 + 1, this.height, 0x8055FF55);
        }
        if (snapY) {
            ctx.fill(0, this.height / 2, this.width, this.height / 2 + 1, 0x8055FF55);
        }
        HudMod hover = dragging != null ? dragging : at(mouseX, mouseY);
        boolean any = false;
        for (HudMod h : Mods.huds()) {
            if (!h.enabled) {
                continue;
            }
            any = true;
            Mods.drawAt(ctx, h, this.width, this.height, true);
            int x = h.screenX(this.width);
            int y = h.screenY(this.height);
            int w = Math.round(h.width() * h.scale);
            int hh = Math.round(h.height() * h.scale);
            ctx.drawStrokedRectangle(x - 2, y - 2, w + 4, hh + 4, h == hover ? 0xFFFFFFFF : 0x80FFFFFF);
            if (h == hover) {
                String label = h.name + "  " + Math.round(h.scale * 100) + "%";
                int ly = y - 13 < 0 ? y + hh + 4 : y - 13;
                ctx.drawTextWithShadow(this.textRenderer, label, x, ly, 0xFFFFFF55);
            }
        }
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Drag to move. Scroll to resize. Right-click for settings."), this.width / 2, this.height / 2 - 4, 0xFFFFFFFF);
        if (!any) {
            ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Turn on a HUD mod in the Mods tab first."), this.width / 2, this.height / 2 + 8, 0xFFA0A0A0);
        }
        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) {
            return true;
        }
        HudMod h = at(click.x(), click.y());
        if (h == null) {
            return false;
        }
        if (click.button() == 1) {
            this.client.setScreen(new ModSettingsScreen(this, h));
            return true;
        }
        dragging = h;
        grabX = click.x() - h.screenX(this.width);
        grabY = click.y() - h.screenY(this.height);
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragging == null) {
            return super.mouseDragged(click, dx, dy);
        }
        int w = Math.round(dragging.width() * dragging.scale);
        int h = Math.round(dragging.height() * dragging.scale);
        double nx = Math.max(0, Math.min(this.width - w, click.x() - grabX));
        double ny = Math.max(0, Math.min(this.height - h, click.y() - grabY));
        // Pull into line with the screen edges and the middle.
        snapX = false;
        snapY = false;
        if (Math.abs(nx + w / 2.0 - this.width / 2.0) < SNAP) {
            nx = this.width / 2.0 - w / 2.0;
            snapX = true;
        }
        if (Math.abs(ny + h / 2.0 - this.height / 2.0) < SNAP) {
            ny = this.height / 2.0 - h / 2.0;
            snapY = true;
        }
        if (nx < SNAP) {
            nx = 0;
        }
        if (this.width - w - nx < SNAP) {
            nx = this.width - w;
        }
        if (ny < SNAP) {
            ny = 0;
        }
        if (this.height - h - ny < SNAP) {
            ny = this.height - h;
        }
        dragging.x = nx / this.width;
        dragging.y = ny / this.height;
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging != null) {
            dragging = null;
            snapX = false;
            snapY = false;
            Mods.save();
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        HudMod h = at(mouseX, mouseY);
        if (h == null) {
            return false;
        }
        h.scale = Math.max(0.5f, Math.min(3f, Math.round((h.scale + (float) Math.signum(vertical) * 0.1f) * 10f) / 10f));
        Mods.save();
        return true;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, this.width, this.height, 0x40000000); // light, so you can see your game
    }

    @Override
    public void close() {
        Mods.save();
        this.client.setScreen(parent);
    }
}
