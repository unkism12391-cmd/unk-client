package com.unkclient.ui;

import com.unkclient.combat.Fight;
import com.unkclient.combat.FightHistory;
import com.unkclient.combat.FightTracker;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** Your fight stats: this session, all time and personal bests. Opened from the Fight Stats mod's settings. */
public class StatsScreen extends Screen {
    private final Screen parent;
    private int cx;
    private int cw;
    private int cy;

    public StatsScreen(Screen parent) {
        super(Text.literal("Fight Stats"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        cw = Math.min(360, this.width - 20);
        cx = (this.width - cw) / 2;
        cy = 40;
        int bw = (cw - 8) / 3;
        int y = this.height - 52;
        this.addDrawableChild(new UnkButton(cx, y, bw, 20, "This Session", UnkButton.Style.PLAIN,
            () -> this.client.setScreen(new FightHistoryScreen(this, true))));
        this.addDrawableChild(new UnkButton(cx + bw + 4, y, bw, 20, "Match History", UnkButton.Style.PLAIN,
            () -> this.client.setScreen(new FightHistoryScreen(this, false))));
        UnkButton last = new UnkButton(cx + (bw + 4) * 2, y, bw, 20, "Last Fight Review", UnkButton.Style.ACCENT, () -> {
            var all = FightHistory.all();
            if (!all.isEmpty()) {
                this.client.setScreen(new com.unkclient.ui.GameReviewScreen(this, all.get(0)));
            }
        });
        last.active = !FightHistory.all().isEmpty();
        this.addDrawableChild(last);
        this.addDrawableChild(new UnkButton(this.width / 2 - 100, this.height - 27, 200, 20, ScreenTexts.DONE.getString(), UnkButton.Style.PLAIN, this::close));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        var font = this.textRenderer;
        ctx.drawItem(new ItemStack(Items.DIAMOND_SWORD), this.width / 2 - font.getWidth(this.title) / 2 - 20, 8);
        ctx.drawCenteredTextWithShadow(font, this.title, this.width / 2, 12, 0xFFFFFFFF);

        var session = FightHistory.totals(FightHistory.session());
        var all = FightHistory.totals(FightHistory.all());
        int half = cw / 2 - 4;
        statBlock(ctx, "THIS SESSION", new ItemStack(Items.CLOCK), session, cx, cy);
        statBlock(ctx, "ALL TIME", new ItemStack(Items.WRITABLE_BOOK), all, cx + half + 8, cy);

        int y = cy + 84;
        ctx.drawItem(new ItemStack(Items.GOLDEN_APPLE), cx, y - 4);
        ctx.drawTextWithShadow(font, "PERSONAL BESTS", cx + 20, y, Ui.MUTED);
        y += 16;
        int bestAcc = 0;
        int bestCombo = 0;
        float bestDmg = 0;
        long fastest = Long.MAX_VALUE;
        for (var f : FightHistory.all()) {
            if (f.hits + f.misses >= 10) {
                bestAcc = Math.max(bestAcc, f.accuracy());
            }
            bestCombo = Math.max(bestCombo, f.maxCombo);
            bestDmg = Math.max(bestDmg, f.damageDealt);
            if (f.result == Fight.Result.WIN) {
                fastest = Math.min(fastest, f.durationMs());
            }
        }
        String[] bests = {
            "Accuracy (10+ swings): " + bestAcc + "%",
            "Longest combo: " + bestCombo,
            String.format("Most damage in a fight: %.0f", bestDmg),
            "Fastest win: " + (fastest == Long.MAX_VALUE ? "-" : String.format("%.1fs", fastest / 1000.0)),
            "Best win streak: " + all.bestStreak(),
        };
        for (String b : bests) {
            ctx.drawTextWithShadow(font, b, cx + 4, y, Ui.TEXT);
            y += 11;
        }
        var live = FightTracker.current();
        if (live != null) {
            ctx.drawTextWithShadow(font, "In a fight with " + live.opponent + ": " + live.hits + " hits, " + live.accuracy() + "% accuracy", cx, this.height - 66, 0xFFFFFF55);
        }
    }

    private void statBlock(DrawContext ctx, String title, ItemStack icon, FightHistory.Totals t, int x, int y) {
        var font = this.textRenderer;
        ctx.drawItem(icon, x, y - 4);
        ctx.drawTextWithShadow(font, title, x + 20, y, Ui.MUTED);
        y += 4;
        ctx.drawTextWithShadow(font, "Fights: " + t.fights(), x + 4, y + 12, Ui.TEXT);
        ctx.drawTextWithShadow(font, Text.literal("W/L: ").append(Text.literal(t.wins() + "").withColor(0x55FF55)).append(" - ").append(Text.literal(t.losses() + "").withColor(0xFF5555)), x + 4, y + 23, Ui.TEXT);
        ctx.drawTextWithShadow(font, "K/D: " + t.kd(), x + 4, y + 34, Ui.TEXT);
        ctx.drawTextWithShadow(font, "Accuracy: " + t.accuracy() + "%", x + 4, y + 45, Ui.TEXT);
        ctx.drawTextWithShadow(font, String.format("Damage: %.0f dealt / %.0f taken", t.dealt(), t.taken()), x + 4, y + 56, Ui.TEXT);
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
