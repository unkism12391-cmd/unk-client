package com.unkclient.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.unkclient.phone.PhoneBridge;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** The UNK ELO tier list: every ranked UNK player, best first, grouped into tiers. Click someone for their profile. */
public class TierListScreen extends Screen {
    private static final int ROW = 20;

    private final Screen parent;
    private final List<JsonObject> players = new ArrayList<>();
    private String me = "";
    private String error = "";
    private boolean loading = true;
    private int scroll;
    private int filter = -1; // -1 = all tiers, else index into EloTiers.TIERS
    private int lx;
    private int lw;
    private int top;
    private int bottom;

    private final boolean adminView;
    private String search = "";
    private boolean stale;

    public TierListScreen(Screen parent) {
        this(parent, false);
    }

    /** adminView: the Admin Panel (everyone, banned players too, with a name search). */
    public TierListScreen(Screen parent, boolean adminView) {
        super(Text.literal(adminView ? "Admin Panel" : "UNK Tier List"));
        this.parent = parent;
        this.adminView = adminView;
        load();
    }

    private void load() {
        loading = true;
        PhoneBridge.getJson(adminView ? "/elo/top?all=1" : "/elo/top", Duration.ofSeconds(20)).thenAccept(r -> MinecraftClient.getInstance().execute(() -> {
            loading = false;
            players.clear();
            if (r.has("error")) {
                error = PhoneBridge.str(r, "error");
                return;
            }
            me = PhoneBridge.str(r, "me");
            for (JsonElement e : PhoneBridge.arr(r, "players")) {
                players.add(e.getAsJsonObject());
            }
        }));
    }

    private List<JsonObject> shown() {
        String q = search.toLowerCase(java.util.Locale.ROOT).trim();
        List<JsonObject> out = new ArrayList<>();
        for (JsonObject p : players) {
            if (filter >= 0 && EloTiers.of((int) PhoneBridge.num(p, "elo")) != EloTiers.TIERS[filter]) {
                continue;
            }
            if (!q.isEmpty() && !PhoneBridge.str(p, "name").toLowerCase(java.util.Locale.ROOT).contains(q)) {
                continue;
            }
            out.add(p);
        }
        return out;
    }

