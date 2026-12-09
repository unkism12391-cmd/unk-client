package com.unkclient.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.unkclient.phone.PhoneBridge;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/**
 * A UNK player's profile: Elo, tier, rank, K/D, time on UNK Client, last played, member since, and
 * recent ranked fights. Admins also get tools here: set Elo, reset, ban, badge, and undo a kill.
 */
public class EloProfileScreen extends Screen {
    private static final String[] BADGES = {"", "Owner", "Admin", "Staff", "Tester", "VIP"};

    private final Screen parent;
    private final String uuid;
    private JsonObject data;
    private String error = "";
    private String note = "";
    private String eloText = "";
    private boolean busy;

    public EloProfileScreen(Screen parent, String uuid) {
        super(Text.literal("Profile"));
        this.parent = parent;
        this.uuid = uuid;
        load();
    }

    private void load() {
        PhoneBridge.getJson("/elo/player?uuid=" + uuid, Duration.ofSeconds(20)).thenAccept(r -> MinecraftClient.getInstance().execute(() -> {
            if (r.has("error")) {
                error = PhoneBridge.str(r, "error");
            } else {
                data = r;
            }
            if (this.client != null && this.client.currentScreen == this) {
                this.clearAndInit();
            }
        }));
    }

    private boolean admin() {
        return data != null && PhoneBridge.bool(data, "admin");
    }

    private void act(String action, Object value, String done) {
        if (busy) {
            return;
        }
        busy = true;
        JsonObject body = new JsonObject();
        body.addProperty("action", action);
        body.addProperty("target", uuid);
        if (value instanceof Number n) {
            body.addProperty("value", n);
        } else if (value != null) {
            body.addProperty("value", value.toString());
        }
        PhoneBridge.ask("/elo/admin", body, Duration.ofSeconds(20)).thenAccept(r -> MinecraftClient.getInstance().execute(() -> {
            busy = false;
            note = PhoneBridge.bool(r, "ok") ? done : "Failed: " + PhoneBridge.str(r, "error");
            load();
        }));
    }

    @Override
    protected void init() {
        this.addDrawableChild(new UnkButton(this.width / 2 - 100, this.height - 27, 200, 20, ScreenTexts.DONE.getString(), UnkButton.Style.PLAIN, this::close));
        if (!admin()) {
            return;
        }
        // Admin tools, down the right side.
        JsonObject p = PhoneBridge.obj(data, "player");
        int x = Math.min(this.width - 124, this.width / 2 + 180);
        int y = 14;
        TextFieldWidget field = new TextFieldWidget(this.textRenderer, x + 1, y + 13, 60, 18, Text.literal("Elo"));
        field.setMaxLength(4);
        field.setText(eloText.isEmpty() ? String.valueOf(PhoneBridge.num(p, "elo")) : eloText);
        field.setChangedListener(t -> eloText = t);
        this.addDrawableChild(field);
        this.addDrawableChild(new UnkButton(x + 64, y + 12, 56, 20, "Set Elo", UnkButton.Style.ACCENT, () -> {
            try {
                act("setElo", Integer.parseInt(field.getText().trim()), "Elo set.");
                eloText = "";
            } catch (NumberFormatException e) {
                note = "Type a number (100-5000).";
            }
        }));
        this.addDrawableChild(new UnkButton(x, y + 36, 120, 20, "Reset Stats", UnkButton.Style.PLAIN, () -> act("resetStats", null, "Reset to 1000 Elo, 0 kills.")));
        boolean banned = PhoneBridge.bool(p, "banned");
        this.addDrawableChild(new UnkButton(x, y + 58, 120, 20, banned ? "Unban from Ranked" : "Ban from Ranked", banned ? UnkButton.Style.GREEN : UnkButton.Style.RED,
            () -> act(banned ? "unban" : "ban", null, banned ? "Unbanned." : "Banned from ranked.")));
        String badge = PhoneBridge.str(p, "badge");
        int at = java.util.Arrays.asList(BADGES).indexOf(badge);
        String next = BADGES[(at + 1) % BADGES.length];
        this.addDrawableChild(new UnkButton(x, y + 80, 120, 20, "Badge: " + (badge.isEmpty() ? "None" : badge), UnkButton.Style.PLAIN,
            () -> act("badge", next, next.isEmpty() ? "Badge removed." : "Badge set to " + next + ".")));
        // Undo buttons next to each recent ranked fight.
        int ry = recentTop();
        for (JsonElement e : PhoneBridge.arr(data, "recent")) {
            if (ry > this.height - 44) {
                break;
            }
            long id = PhoneBridge.num(e.getAsJsonObject(), "id");
            this.addDrawableChild(new UnkButton(contentX() + contentW() + 4, ry - 2, 36, 12, "Undo", UnkButton.Style.RED, () -> act("undoKill", id, "Kill undone, Elo given back.")));
            ry += 11;
        }
    }

    private int contentW() {
        return Math.min(340, this.width - 20 - (admin() ? 130 : 0));
    }

    private int contentX() {
        return admin() ? Math.max(10, this.width / 2 - 170 - 60) : (this.width - contentW()) / 2;
    }

    private int recentTop() {
        return 14 + 60 + 4 * 12 + 8 + 12;
    }

    private static String ago(String iso) {
        try {
            long s = Duration.between(Instant.parse(iso), Instant.now()).getSeconds();
            if (s < 600) {
                return "online now";
            }
            if (s < 3600) {
                return s / 60 + " minutes ago";
            }
            if (s < 86400) {
                return s / 3600 + " hours ago";
            }
            return s / 86400 + " days ago";
        } catch (RuntimeException e) {
            return "-";
        }
    }

