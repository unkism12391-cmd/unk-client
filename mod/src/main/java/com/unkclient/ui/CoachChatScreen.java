package com.unkclient.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.unkclient.combat.Fight;
import com.unkclient.combat.FightHistory;
import com.unkclient.combat.GameReview;
import com.unkclient.phone.PhoneBridge;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Ask the Coach: chat with an AI coach (Claude) about one fight. The launcher makes the call
 * with the player's own Anthropic API key, which is pasted here once and kept encrypted by the launcher.
 */
public class CoachChatScreen extends Screen {
    private record Msg(String role, String text) {
    }

    private enum Mode { CHECKING, KEY, CHAT }

    /** Conversations per fight (by start time), kept while the game is open. */
    private static final Map<Long, List<Msg>> CHATS = new HashMap<>();
    private static final String[] SUGGESTIONS = {"What did I do worst?", "How do I stop getting comboed?", "Give me a drill to practise"};

    private final Screen parent;
    private final Fight f;
    private final List<Msg> chat;
    /** Read answers out loud (kept while the game is open). */
    private static boolean voice = true;

    private Mode mode = Mode.CHECKING;
    private boolean waiting;
    private boolean listening;
    private String error = "";
    private String draft = "";
    private int scroll;
    private TextFieldWidget field;
    private int cx;
    private int cw;

    public CoachChatScreen(Screen parent, Fight fight) {
        super(Text.literal("Ask the Coach"));
        this.parent = parent;
        this.f = fight;
        this.chat = CHATS.computeIfAbsent(fight.start, k -> new ArrayList<>());
        JsonObject check = new JsonObject();
        check.addProperty("check", true);
        PhoneBridge.ask("/coach", check, Duration.ofSeconds(5)).thenAccept(r -> MinecraftClient.getInstance().execute(() -> {
            if (r.has("error")) {
                error = PhoneBridge.str(r, "error");
                mode = Mode.CHAT;
            } else {
                mode = PhoneBridge.bool(r, "hasKey") ? Mode.CHAT : Mode.KEY;
            }
            if (this.client != null && this.client.currentScreen == this) {
                this.clearAndInit();
            }
        }));
    }

    @Override
    protected void init() {
        cw = Math.min(380, this.width - 20);
        cx = (this.width - cw) / 2;
        int bottom = this.height - 27;
        this.addDrawableChild(new UnkButton(this.width / 2 - 100, bottom, 200, 20, ScreenTexts.DONE.getString(), UnkButton.Style.PLAIN, this::close));
        if (mode == Mode.KEY) {
            field = new TextFieldWidget(this.textRenderer, cx + 1, this.height / 2 + 6, cw - 92, 18, Text.literal("API key"));
            field.setMaxLength(200);
            field.setPlaceholder(Text.literal("Paste your key (sk-ant-...)"));
            // Show dots instead of the key.
            field.addFormatter((text, start) -> net.minecraft.text.OrderedText.styledForwardsVisitedString("*".repeat(text.length()), net.minecraft.text.Style.EMPTY));
            this.addDrawableChild(field);
            this.setInitialFocus(field);
            this.addDrawableChild(new UnkButton(cx + cw - 86, this.height / 2 + 5, 86, 20, "Save Key", UnkButton.Style.ACCENT, this::saveKey));
        } else if (mode == Mode.CHAT) {
            int y = bottom - 26;
            field = new TextFieldWidget(this.textRenderer, cx + 1, y + 1, cw - 64 - 58, 18, Text.literal("Question"));
            field.setMaxLength(500);
            field.setPlaceholder(Text.literal(listening ? "Listening... speak now" : waiting ? "The coach is thinking..." : "Ask about this fight..."));
            // Talk: say your question instead of typing it.
            UnkButton talk = new UnkButton(cx + cw - 58 - 58, y, 54, 20, listening ? "Listening" : "Talk", listening ? UnkButton.Style.RED : UnkButton.Style.GREEN, this::talk);
            talk.active = !waiting && !listening;
            this.addDrawableChild(talk);
            this.addDrawableChild(new UnkButton(cx + cw - 70 - 74, 6, 70, 16, voice ? "Voice: On" : "Voice: Off", voice ? UnkButton.Style.GREEN : UnkButton.Style.PLAIN, () -> {
                voice = !voice;
                if (!voice) {
                    PhoneBridge.ask("/coach/hush", new JsonObject(), Duration.ofSeconds(3));
                }
                this.clearAndInit();
            }));
            field.setText(draft);
            field.setChangedListener(t -> draft = t);
            this.addDrawableChild(field);
            this.setInitialFocus(field);
            UnkButton send = new UnkButton(cx + cw - 58, y, 58, 20, "Send", UnkButton.Style.ACCENT, () -> send(draft));
            send.active = !waiting;
            this.addDrawableChild(send);
            if (chat.isEmpty()) {
                int sy = y - 24;
                int sw = (cw - 8) / 3;
                for (int i = 0; i < SUGGESTIONS.length; i++) {
                    String s = SUGGESTIONS[i];
                    UnkButton b = new UnkButton(cx + i * (sw + 4), sy, sw, 20, s, UnkButton.Style.PLAIN, () -> send(s));
                    b.active = !waiting;
                    this.addDrawableChild(b);
                }
            }
            this.addDrawableChild(new UnkButton(cx + cw - 70, 6, 70, 16, "Change Key", UnkButton.Style.PLAIN, () -> {
                mode = Mode.KEY;
                error = "";
                this.clearAndInit();
            }));
        }
    }

