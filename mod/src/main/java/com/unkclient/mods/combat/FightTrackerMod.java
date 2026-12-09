package com.unkclient.mods.combat;

import com.unkclient.combat.Fight;
import com.unkclient.combat.FightTracker;
import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import com.unkclient.ui.MatchReportScreen;
import com.unkclient.ui.Ui;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;

/** Tracks your 1v1 fights (see FightTracker) and shows a short result when one ends. */
public class FightTrackerMod extends Mod {
    public static FightTrackerMod INSTANCE;
    public static KeyBinding reportKey;

    private final Option.Bool popup = add(new Option.Bool("popup", "Result Pop-up After a Fight", true));
    private final Option.Bool live = add(new Option.Bool("live", "Live Accuracy During Fights", false));
    private final Option.Action stats = add(new Option.Action("stats", "Stats & Personal Bests", com.unkclient.ui.StatsScreen::new));
    private final Option.Action history = add(new Option.Action("history", "Match History", p -> new com.unkclient.ui.FightHistoryScreen(p, false)));

    public FightTrackerMod() {
        super("fight_tracker", "Fight Stats & Coach", Category.COMBAT,
            "Records your 1v1s: wins, K/D, accuracy, misses, damage, crits, combos, reach and a timeline. Each fight gets a report with what you did well "
                + "and what to do better. Your stats are in this mod's settings. Set a key in Controls to open the last report.", true);
        INSTANCE = this;
    }

    @Override
    public void onToggle() {
        FightTracker.enabled = enabled;
    }

    public void tick() {
        FightTracker.enabled = enabled;
        MinecraftClient client = MinecraftClient.getInstance();
        if (reportKey != null) {
            while (reportKey.wasPressed()) {
                var all = com.unkclient.combat.FightHistory.all();
                if (!all.isEmpty() && client.currentScreen == null) {
                    client.setScreen(new com.unkclient.ui.GameReviewScreen(null, all.get(0)));
                }
            }
        }
    }

    public void draw(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!enabled || client.options.hudHidden) {
            return;
        }
        var font = client.textRenderer;
        int cx = ctx.getScaledWindowWidth() / 2;
        Fight cur = FightTracker.current();
        if (live.value && cur != null) {
            String s = cur.accuracy() + "% acc  " + cur.hits + " hits  combo " + cur.maxCombo;
            ctx.drawCenteredTextWithShadow(font, s, cx, ctx.getScaledWindowHeight() - 72, 0xFFFFFFFF);
        }
        Fight done = FightTracker.justFinished();
        if (popup.value && done != null) {
            String title = MatchReportScreen.resultText(done.result) + " vs " + done.opponent;
            String sub = done.accuracy() + "% accuracy  -  " + String.format("%.0f dealt / %.0f taken", done.damageDealt, done.damageTaken);
            String hint = reportKey == null || reportKey.isUnbound() ? "Full report: Mods > Fight Stats > Settings" : "Full report: press " + reportKey.getBoundKeyLocalizedText().getString();
            int w = Math.max(font.getWidth(sub), font.getWidth(hint)) + 16;
            int y = 30;
            Ui.panel(ctx, cx - w / 2, y, w, 38);
            ctx.drawCenteredTextWithShadow(font, title, cx, y + 4, MatchReportScreen.resultColor(done.result));
            ctx.drawCenteredTextWithShadow(font, sub, cx, y + 15, 0xFFFFFFFF);
            ctx.drawCenteredTextWithShadow(font, hint, cx, y + 26, 0xFFA0A0A0);
        }
    }
}
