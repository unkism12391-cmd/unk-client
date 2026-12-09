package com.unkclient.ui;

import com.unkclient.combat.Coach;
import com.unkclient.combat.Fight;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;

/** One fight: the numbers, a timeline of every hit and miss, and the coach's tips. */
public class MatchReportScreen extends Screen {
    private final Screen parent;
    private final Fight f;

    public MatchReportScreen(Screen parent, Fight fight) {
        super(Text.literal("Fight Report"));
        this.parent = parent;
        this.f = fight;
    }

    @Override
    protected void init() {
        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> this.close()).dimensions(this.width / 2 - 100, this.height - 27, 200, 20).build());
    }

    public static int resultColor(Fight.Result r) {
        return r == Fight.Result.WIN ? 0xFF55FF55 : r == Fight.Result.LOSS ? 0xFFFF5555 : 0xFFA0A0A0;
    }

    public static String resultText(Fight.Result r) {
        return r == Fight.Result.WIN ? "WIN" : r == Fight.Result.LOSS ? "LOSS" : "No result";
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        var font = this.textRenderer;
        int cx = this.width / 2;
        String when = new SimpleDateFormat("MMM d, HH:mm").format(new Date(f.start));
        ctx.drawCenteredTextWithShadow(font, Text.literal(resultText(f.result)).withColor(resultColor(f.result) & 0xFFFFFF), cx, 8, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(font, Text.literal("vs " + f.opponent + "  -  " + when + "  -  " + (f.durationMs() / 1000) + "s" + (f.server == null ? "" : "  -  " + f.server)), cx, 20, 0xFFA0A0A0);

        // Numbers, in two columns.
        String[][] stats = {
            {"Accuracy", f.accuracy() + "%  (" + f.hits + " hits, " + f.misses + " misses)"},
            {"Damage", String.format("%.0f dealt, %.0f taken", f.damageDealt, f.damageTaken)},
            {"Crits", f.crits + "  (" + f.pct(f.crits) + "%)"},
            {"Charged hits", f.pct(f.fullCooldownHits) + "%"},
            {"Sprint hits", f.pct(f.sprintHits) + "%"},
            {"Avg reach", String.format("%.2f blocks", f.avgReach())},
            {"Best combo", f.maxCombo + "  (theirs " + f.theirMaxCombo + ")"},
            {"First hit", f.firstHitMine ? "You" : "Them"},
        };
        int colW = Math.min(200, this.width / 2 - 20);
        int x0 = cx - colW - 5;
        for (int i = 0; i < stats.length; i++) {
            int x = i % 2 == 0 ? x0 : cx + 5;
            int y = 36 + i / 2 * 12;
            ctx.drawTextWithShadow(font, stats[i][0] + ":", x, y, 0xFFA0A0A0);
            ctx.drawTextWithShadow(font, stats[i][1], x + 78, y, 0xFFFFFFFF);
        }

        // Timeline: every event along the fight's length.
        int ty = 36 + 4 * 12 + 8;
        int tx = cx - colW - 5;
        int tw = colW * 2 + 10;
        ctx.fill(tx, ty, tx + tw, ty + 18, 0x80000000);
        long dur = Math.max(1, f.durationMs());
        for (Fight.Event e : f.events) {
            int x = tx + (int) (tw * Math.min(1.0, (double) e.t / dur));
            int color;
            int top = ty + 2;
            int bottom = ty + 16;
            switch (e.type) {
                case "hit" -> color = 0xFF55FF55;
                case "crit" -> color = 0xFFFFD700;
                case "miss" -> {
                    color = 0xFF808080;
                    top = ty + 6;
                    bottom = ty + 12;
                }
                case "taken" -> color = 0xFFFF5555;
                default -> color = 0xFFFFFFFF;
            }
            ctx.fill(x, top, x + 1, bottom, color);
        }
        ctx.drawTextWithShadow(font, "Timeline:", tx, ty - 10 + 0, 0xFFA0A0A0);
        String legend = "§ahit §6crit §7miss §ctaken";
        ctx.drawTextWithShadow(font, Text.literal(legend), tx + tw - font.getWidth(Text.literal(legend)), ty + 20, 0xFFFFFFFF);

        // Coach.
        Coach.Report r = Coach.review(f);
        int y = ty + 34;
        y = section(ctx, "Did well", r.good(), 0xFF55FF55, tx, y, tw);
        section(ctx, "Do better", r.better(), 0xFFFFAA00, tx, y + 4, tw);
    }

    private int section(DrawContext ctx, String title, List<String> lines, int color, int x, int y, int w) {
        ctx.drawTextWithShadow(this.textRenderer, title, x, y, color);
        y += 11;
        for (String l : lines) {
            for (OrderedText line : this.textRenderer.wrapLines(StringVisitable.plain("- " + l), w)) {
                if (y > this.height - 40) {
                    return y;
                }
                ctx.drawTextWithShadow(this.textRenderer, line, x, y, 0xFFFFFFFF);
                y += 10;
            }
        }
        return y;
    }

    @Override
    public void close() {
        this.client.setScreen(parent);
    }
}
