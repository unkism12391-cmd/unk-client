package com.unkclient.ui;

import com.unkclient.world.Waypoint;
import com.unkclient.world.Waypoints;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** Name a waypoint, set where it is, and pick its color. */
public class WaypointEditScreen extends Screen {
    private final Screen parent;
    private final Waypoint waypoint;
    private final boolean isNew;
    private TextFieldWidget name;
    private TextFieldWidget x;
    private TextFieldWidget y;
    private TextFieldWidget z;
    // Kept while the color picker is open, so typing isn't lost.
    private String nameText;
    private String xText;
    private String yText;
    private String zText;
    private int color;
    private boolean visible;

    public WaypointEditScreen(Screen parent, Waypoint waypoint, boolean isNew) {
        super(Text.literal(isNew ? "New Waypoint" : "Edit Waypoint"));
        this.parent = parent;
        this.waypoint = waypoint;
        this.isNew = isNew;
        this.nameText = waypoint.name;
        this.xText = String.valueOf(waypoint.x);
        this.yText = String.valueOf(waypoint.y);
        this.zText = String.valueOf(waypoint.z);
        this.color = waypoint.color;
        this.visible = waypoint.visible;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int top = this.height / 2 - 70;
        name = new TextFieldWidget(this.textRenderer, cx - 100, top, 200, 20, Text.literal("Name"));
        name.setMaxLength(48);
        name.setText(nameText);
        name.setChangedListener(t -> nameText = t);
        this.addDrawableChild(name);
        this.setInitialFocus(name);

        x = number(cx - 100, top + 36, xText, t -> xText = t);
        y = number(cx - 32, top + 36, yText, t -> yText = t);
        z = number(cx + 36, top + 36, zText, t -> zText = t);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Use My Position"), b -> {
            if (this.client.player != null) {
                var p = this.client.player.getBlockPos();
                xText = String.valueOf(p.getX());
                yText = String.valueOf(p.getY());
                zText = String.valueOf(p.getZ());
                this.clearAndInit();
            }
        }).dimensions(cx - 100, top + 62, 200, 20).build());

        this.addDrawableChild(new UnkButton(cx - 100, top + 86, 98, 20, "Color...", UnkButton.Style.PLAIN, () ->
            this.client.setScreen(new ColorPickerScreen(this, "Waypoint Color", 0xFF000000 | color, false, v -> color = v & 0xFFFFFF))));
        this.addDrawableChild(ButtonWidget.builder(Text.literal(visible ? "Shown" : "Hidden"), b -> {
            visible = !visible;
            b.setMessage(Text.literal(visible ? "Shown" : "Hidden"));
        }).dimensions(cx + 2, top + 86, 98, 20).build());

        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> save()).dimensions(cx - 155, this.height - 27, 150, 20).build());
        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.CANCEL, b -> this.close()).dimensions(cx + 5, this.height - 27, 150, 20).build());
    }

    private TextFieldWidget number(int px, int py, String value, java.util.function.Consumer<String> onChange) {
        TextFieldWidget f = new TextFieldWidget(this.textRenderer, px, py, 64, 20, Text.literal("Number"));
        f.setMaxLength(9);
        f.setText(value);
        f.setTextPredicate(s -> s.matches("-?\\d*"));
        f.setChangedListener(onChange);
        this.addDrawableChild(f);
        return f;
    }

    private static int parse(String s, int fallback) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void save() {
        waypoint.name = nameText.isBlank() ? Waypoints.defaultName() : nameText.trim();
        waypoint.x = parse(xText, waypoint.x);
        waypoint.y = parse(yText, waypoint.y);
        waypoint.z = parse(zText, waypoint.z);
        waypoint.color = color & 0xFFFFFF;
        waypoint.visible = visible;
        if (isNew) {
            Waypoints.add(waypoint);
        } else {
            Waypoints.save();
        }
        this.close();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = this.width / 2;
        int top = this.height / 2 - 70;
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, cx, top - 24, 0xFFFFFFFF);
        ctx.drawTextWithShadow(this.textRenderer, "Name", cx - 100, top - 10, 0xFFA0A0A0);
        ctx.drawTextWithShadow(this.textRenderer, "X", cx - 100, top + 26, 0xFFA0A0A0);
        ctx.drawTextWithShadow(this.textRenderer, "Y", cx - 32, top + 26, 0xFFA0A0A0);
        ctx.drawTextWithShadow(this.textRenderer, "Z", cx + 36, top + 26, 0xFFA0A0A0);
        // Color swatch inside the Color button.
        int sx = cx - 100 + 98 - 16;
        int sy = top + 86 + 4;
        ctx.fill(sx - 1, sy - 1, sx + 13, sy + 13, 0xFF000000);
        ctx.fill(sx, sy, sx + 12, sy + 12, 0xFF000000 | color);
    }

    @Override
    public void close() {
        this.client.setScreen(parent);
    }
}
