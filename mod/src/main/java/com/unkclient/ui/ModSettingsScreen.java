package com.unkclient.ui;

import com.unkclient.mods.HudMod;
import com.unkclient.mods.Mod;
import com.unkclient.mods.Mods;
import com.unkclient.mods.Option;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;

/** A mod's settings, laid out like vanilla's options screens: two columns of buttons and sliders. */
public class ModSettingsScreen extends Screen {
    private static final int ROW = 24;

    private final Screen parent;
    private final Mod mod;
    private int page;
    private int top;

    public ModSettingsScreen(Screen parent, Mod mod) {
        super(Text.literal(mod.name));
        this.parent = parent;
        this.mod = mod;
    }

    private int perPage() {
        return Math.max(2, (this.height - top - 60) / ROW * 2);
    }

    @Override
    protected void init() {
        List<OrderedText> desc = this.textRenderer.wrapLines(StringVisitable.plain(mod.description), 310);
        top = 30 + Math.min(3, desc.size()) * 10 + 6;

        int left = this.width / 2 - 155;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Enabled: " + (mod.enabled ? "ON" : "OFF")), b -> {
            mod.enabled = !mod.enabled;
            mod.onToggle();
            Mods.save();
            b.setMessage(Text.literal("Enabled: " + (mod.enabled ? "ON" : "OFF")));
        }).dimensions(left, top, 150, 20).build());
        if (mod instanceof HudMod) {
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Move / Resize..."), b -> this.client.setScreen(new HudEditorScreen(this)))
                .dimensions(left + 160, top, 150, 20).build());
        }

        int first = top + ROW;
        if (mod instanceof HudMod hud) {
            // Size, same as scrolling over it in the HUD editor.
            this.addDrawableChild(new IntSlider(left, first, 150, 20, 50, 300, 5, Math.round(hud.scale * 100),
                v -> "Size: " + v + "%", v -> {
                    hud.scale = v / 100f;
                    Mods.save();
                }));
            first += ROW;
        }
        int perPage = perPage();
        int pages = Math.max(1, (mod.options.size() + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);
        int start = page * perPage;
        int end = Math.min(mod.options.size(), start + perPage);
        for (int i = start; i < end; i++) {
            int slot = i - start;
            int x = left + slot % 2 * 160;
            int y = first + slot / 2 * ROW;
            addOption(mod.options.get(i), x, y);
        }

        int bottom = this.height - 27;
        if (pages > 1) {
            ButtonWidget prev = ButtonWidget.builder(Text.literal("< Previous"), b -> turn(-1)).dimensions(left, bottom - 24, 150, 20).build();
            ButtonWidget next = ButtonWidget.builder(Text.literal("Next >"), b -> turn(1)).dimensions(left + 160, bottom - 24, 150, 20).build();
            prev.active = page > 0;
            next.active = page < pages - 1;
            this.addDrawableChild(prev);
            this.addDrawableChild(next);
        }
        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> this.close()).dimensions(this.width / 2 - 100, bottom, 200, 20).build());
    }

    private void turn(int by) {
        page += by;
        this.clearAndInit();
    }

    private void addOption(Option o, int x, int y) {
        switch (o) {
            case Option.Bool b -> this.addDrawableChild(ButtonWidget.builder(Text.literal(b.label + ": " + (b.value ? "ON" : "OFF")), w -> {
                b.value = !b.value;
                Mods.save();
                w.setMessage(Text.literal(b.label + ": " + (b.value ? "ON" : "OFF")));
            }).dimensions(x, y, 150, 20).build());
            case Option.Int n -> this.addDrawableChild(new IntSlider(x, y, 150, 20, n.min, n.max, n.step, n.value,
                v -> n.label + ": " + v + n.suffix, v -> {
                    n.set(v);
                    Mods.save();
                }));
            case Option.Choice c -> this.addDrawableChild(ButtonWidget.builder(Text.literal(c.label + ": " + c.current()), w -> {
                c.next();
                Mods.save();
                w.setMessage(Text.literal(c.label + ": " + c.current()));
            }).dimensions(x, y, 150, 20).build());
            case Option.Color c -> this.addDrawableChild(new ColorButton(x, y, 150, 20, c, () -> this.client.setScreen(new ColorPickerScreen(this, c.label, c.value, c.alpha, v -> {
                c.value = v;
                Mods.save();
            }))));
            case Option.Items it -> this.addDrawableChild(ButtonWidget.builder(Text.literal(it.label + " (" + it.value.size() + ")..."),
                w -> this.client.setScreen(new ItemPickerScreen(this, it))).dimensions(x, y, 150, 20).build());
            case Option.Str s -> {
                var field = new net.minecraft.client.gui.widget.TextFieldWidget(this.textRenderer, x + 1, y + 1, 148, 18, Text.literal(s.label));
                field.setMaxLength(s.maxLength);
                field.setPlaceholder(Text.literal(s.label));
                field.setText(s.value);
                field.setChangedListener(t -> {
                    s.value = t;
                    Mods.save();
                });
                this.addDrawableChild(field);
            }
            case Option.Action a -> this.addDrawableChild(ButtonWidget.builder(Text.literal(a.label + "..."),
                w -> this.client.setScreen(a.open.apply(this))).dimensions(x, y, 150, 20).build());
            default -> {
            }
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        Icons.item(ctx, Icons.mod(mod.id), this.width / 2 - this.textRenderer.getWidth(this.title) / 2 - 20, 8, false);
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFFFF);
        int y = 26;
        List<OrderedText> desc = this.textRenderer.wrapLines(StringVisitable.plain(mod.description), 310);
        for (int i = 0; i < Math.min(3, desc.size()); i++) {
            ctx.drawCenteredTextWithShadow(this.textRenderer, desc.get(i), this.width / 2, y, 0xFFA0A0A0);
            y += 10;
        }
    }

    @Override
    public void close() {
        Mods.save();
        this.client.setScreen(this.parent);
    }

    /** A vanilla-look button with a little swatch of the chosen color. */
    private static final class ColorButton extends UnkButton {
        private final Option.Color option;

        ColorButton(int x, int y, int w, int h, Option.Color option, Runnable open) {
            super(x, y, w, h, option.label + "...", Style.PLAIN, open);
            this.option = option;
        }

        @Override
        protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            super.renderWidget(ctx, mouseX, mouseY, delta);
            int sx = getX() + getWidth() - 16;
            int sy = getY() + 4;
            ctx.fill(sx - 1, sy - 1, sx + 13, sy + 13, 0xFF000000);
            ctx.fill(sx, sy, sx + 12, sy + 12, option.value | 0xFF000000);
        }
    }
}
