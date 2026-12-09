package com.unkclient.mods.hud;

import com.unkclient.mods.HudMod;
import com.unkclient.mods.Option;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.effect.StatusEffectInstance;

/** Your active effects with their icon, level and time left. Blinks red in the last 10 seconds. */
public class PotionTimerMod extends HudMod {
    private final Option.Bool names = add(new Option.Bool("names", "Show Names", true));
    private final Option.Bool warn = add(new Option.Bool("warn", "Blink When Ending", true));

    public PotionTimerMod() {
        super("potion_timer", "Potion Timer", "Shows your potion effects with icons and how long each has left.", 0.005, 0.12, false);
    }

    private List<StatusEffectInstance> effects() {
        var p = mc().player;
        return p == null ? List.of() : new ArrayList<>(p.getStatusEffects());
    }

    @Override
    public boolean visible() {
        return !effects().isEmpty();
    }

    private static String roman(int amp) {
        String[] r = {"", " II", " III", " IV", " V", " VI", " VII", " VIII", " IX", " X"};
        return amp >= 0 && amp < r.length ? r[amp] : " " + (amp + 1);
    }

    private static String time(StatusEffectInstance e) {
        if (e.isInfinite()) {
            return "**:**";
        }
        int s = e.getDuration() / 20;
        return s / 60 + ":" + String.format("%02d", s % 60);
    }

    private String label(StatusEffectInstance e) {
        String t = time(e);
        return names.value ? e.getEffectType().value().getName().getString() + roman(e.getAmplifier()) + "  " + t : t;
    }

    @Override
    public int width() {
        int w = 60;
        for (var e : effects()) {
            w = Math.max(w, 24 + font().getWidth(label(e)));
        }
        return w;
    }

    @Override
    public int height() {
        return Math.max(1, effects().size()) * 20;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview) {
        var list = effects();
        if (background.value) {
            ctx.fill(0, 0, width(), height(), backgroundColor.value);
        }
        if (list.isEmpty() && preview) {
            ctx.drawText(font(), "Speed II  1:30", 4, 6, textColor.value, shadow.value);
            return;
        }
        int y = 1;
        for (var e : list) {
            ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, InGameHud.getEffectTexture(e.getEffectType()), 1, y, 18, 18);
            boolean ending = warn.value && !e.isInfinite() && e.getDuration() < 200;
            boolean blinkOff = ending && (System.currentTimeMillis() / 300) % 2 == 0;
            int color = ending ? 0xFFFF5555 : textColor.value;
            if (!blinkOff) {
                ctx.drawText(font(), label(e), 22, y + 5, color, shadow.value);
            }
            y += 20;
        }
    }
}