    private void talk() {
        if (listening || waiting) {
            return;
        }
        listening = true;
        error = "";
        PhoneBridge.ask("/coach/hush", new JsonObject(), Duration.ofSeconds(3));
        this.clearAndInit();
        PhoneBridge.ask("/coach/listen", new JsonObject(), Duration.ofSeconds(35)).thenAccept(r -> MinecraftClient.getInstance().execute(() -> {
            listening = false;
            String said = PhoneBridge.str(r, "text");
            if (!said.isEmpty()) {
                send(said);
            } else {
                error = PhoneBridge.str(r, "error");
                if (this.client != null && this.client.currentScreen == this) {
                    this.clearAndInit();
                }
            }
        }));
    }

    private void saveKey() {
        String key = field == null ? "" : field.getText().trim();
        if (key.isEmpty()) {
            return;
        }
        JsonObject body = new JsonObject();
        body.addProperty("key", key);
        field.setText("");
        PhoneBridge.ask("/coach/key", body, Duration.ofSeconds(5)).thenAccept(r -> MinecraftClient.getInstance().execute(() -> {
            if (PhoneBridge.bool(r, "ok")) {
                error = "";
                mode = Mode.CHAT;
            } else {
                error = PhoneBridge.str(r, "error");
            }
            this.clearAndInit();
        }));
    }

    private void send(String text) {
        String q = text == null ? "" : text.trim();
        if (q.isEmpty() || waiting) {
            return;
        }
        JsonObject body = new JsonObject();
        body.addProperty("context", context());
        JsonArray history = new JsonArray();
        for (Msg m : chat) {
            JsonObject h = new JsonObject();
            h.addProperty("role", m.role());
            h.addProperty("text", m.text());
            history.add(h);
        }
        body.add("history", history);
        body.addProperty("question", q);
        body.addProperty("voice", voice);
        chat.add(new Msg("user", q));
        draft = "";
        waiting = true;
        error = "";
        scroll = 0;
        this.clearAndInit();
        PhoneBridge.ask("/coach", body, Duration.ofSeconds(130)).thenAccept(r -> MinecraftClient.getInstance().execute(() -> {
            waiting = false;
            String answer = PhoneBridge.str(r, "answer");
            if (!answer.isEmpty()) {
                chat.add(new Msg("assistant", answer));
            } else {
                // Didn't get through: take the question back so it can be sent again.
                if (!chat.isEmpty() && chat.get(chat.size() - 1).role().equals("user")) {
                    draft = chat.remove(chat.size() - 1).text();
                }
                error = PhoneBridge.str(r, "error");
                if (PhoneBridge.bool(r, "needKey")) {
                    mode = Mode.KEY;
                }
            }
            if (this.client != null && this.client.currentScreen == this) {
                this.clearAndInit();
            }
        }));
    }

