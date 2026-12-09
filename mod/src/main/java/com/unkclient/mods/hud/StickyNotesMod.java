package com.unkclient.mods.hud;

import com.unkclient.mods.HudMod;
import com.unkclient.mods.Option;
import com.unkclient.ui.StickyNoteScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;

/** A note stuck on your HUD: reminders, coords, a to-do list. */
public class StickyNotesMod extends HudMod {
    public final Option.Str text = add(new Option.Str("text", "Note", "Write your note here|Each line is split by |", 400));
    public final Option.Action edit = add(new Option.Action("edit", "Write Note", StickyNoteScreen::new));
    private final Option.Color paper = add(new Option.Color("paper", "Paper Color", 0xE0F7E26B, true));
    private final Option.Int noteWidth = add(new Option.Int("width", "Width", 120, 60, 240, 10, " px"));

    public StickyNotesMod() {
        super("sticky_notes", "Sticky Notes", "A note on your HUD for reminders, coords or a to-do list. Edit it in its settings.", 0.005, 0.7, false);
        textColor.value = 0xFF3A2E00;
        shadow.value = false;
    }

    private List<String> lines() {
        List<String> out = new ArrayList<>();
        for (String raw : text.value.split("\\|")) {
            for (var l : font().wrapLines(net.minecraft.text.StringVisitable.plain(raw), noteWidth.value - 10)) {
                out.add(toString(l));
            }
        }
        return out;
    }

    private static String toString(net.minecraft.text.OrderedText t) {
        StringBuilder sb = new StringBuilder();
        t.accept((i, style, cp) -> {
            sb.appendCodePoint(cp);
            return true;
        });
        return sb.toString();
    }

    @Override
    public int width() {
        return noteWidth.value;
    }

    @Override
    public int height() {
        return Math.max(1, lines().size()) * 10 + 10;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview) {
        int w = width();
        int h = height();
        ctx.fill(2, 2, w + 2, h + 2, 0x40000000); // shadow
        ctx.fill(0, 0, w, h, paper.value);
        ctx.fill(0, 0, w, 3, (paper.value & 0xFF000000) | ((paper.value & 0xFEFEFE) >> 1)); // tape strip
        int y = 6;
        for (String l : lines()) {
            ctx.drawText(font(), l, 5, y, textColor.value, shadow.value);
            y += 10;
        }
    }
}
