package com.unkclient.ui;

import com.unkclient.combat.Fight;
import com.unkclient.combat.FightHistory;
import com.unkclient.combat.GameReview;
import java.util.List;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Game Review, chess.com style: an accuracy score, every exchange of the fight graded from
 * Brilliant to Blunder on a timeline you can step through, the top things to fix, and trends.
 */
public class GameReviewScreen extends Screen {
    private final Screen parent;
    private final Fight f;
    private final GameReview.Review review;
    private final List<String> trends;
    private int selected;
    private int cx;
    private int cw;
    private int tlY;

    public GameReviewScreen(Screen parent, Fight fight) {
        super(Text.literal("Game Review"));
        this.parent = parent;
        this.f = fight;
        this.review = GameReview.review(fight);
        this.trends = GameReview.trends(FightHistory.all());
        // Start on the worst moment: that's what you most want to see.
        int worst = 0;
        for (int i = 0; i < review.exchanges().size(); i++) {
            if (review.exchanges().get(i).grade().ordinal() > review.exchanges().get(worst).grade().ordinal()) {
                worst = i;
            }
        }
        this.selected = worst;
    }

    @Override
    protected void init() {
        cw = Math.min(380, this.width - 20);
        cx = (this.width - cw) / 2;
        tlY = 62;
        int y = this.height - 52;
        int bw = (cw - 12) / 4;
        this.addDrawableChild(new UnkButton(cx, y, bw, 20, "< Prev", UnkButton.Style.PLAIN, () -> step(-1)));
        this.addDrawableChild(new UnkButton(cx + bw + 4, y, bw, 20, "Next >", UnkButton.Style.PLAIN, () -> step(1)));
        this.addDrawableChild(new UnkButton(cx + (bw + 4) * 2, y, bw, 20, "All Numbers", UnkButton.Style.PLAIN,
            () -> this.client.setScreen(new MatchReportScreen(this, f))));
        this.addDrawableChild(new UnkButton(cx + (bw + 4) * 3, y, bw, 20, "Ask the Coach", UnkButton.Style.ACCENT,
            () -> this.client.setScreen(new CoachChatScreen(this, f))));
        this.addDrawableChild(new UnkButton(this.width / 2 - 100, this.height - 27, 200, 20, ScreenTexts.DONE.getString(), UnkButton.Style.PLAIN, this::close));
    }

    private void step(int by) {
        int n = review.exchanges().size();
        if (n > 0) {
            selected = Math.floorMod(selected + by, n);
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        var font = this.textRenderer;
        int mid = this.width / 2;

        // Header: result and opponent.
        ctx.drawCenteredTextWithShadow(font, Text.literal(MatchReportScreen.resultText(f.result) + " vs " + f.opponent)
            .withColor(MatchReportScreen.resultColor(f.result) & 0xFFFFFF), mid, 8, 0xFFFFFFFF);

        // Accuracy and rating, big.
        String acc = String.valueOf(review.accuracy());
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(cx + 4, 22);
        m.scale(2f, 2f);
        ctx.drawTextWithShadow(font, acc, 0, 0, accuracyColor(review.accuracy()));
        m.popMatrix();
        int ax = cx + 8 + font.getWidth(acc) * 2;
        ctx.drawTextWithShadow(font, "Accuracy", ax, 23, Ui.MUTED);
        ctx.drawTextWithShadow(font, "Fought like ~" + review.rating(), ax, 33, Ui.TEXT);

        // How many of each grade.
        int gx = cx + cw;
        GameReview.Grade[] grades = GameReview.Grade.values();
        for (int i = grades.length - 1; i >= 0; i--) {
            String s = grades[i].symbol + " " + review.counts()[i];
            gx -= font.getWidth(s) + 8;
            ctx.drawTextWithShadow(font, s, gx, 28, grades[i].color);
        }

        // Timeline: one colored block per exchange.
        List<GameReview.Exchange> xs = review.exchanges();
        ctx.fill(cx, tlY, cx + cw, tlY + 14, 0x80000000);
        long dur = Math.max(1, f.durationMs());
        for (int i = 0; i < xs.size(); i++) {
            var x = xs.get(i);
            int x0 = cx + (int) (cw * Math.min(1.0, (double) x.start() / dur));
            int x1 = Math.max(x0 + 3, cx + (int) (cw * Math.min(1.0, (double) x.end() / dur)));
            ctx.fill(x0, tlY + 2, x1, tlY + 12, x.grade().color);
            if (i == selected) {
                ctx.drawStrokedRectangle(x0 - 2, tlY - 1, x1 - x0 + 4, 16, 0xFFFFFFFF);
            }
        }
        ctx.drawTextWithShadow(font, "0s", cx, tlY + 16, Ui.DIM);
        String end = (dur / 1000) + "s";
        ctx.drawTextWithShadow(font, end, cx + cw - font.getWidth(end), tlY + 16, Ui.DIM);

        int y = tlY + 30;
        if (xs.isEmpty()) {
            ctx.drawTextWithShadow(font, "Not enough happened in this fight to review it.", cx, y, Ui.MUTED);
        } else {
            // The selected exchange, like a move in a chess review.
            var x = xs.get(selected);
            Ui.panel(ctx, cx, y, cw, 34);
            String head = x.grade().symbol + "  " + x.grade().label + "   (" + (selected + 1) + " of " + xs.size() + ", at "
                + String.format("%.1fs", x.start() / 1000.0) + ")";
            ctx.drawTextWithShadow(font, head, cx + 6, y + 5, x.grade().color);
            ctx.drawTextWithShadow(font, Ui.fit(font, x.why(), cw - 12), cx + 6, y + 18, Ui.TEXT);
            y += 42;
        }

        // Top things to fix, then trends.
        y = section(ctx, "TOP THINGS TO FIX", review.fixes().isEmpty() ? List.of("Nothing big. Keep it up!") : review.fixes(), 0xFFFFAA00, y);
        if (!trends.isEmpty()) {
            section(ctx, "TRENDS", trends, 0xFF5C8BB0, y + 4);
        }
    }

    private int section(DrawContext ctx, String title, List<String> lines, int color, int y) {
        int limit = this.height - 58;
        if (y + 10 > limit) {
            return y;
        }
        ctx.drawTextWithShadow(this.textRenderer, title, cx, y, color);
        y += 11;
        for (String l : lines) {
            for (OrderedText line : this.textRenderer.wrapLines(StringVisitable.plain("- " + l), cw)) {
                if (y + 9 > limit) {
                    return y;
                }
                ctx.drawTextWithShadow(this.textRenderer, line, cx, y, Ui.TEXT);
                y += 10;
            }
        }
        return y;
    }

    private static int accuracyColor(int acc) {
        return acc >= 85 ? 0xFF26C2A3 : acc >= 70 ? 0xFF81B64C : acc >= 50 ? 0xFFF7C631 : 0xFFFA412D;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.y() >= tlY - 2 && click.y() <= tlY + 16 && click.x() >= cx && click.x() <= cx + cw) {
            long dur = Math.max(1, f.durationMs());
            long t = (long) ((click.x() - cx) / cw * dur);
            var xs = review.exchanges();
            long best = Long.MAX_VALUE;
            for (int i = 0; i < xs.size(); i++) {
                long d = t < xs.get(i).start() ? xs.get(i).start() - t : t > xs.get(i).end() ? t - xs.get(i).end() : 0;
                if (d < best) {
                    best = d;
                    selected = i;
                }
            }
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_LEFT) {
            step(-1);
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_RIGHT) {
            step(1);
            return true;
        }
        return super.keyPressed(input);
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
