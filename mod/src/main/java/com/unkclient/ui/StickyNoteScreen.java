package com.unkclient.ui;

import com.unkclient.mods.Mods;
import com.unkclient.mods.hud.StickyNotesMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** Write your sticky note: up to 8 lines. */
public class StickyNoteScreen extends Screen {
    private static final int LINES = 8;

    private final Screen parent;
    private final List<TextFieldWidget> fields = new ArrayList<>();

    public StickyNoteScreen(Screen parent) {
        super(Text.literal("Sticky Note"));
        this.parent = parent;
    }

    private StickyNotesMod mod() {
        for (var m : Mods.all()) {
            if (m instanceof StickyNotesMod s) {
                return s;
            }
        }
        return null;
    }

    @Override
    protected void init() {
        fields.clear();
        String[] current = mod() == null ? new String[0] : mod().text.value.split("\\|", -1);
        for (int i = 0; i < LINES; i++) {
            TextFieldWidget f = new TextFieldWidget(this.textRenderer, this.width / 2 - 120, 32 + i * 24, 240, 20, Text.literal("Line " + (i + 1)));
            f.setMaxLength(60);
            f.setText(i < current.length ? current[i] : "");
            fields.add(this.addDrawableChild(f));
        }
        this.setInitialFocus(fields.get(0));
        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> save()).dimensions(this.width / 2 - 155, this.height - 27, 150, 20).build());
        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.CANCEL, b -> this.close()).dimensions(this.width / 2 + 5, this.height - 27, 150, 20).build());
    }

    private void save() {
        List<String> lines = new ArrayList<>();
        for (TextFieldWidget f : fields) {
            lines.add(f.getText().replace("|", "/"));
        }
        while (!lines.isEmpty() && lines.get(lines.size() - 1).isBlank()) {
            lines.remove(lines.size() - 1);
        }
        StickyNotesMod m = mod();
        if (m != null) {
            m.text.value = String.join("|", lines);
            Mods.save();
        }
        this.close();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFFFF);
    }

    @Override
    public void close() {
        this.client.setScreen(parent);
    }
}
