package com.unkclient.ui;

import com.unkclient.combat.Fight;
import com.unkclient.combat.FightHistory;
import com.unkclient.combat.StatsHistory;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** Stats history: pick a stat and see it day by day for the last 7, 30 or 90 days. */
public class StatsHistoryScreen extends Screen {
    private enum Metric {
        PLAY("Play Time", Items.CLOCK, "min"),
        FIGHTS("Fights Won/Lost", Items.DIAMOND_SWORD, ""),
        ACCURACY("Fight Accuracy", Items.TARGET, "%"),
        PLAYER_KILLS("Player Kills", Items.SKELETON_SKULL, ""),
        MOB_KILLS("Mob Kills", Items.ZOMBIE_HEAD, ""),
        DEATHS("Deaths", Items.BONE, ""),
        WALKED("Distance", Items.LEATHER_BOOTS, " blocks"),
        JUMPS("Jumps", Items.RABBIT_FOOT, "");

        final String label;
        final net.minecraft.item.Item icon;
        final String unit;

        Metric(String label, net.minecraft.item.Item icon, String unit) {
            this.label = label;
            this.icon = icon;
            this.unit = unit;
        }
    }

    private static Metric metric = Metric.PLAY;
    private static int days = 30;
    private final Screen parent;

    public StatsHistoryScreen(Screen parent) {
        super(Text.literal("Stats History"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int w = Math.min(440, this.width - 20);
        int x = (this.width - w) / 2;
        Metric[] all = Metric.values();
        int bw = (w - (all.length / 2 - 1) * 4) / (all.length / 2);
        for (int i = 0; i < all.length; i++) {
            Metric m = all[i];
            int bx = x + (i % (all.length / 2)) * (bw + 4);
            int by = 26 + (i / (all.length / 2)) * 22;
            this.addDrawableChild(new UnkButton(bx, by, bw, 20, m.label, m == metric ? UnkButton.Style.ACCENT : UnkButton.Style.PLAIN, () -> {
                metric = m;
                this.clearAndInit();
            }).icon(new ItemStack(m.icon)));
        }
        int[] ranges = {7, 30, 90};
        for (int i = 0; i < ranges.length; i++) {
            int r = ranges[i];
            this.addDrawableChild(new UnkButton(x + i * 64, this.height - 52, 60, 18, r + " days", r == days ? UnkButton.Style.ACCENT : UnkButton.Style.PLAIN, () -> {
                days = r;
                this.clearAndInit();
            }));
        }
        this.addDrawableChild(new UnkButton(this.width / 2 - 100, this.height - 27, 200, 20, ScreenTexts.DONE.getString(), UnkButton.Style.PLAIN, this::close));
    }

    /** The value for one day; for fights, wins (and losses go in out[1]). */
    private double value(LocalDate d, int[] losses) {
        switch (metric) {
            case FIGHTS, ACCURACY -> {
                int wins = 0;
                int lost = 0;
                int hits = 0;
                int swings = 0;
                for (Fight f : FightHistory.all()) {
                    if (LocalDate.ofInstant(Instant.ofEpochMilli(f.start), ZoneId.systemDefault()).equals(d)) {
                        if (f.result == Fight.Result.WIN) {
                            wins++;
                        } else if (f.result == Fight.Result.LOSS) {
                            lost++;
                        }
                        hits += f.hits;
                        swings += f.hits + f.misses;
                    }
                }
                losses[0] = lost;
                return metric == Metric.FIGHTS ? wins : swings == 0 ? -1 : 100.0 * hits / swings;
            }
            default -> {
                var day = StatsHistory.day(d);
                String key = switch (metric) {
                    case PLAY -> "play";
                    case PLAYER_KILLS -> "playerKills";
                    case MOB_KILLS -> "mobKills";
                    case DEATHS -> "deaths";
                    case WALKED -> "walked";
                    default -> "jumps";
                };
                double v = day.has(key) ? day.get(key).getAsDouble() : 0;
                return metric == Metric.PLAY ? v / 60.0 : v;
            }
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        var font = this.textRenderer;
        ctx.drawCenteredTextWithShadow(font, this.title, this.width / 2, 10, 0xFFFFFFFF);
        int w = Math.min(440, this.width - 20);
        int x = (this.width - w) / 2;
        int top = 78;
        int bottom = this.height - 70;
        int chartH = bottom - top;
        LocalDate today = LocalDate.now();
        double[] vals = new double[days];
        int[] losses = new int[days];
        double max = 1;
        double total = 0;
        int counted = 0;
        for (int i = 0; i < days; i++) {
            int[] l = new int[1];
            vals[i] = value(today.minusDays(days - 1 - i), l);
            losses[i] = l[0];
            max = Math.max(max, metric == Metric.FIGHTS ? vals[i] + losses[i] : vals[i]);
            if (vals[i] >= 0) {
                total += vals[i];
                counted++;
            }
        }
        if (metric == Metric.ACCURACY) {
            max = 100;
        }
        ctx.fill(x, top, x + w, bottom, 0x50000000);
        for (int g = 1; g <= 3; g++) {
            int gy = bottom - chartH * g / 4;
            ctx.fill(x, gy, x + w, gy + 1, 0x20FFFFFF);
        }
        double barW = (double) w / days;
        int hover = -1;
        for (int i = 0; i < days; i++) {
            int bx = x + (int) (i * barW) + 1;
            int bw = Math.max(1, (int) barW - 2);
            if (Ui.inside(mouseX, mouseY, bx, top, bw + 1, chartH)) {
                hover = i;
            }
            if (vals[i] <= 0 && (metric != Metric.FIGHTS || losses[i] == 0)) {
                continue;
            }
            int h = (int) (chartH * Math.max(0, vals[i]) / max);
            ctx.fill(bx, bottom - h, bx + bw, bottom, i == hover ? 0xFF9BE15D : 0xFF5DAA2E);
            if (metric == Metric.FIGHTS && losses[i] > 0) {
                int lh = (int) (chartH * losses[i] / max);
                ctx.fill(bx, bottom - h - lh, bx + bw, bottom - h, i == hover ? 0xFFFF8080 : 0xFFD04040);
            }
        }
        String maxLabel = metric == Metric.ACCURACY ? "100%" : String.format("%.0f%s", max, metric.unit);
        ctx.drawTextWithShadow(font, maxLabel, x + 2, top + 2, Ui.DIM);
        ctx.drawTextWithShadow(font, today.minusDays(days - 1).toString(), x, bottom + 3, Ui.DIM);
        ctx.drawTextWithShadow(font, "today", x + w - font.getWidth("today"), bottom + 3, Ui.DIM);
        String summary = metric == Metric.ACCURACY
            ? (counted == 0 ? "No fights in this time." : String.format("Average accuracy: %.0f%% over %d fight days", total / counted, counted))
            : metric == Metric.FIGHTS ? String.format("%.0f wins, %d losses", total, java.util.Arrays.stream(losses).sum())
            : String.format("Total: %.0f%s, about %.1f%s a day", total, metric.unit, total / days, metric.unit);
        ctx.drawTextWithShadow(font, summary, x + 200, this.height - 47, Ui.TEXT);
        if (hover >= 0) {
            LocalDate d = today.minusDays(days - 1 - hover);
            String v = metric == Metric.FIGHTS ? (int) vals[hover] + " won, " + losses[hover] + " lost"
                : vals[hover] < 0 ? "no fights" : String.format("%.0f%s", vals[hover], metric.unit);
            String tip = d + ": " + v;
            int tw = font.getWidth(tip) + 8;
            int tx = Math.min(mouseX + 8, this.width - tw - 2);
            ctx.fill(tx, mouseY - 14, tx + tw, mouseY - 2, 0xE0000000);
            ctx.drawTextWithShadow(font, tip, tx + 4, mouseY - 12, Ui.TEXT);
        }
        if (metric != Metric.FIGHTS && metric != Metric.ACCURACY && total == 0) {
            ctx.drawCenteredTextWithShadow(font, "Nothing recorded yet. UNK saves your stats every 5 minutes while you play.", this.width / 2, (top + bottom) / 2, Ui.MUTED);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        this.client.setScreen(parent);
    }
}