    /** The fight, as plain text for the coach. */
    private String context() {
        GameReview.Review r = GameReview.review(f);
        StringBuilder s = new StringBuilder();
        s.append("Result: ").append(MatchReportScreen.resultText(f.result)).append(" vs ").append(f.opponent)
            .append(", ").append(f.durationMs() / 1000).append("s").append(f.server == null ? "" : ", server " + f.server).append('\n');
        s.append("Accuracy score ").append(r.accuracy()).append(" (rating ~").append(r.rating()).append(")\n");
        s.append(String.format("Hits %d, misses %d (aim %d%%), crits %d, fully charged hits %d%%, sprint hits %d%%, avg reach %.2f blocks%n",
            f.hits, f.misses, f.accuracy(), f.crits, f.pct(f.fullCooldownHits), f.pct(f.sprintHits), f.avgReach()));
        s.append(String.format("Damage dealt %.0f, taken %.0f. Hits taken %d. Best combo %d, theirs %d. First hit: %s%n",
            f.damageDealt, f.damageTaken, f.hitsTaken, f.maxCombo, f.theirMaxCombo, f.firstHitMine ? "me" : "them"));
        s.append("Exchanges:\n");
        int i = 1;
        for (var x : r.exchanges()) {
            if (i > 40) {
                break;
            }
            s.append(String.format("%d. %.1fs %s: %d hits (%d crits), %d misses, %d taken. %s%n",
                i++, x.start() / 1000.0, x.grade().label, x.hits(), x.crits(), x.misses(), x.taken(), x.why()));
        }
        var trends = GameReview.trends(FightHistory.all());
        if (!trends.isEmpty()) {
            s.append("Trends: ").append(String.join(" ", trends)).append('\n');
        }
        return s.toString();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        var font = this.textRenderer;
        ctx.drawItem(new net.minecraft.item.ItemStack(net.minecraft.item.Items.BOOK), cx, 6);
        ctx.drawTextWithShadow(font, "Ask the Coach", cx + 20, 8, 0xFFFFFFFF);
        ctx.drawTextWithShadow(font, Ui.fit(font, "about your " + MatchReportScreen.resultText(f.result).toLowerCase() + " vs " + f.opponent, cw - 100), cx + 20, 18, Ui.MUTED);

        switch (mode) {
            case CHECKING -> ctx.drawCenteredTextWithShadow(font, "Connecting to UNK Client...", this.width / 2, this.height / 2, Ui.MUTED);
            case KEY -> {
                int y = this.height / 2 - 58;
                String[] lines = {
                    "The coach is an AI (Claude by Anthropic). It uses your own Anthropic API key.",
                    "Get one at console.anthropic.com > API Keys, then paste it below.",
                    "Your key is stored encrypted on this PC and only sent to Anthropic.",
                    "Each question costs a little on your Anthropic account.",
                };
                for (String l : lines) {
                    for (OrderedText line : font.wrapLines(StringVisitable.plain(l), cw)) {
                        ctx.drawTextWithShadow(font, line, cx, y, Ui.TEXT);
                        y += 11;
                    }
                }
            }
            case CHAT -> renderChat(ctx);
        }
        if (!error.isEmpty()) {
            int ey = mode == Mode.KEY ? this.height / 2 + 30 : this.height - 66 - (chat.isEmpty() ? 24 : 0);
            ctx.drawTextWithShadow(font, Ui.fit(font, error, cw), cx, ey, 0xFFFF7070);
        }
    }

    private void renderChat(DrawContext ctx) {
        var font = this.textRenderer;
        int top = 34;
        int bottom = this.height - 58 - (chat.isEmpty() ? 24 : 0) - (error.isEmpty() ? 0 : 12);
        int maxW = (int) (cw * 0.8);
        // Lay out every bubble, then draw the ones that fit, newest at the bottom.
        List<Object[]> bubbles = new ArrayList<>();
        int total = 0;
        for (Msg m : chat) {
            List<OrderedText> lines = font.wrapLines(StringVisitable.plain(m.text()), maxW - 8);
            int h = lines.size() * 10 + 6;
            bubbles.add(new Object[] {m, lines, h});
            total += h + 4;
        }
        if (waiting) {
            total += 20;
        }
        scroll = Math.max(0, Math.min(scroll, total - (bottom - top)));
        int y = bottom - total + scroll;
        ctx.enableScissor(cx, top, cx + cw, bottom);
        for (Object[] b : bubbles) {
            Msg m = (Msg) b[0];
            @SuppressWarnings("unchecked")
            List<OrderedText> lines = (List<OrderedText>) b[1];
            int h = (int) b[2];
            int w = 0;
            for (OrderedText l : lines) {
                w = Math.max(w, font.getWidth(l));
            }
            w += 8;
            boolean mine = m.role().equals("user");
            int bx = mine ? cx + cw - w : cx;
            ctx.fill(bx, y, bx + w, y + h, mine ? 0xC03A2D5C : 0xC0202020);
            int ly = y + 3;
            for (OrderedText l : lines) {
                ctx.drawTextWithShadow(font, l, bx + 4, ly, mine ? 0xFFFFFFFF : 0xFFE8E8E8);
                ly += 10;
            }
            y += h + 4;
        }
        if (waiting) {
            String dots = ".".repeat((int) (System.currentTimeMillis() / 400 % 4));
            ctx.drawTextWithShadow(font, "Coach is thinking" + dots, cx + 2, y + 4, Ui.MUTED);
        }
        ctx.disableScissor();
        if (chat.isEmpty() && !waiting) {
            ctx.drawCenteredTextWithShadow(font, "Ask anything about this fight, or pick a question below.", this.width / 2, (top + bottom) / 2, Ui.MUTED);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll += (int) (vertical * 20);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER) {
            if (mode == Mode.CHAT) {
                send(draft);
                return true;
            }
            if (mode == Mode.KEY) {
                saveKey();
                return true;
            }
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        PhoneBridge.ask("/coach/hush", new JsonObject(), Duration.ofSeconds(3));
        this.client.setScreen(parent);
    }
}