    @Override
    protected void init() {
        if (stale) {
            stale = false;
            load();
        }
        lw = Math.min(380, this.width - 20);
        if (adminView) {
            var field = new net.minecraft.client.gui.widget.TextFieldWidget(this.textRenderer, (this.width - Math.min(380, this.width - 20)) / 2 + 1, 46, Math.min(380, this.width - 20) - 2, 12, Text.literal("Search"));
            field.setPlaceholder(Text.literal("Search a player..."));
            field.setText(search);
            field.setChangedListener(s -> {
                search = s;
                scroll = 0;
            });
            this.addDrawableChild(field);
        }
        lx = (this.width - lw) / 2;
        // Tier filters.
        int n = EloTiers.TIERS.length + 1;
        int bw = (lw - (n - 1) * 2) / n;
        for (int i = -1; i < EloTiers.TIERS.length; i++) {
            int idx = i;
            int bx = lx + (i + 1) * (bw + 2);
            UnkButton b = new UnkButton(bx, 24, bw, 20, i < 0 ? "All" : "", i == filter ? UnkButton.Style.ACCENT : UnkButton.Style.PLAIN, () -> {
                filter = idx;
                scroll = 0;
                this.clearAndInit();
            });
            if (i >= 0) {
                b.icon(new ItemStack(EloTiers.TIERS[i].icon()));
            }
            this.addDrawableChild(b);
        }
        top = 60;
        bottom = this.height - 34;
        // Ranked on/off, next to Done.
        boolean ranked = com.unkclient.combat.RankedSetting.on();
        UnkButton toggle = new UnkButton(this.width / 2 + 104, this.height - 27, 96, 20, ranked ? "Ranked: ON" : "Ranked: OFF",
            ranked ? UnkButton.Style.GREEN : UnkButton.Style.RED, () -> {
                com.unkclient.combat.RankedSetting.set(!com.unkclient.combat.RankedSetting.on());
                this.clearAndInit();
            });
        toggle.active = com.unkclient.combat.RankedSetting.canChange();
        this.addDrawableChild(toggle);
        this.addDrawableChild(new UnkButton(this.width / 2 - 100, this.height - 27, 200, 20, ScreenTexts.DONE.getString(), UnkButton.Style.PLAIN, this::close));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        var font = this.textRenderer;
        ctx.drawItem(new ItemStack(net.minecraft.item.Items.NETHERITE_INGOT), this.width / 2 - 52, 5);
        ctx.drawCenteredTextWithShadow(font, this.title, this.width / 2, 9, 0xFFFFFFFF);
        if (adminView) {
            // the search box sits where the ranked hint goes
        } else if (!com.unkclient.combat.RankedSetting.on()) {
            ctx.drawTextWithShadow(font, "Ranked is off: your kills and deaths don't count.", lx, 48, 0xFFFF7070);
        } else if (!com.unkclient.combat.RankedSetting.canChange()) {
            ctx.drawTextWithShadow(font, "In a fight: ranked can be switched after it ends.", lx, 48, Ui.MUTED);
        }
        if (loading || !error.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, loading ? "Loading the tier list..." : error, this.width / 2, this.height / 2, Ui.MUTED);
            return;
        }
        List<JsonObject> list = shown();
        if (list.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, "Nobody in this tier yet.", this.width / 2, this.height / 2, Ui.MUTED);
            return;
        }
        int visible = (bottom - top) / ROW;
        scroll = Math.max(0, Math.min(scroll, list.size() - visible));
        ctx.enableScissor(lx, top, lx + lw, bottom);
        for (int i = scroll; i < Math.min(list.size(), scroll + visible + 1); i++) {
            JsonObject p = list.get(i);
            int y = top + (i - scroll) * ROW;
            String uuid = PhoneBridge.str(p, "uuid");
            int elo = (int) PhoneBridge.num(p, "elo");
            EloTiers.Tier tier = EloTiers.of(elo);
            boolean mine = uuid.equals(me);
            boolean hover = Ui.inside(mouseX, mouseY, lx, y, lw, ROW - 2);
            ctx.fill(lx, y, lx + lw, y + ROW - 2, mine ? 0x603A2D5C : hover ? 0x40FFFFFF : 0x30000000);
            ctx.fill(lx, y, lx + 2, y + ROW - 2, tier.color());
            int rank = players.indexOf(p) + 1;
            ctx.drawTextWithShadow(font, "#" + rank, lx + 6, y + 5, rank <= 3 ? 0xFFFFD700 : Ui.MUTED);
            if (!Icons.head(ctx, uuid, lx + 36, y + 1, 16)) {
                ctx.fill(lx + 36, y + 1, lx + 52, y + 17, Ui.AVATAR);
            }
            ctx.drawTextWithShadow(font, PhoneBridge.str(p, "name") + (mine ? "  (you)" : ""), lx + 58, y + 5, Ui.TEXT);
            int tagX = lx + 62 + font.getWidth(PhoneBridge.str(p, "name") + (mine ? "  (you)" : ""));
            String badge = PhoneBridge.str(p, "badge");
            if (!badge.isEmpty()) {
                ctx.drawTextWithShadow(font, "[" + badge + "]", tagX, y + 5, EloProfileScreen.badgeColor(badge));
                tagX += font.getWidth("[" + badge + "]") + 4;
            }
            if (PhoneBridge.bool(p, "banned")) {
                ctx.drawTextWithShadow(font, "BANNED", tagX, y + 5, 0xFFFF5555);
            }
            ctx.drawItem(new ItemStack(tier.icon()), lx + lw - 92, y + 1);
            ctx.drawTextWithShadow(font, tier.name(), lx + lw - 74, y + 5, tier.color());
            String e = String.valueOf(elo);
            ctx.drawTextWithShadow(font, e, lx + lw - 4 - font.getWidth(e), y + 5, Ui.TEXT);
        }
        ctx.disableScissor();
        if (list.size() > visible) {
            ctx.drawTextWithShadow(font, (scroll + 1) + "-" + Math.min(list.size(), scroll + visible) + " of " + list.size(), lx, bottom + 2, Ui.DIM);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (!loading && click.y() >= top && click.y() < bottom && click.x() >= lx && click.x() < lx + lw) {
            int i = scroll + (int) ((click.y() - top) / ROW);
            List<JsonObject> list = shown();
            if (i >= 0 && i < list.size()) {
                stale = true;
                this.client.setScreen(new EloProfileScreen(this, PhoneBridge.str(list.get(i), "uuid")));
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll -= (int) Math.signum(vertical) * 3;
        return true;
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