    private static String date(String iso) {
        try {
            return DateTimeFormatter.ofPattern("MMM d, yyyy").withZone(ZoneId.systemDefault()).format(Instant.parse(iso));
        } catch (RuntimeException e) {
            return "-";
        }
    }

    /** The badge as a colored tag, or "" for none. */
    static int badgeColor(String badge) {
        return switch (badge) {
            case "Owner" -> 0xFFFF5555;
            case "Admin" -> 0xFFFFAA00;
            case "Staff" -> 0xFF55FFFF;
            case "Tester" -> 0xFF55FF55;
            default -> 0xFFFF55FF;
        };
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        var font = this.textRenderer;
        if (data == null) {
            ctx.drawCenteredTextWithShadow(font, error.isEmpty() ? "Loading profile..." : error, this.width / 2, this.height / 2, Ui.MUTED);
            return;
        }
        JsonObject p = PhoneBridge.obj(data, "player");
        int elo = (int) PhoneBridge.num(p, "elo");
        EloTiers.Tier tier = EloTiers.of(elo);
        int w = contentW();
        int x = contentX();
        int y = 14;
        Ui.panel(ctx, x, y, w, 52);
        if (!Icons.head(ctx, uuid, x + 8, y + 8, 36)) {
            var m = ctx.getMatrices();
            m.pushMatrix();
            m.translate(x + 8, y + 8);
            m.scale(2.25f, 2.25f);
            ctx.drawItem(new ItemStack(tier.icon()), 0, 0);
            m.popMatrix();
        }
        String name = PhoneBridge.str(p, "name");
        ctx.drawTextWithShadow(font, name, x + 52, y + 9, Ui.TEXT);
        String badge = PhoneBridge.str(p, "badge");
        if (!badge.isEmpty()) {
            ctx.drawTextWithShadow(font, "[" + badge + "]", x + 56 + font.getWidth(name), y + 9, badgeColor(badge));
        }
        ctx.drawItem(new ItemStack(tier.icon()), x + 50, y + 22);
        ctx.drawTextWithShadow(font, tier.name() + "  -  " + elo + " Elo", x + 70, y + 26, tier.color());
        if (PhoneBridge.bool(p, "banned")) {
            ctx.drawTextWithShadow(font, "BANNED FROM RANKED", x + 52, y + 39, 0xFFFF5555);
        }
        String rank = "#" + PhoneBridge.num(data, "rank");
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x + w - 8 - font.getWidth(rank) * 2, y + 14);
        m.scale(2f, 2f);
        ctx.drawTextWithShadow(font, rank, 0, 0, PhoneBridge.num(data, "rank") <= 3 ? 0xFFFFD700 : Ui.TEXT);
        m.popMatrix();
        y += 60;

        long kills = PhoneBridge.num(p, "kills");
        long deaths = PhoneBridge.num(p, "deaths");
        long secs = PhoneBridge.num(p, "play_seconds");
        String[][] rows = {
            {"Kills / Deaths", kills + " / " + deaths + "   (K/D " + (deaths == 0 ? kills : String.format("%.2f", (double) kills / deaths)) + ")"},
            {"Time on UNK Client", secs / 3600 + "h " + secs % 3600 / 60 + "m"},
            {"Last played", ago(PhoneBridge.str(p, "last_seen"))},
            {"Member since", date(PhoneBridge.str(p, "first_seen"))},
        };
        for (String[] r : rows) {
            ctx.drawTextWithShadow(font, r[0], x + 4, y, Ui.MUTED);
            ctx.drawTextWithShadow(font, r[1], x + 120, y, Ui.TEXT);
            y += 12;
        }
        y += 8;
        ctx.drawTextWithShadow(font, "RECENT RANKED FIGHTS", x + 4, y, Ui.MUTED);
        y += 12;
        var recent = PhoneBridge.arr(data, "recent");
        if (recent.isEmpty()) {
            ctx.drawTextWithShadow(font, "None yet.", x + 4, y, Ui.DIM);
        }
        for (JsonElement e : recent) {
            if (y > this.height - 44) {
                break;
            }
            JsonObject k = e.getAsJsonObject();
            boolean won = PhoneBridge.bool(k, "won");
            long change = PhoneBridge.num(k, "change");
            ctx.drawTextWithShadow(font, (won ? "Beat " : "Lost to ") + PhoneBridge.str(k, "other"), x + 4, y, won ? Ui.GREEN : 0xFFFF7070);
            String c = (won ? "+" : "-") + change;
            ctx.drawTextWithShadow(font, c, x + w - 60 - font.getWidth(c), y, won ? Ui.GREEN : 0xFFFF7070);
            ctx.drawTextWithShadow(font, ago(PhoneBridge.str(k, "at")).replace("online now", "just now"), x + w - 54, y, Ui.DIM);
            y += 11;
        }
        if (admin()) {
            int ax = Math.min(this.width - 124, this.width / 2 + 180);
            ctx.drawTextWithShadow(font, "ADMIN", ax, 14, 0xFFFF5555);
            if (!note.isEmpty()) {
                int ny = 14 + 106;
                for (var line : font.wrapLines(net.minecraft.text.StringVisitable.plain(note), 120)) {
                    ctx.drawTextWithShadow(font, line, ax, ny, note.startsWith("Failed") ? 0xFFFF7070 : Ui.GREEN);
                    ny += 10;
                }
            }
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
