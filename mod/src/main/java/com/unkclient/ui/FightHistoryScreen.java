package com.unkclient.ui;

import com.unkclient.combat.Fight;
import com.unkclient.combat.FightHistory;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** Every fight, newest first. Click one for its report. */
public class FightHistoryScreen extends Screen {
    private static final int ROW = 22;

    private final Screen parent;
    private final boolean sessionOnly;
    private int scroll;

    public FightHistoryScreen(Screen parent, boolean sessionOnly) {
        super(Text.literal(sessionOnly ? "This Session's Fights" : "Match History"));
        this.parent = parent;
        this.sessionOnly = sessionOnly;
    }

    private List<Fight> list() {
        return sessionOnly ? FightHistory.session() : FightHistory.all();
    }

    private int rows() {
        return Math.max(1, (this.height - 70) / ROW);
    }

    @Override
    protected void init() {
        List<Fight> list = list();
        scroll = Math.max(0, Math.min(scroll, list.size() - rows()));
        SimpleDateFormat fmt = new SimpleDateFormat("MMM d HH:mm");
        int y = 32;
        for (int i = scroll; i < Math.min(list.size(), scroll + rows()); i++) {
            Fight f = list.get(i);
            String label = MatchReportScreen.resultText(f.result) + "  vs " + f.opponent + "   " + f.accuracy() + "% acc   "
                + String.format("%.0f/%.0f dmg", f.damageDealt, f.damageTaken) + "   " + fmt.format(new Date(f.start));
            this.addDrawableChild(ButtonWidget.builder(Text.literal(label).withColor(MatchReportScreen.resultColor(f.result) & 0xFFFFFF),
                b -> this.client.setScreen(new com.unkclient.ui.GameReviewScreen(this, f))).dimensions(this.width / 2 - 170, y, 340, 20).build());
            y += ROW;
        }
        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> this.close()).dimensions(this.width / 2 - 100, this.height - 27, 200, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFFFF);
        if (list().isEmpty()) {
            ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal("No fights yet. Hit a player to start one."), this.width / 2, 60, 0xFFA0A0A0);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll = Math.max(0, scroll - (int) Math.signum(vertical));
        this.clearAndInit();
        return true;
    }

    @Override
    public void close() {
        this.client.setScreen(parent);
    }
}
