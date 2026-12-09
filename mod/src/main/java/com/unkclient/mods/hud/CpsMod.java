package com.unkclient.mods.hud;

import com.unkclient.mods.HudMod;
import com.unkclient.mods.Option;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.gui.DrawContext;

/** Clicks per second, counted from real mouse presses (see MouseMixin). */
public class CpsMod extends HudMod {
    private static final Deque<Long> LEFT = new ArrayDeque<>();
    private static final Deque<Long> RIGHT = new ArrayDeque<>();

    private final Option.Choice show = add(new Option.Choice("show", "Show", 0, "Left | Right", "Left only", "Right only"));

    public CpsMod() {
        super("cps", "CPS Counter", "Shows how many times you click per second.", 0.005, 0.34, false);
    }

    public static void init() {
    }

    /** Called on every mouse button press. */
    public static synchronized void onClick(int button) {
        long now = System.currentTimeMillis();
        if (button == 0) {
            LEFT.addLast(now);
        } else if (button == 1) {
            RIGHT.addLast(now);
        }
    }

    public static synchronized int cps(boolean left) {
        Deque<Long> d = left ? LEFT : RIGHT;
        long cutoff = System.currentTimeMillis() - 1000;
        while (!d.isEmpty() && d.peekFirst() < cutoff) {
            d.removeFirst();
        }
        return d.size();
    }

    private String text() {
        return switch (show.value) {
            case 1 -> cps(true) + " CPS";
            case 2 -> cps(false) + " CPS";
            default -> cps(true) + " | " + cps(false) + " CPS";
        };
    }

    @Override
    public int width() {
        return textBoxWidth(text());
    }

    @Override
    public int height() {
        return 16;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview) {
        textBox(ctx, text());
    }
}
