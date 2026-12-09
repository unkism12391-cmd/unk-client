package com.unkclient.ui;

import com.unkclient.UnkClient;
import com.unkclient.mods.Mod;
import com.unkclient.mods.Mods;
import com.unkclient.music.Music;
import com.unkclient.music.MusicSettings;
import com.unkclient.phone.PhoneBridge;
import com.unkclient.profile.Profile;
import com.unkclient.profile.ProfileManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** The UNK menu (Right Shift by default): one window, with a category list down the left. */
public class UnkMenuScreen extends Screen implements FriendsPanel.Host {
    public enum Category {
        FRIENDS("Friends", net.minecraft.item.Items.PLAYER_HEAD),
        PARTY("Party", net.minecraft.item.Items.CAKE),
        MUSIC("Music", net.minecraft.item.Items.JUKEBOX),
        TOOLS("Tools", net.minecraft.item.Items.CRAFTING_TABLE),
        PRESETS("Presets", net.minecraft.item.Items.WRITABLE_BOOK),
        MODS("Mods", net.minecraft.item.Items.COMPARATOR);

        final String label;
        final net.minecraft.item.ItemStack icon;

        Category(String label, net.minecraft.item.Item icon) {
            this.label = label;
            this.icon = new net.minecraft.item.ItemStack(icon);
        }
    }

    private static Category category = Category.FRIENDS;

    private final Screen parent;
    private final FriendsPanel friends = new FriendsPanel(this);
    private final PartyPanel party = new PartyPanel(this);
    private int cx;
    private int cy;
    private int cw;
    private int ch;

    /** Whether this account is a UNK ELO admin (asked each time the menu opens). */
    private static boolean isAdmin;

    public UnkMenuScreen(Screen parent) {
        super(Text.literal("UNK Client"));
        this.parent = parent;
        PhoneBridge.getJson("/elo/me", java.time.Duration.ofSeconds(20)).thenAccept(r -> net.minecraft.client.MinecraftClient.getInstance().execute(() -> {
            boolean was = isAdmin;
            isAdmin = PhoneBridge.bool(r, "admin");
            if (was != isAdmin && this.client != null && this.client.currentScreen == this && category == Category.TOOLS) {
                this.clearAndInit();
            }
        }));
    }

    public static void open(Category which) {
        category = which;
    }

    private static final int TAB_H = 24;
    private static final int FOOTER_H = 36;

    @Override
    protected void init() {
        // Laid out like vanilla's tabbed screens: tabs across the top, the options-list
        // background in the middle, and Done at the bottom.
        Category[] all = Category.values();
        int tabW = Math.min(110, (this.width - 20) / all.length);
        int tabsX = (this.width - tabW * all.length) / 2;
        for (int i = 0; i < all.length; i++) {
            Category c = all[i];
            this.addDrawableChild(new UnkButton(tabsX + i * tabW, 0, tabW, TAB_H, c.label, c == category ? UnkButton.Style.TAB_ACTIVE : UnkButton.Style.TAB, () -> {
                category = c;
                this.clearAndInit();
            }).icon(c.icon));
        }
        this.addDrawableChild(new UnkButton(this.width / 2 - 100, this.height - 28, 200, 20, ScreenTexts.DONE.getString(), UnkButton.Style.PLAIN, this::close));

        cw = Math.min(360, this.width - 20);
        cx = (this.width - cw) / 2;
        cy = TAB_H + 10;
        ch = this.height - FOOTER_H - 8 - cy;

        switch (category) {
            case FRIENDS -> {
                friends.setBounds(cx, cy, cw, ch);
                friends.init();
            }
            case PARTY -> {
                party.setBounds(cx, cy, cw, ch);
                party.init();
            }
            case MUSIC -> initMusic();
            case TOOLS -> initTools();
            case PRESETS -> initPresets();
            case MODS -> initMods();
        }
    }

    /* ---------- Tools ---------- */

    private void initTools() {
        Object[][] tools = {
            {"Brewing Tree", net.minecraft.item.Items.BREWING_STAND, "Every potion, step by step", (java.util.function.Supplier<Screen>) () -> new BrewingScreen(this)},
            {"Recipe Finder", net.minecraft.item.Items.CRAFTING_TABLE, "Search what to craft and how", (java.util.function.Supplier<Screen>) () -> new RecipeFinderScreen(this)},
            {"Stats History", net.minecraft.item.Items.CLOCK, "Your stats, day by day", (java.util.function.Supplier<Screen>) () -> new StatsHistoryScreen(this)},
            {"Screenshots", net.minecraft.item.Items.PAINTING, "Browse, copy and delete", (java.util.function.Supplier<Screen>) () -> new ScreenshotScreen(this)},
            {"Fight Stats", net.minecraft.item.Items.DIAMOND_SWORD, "Records, reviews and coach", (java.util.function.Supplier<Screen>) () -> new StatsScreen(this)},
            {"UNK Tier List", net.minecraft.item.Items.NETHERITE_INGOT, "Ranked Elo of every UNK player", (java.util.function.Supplier<Screen>) () -> new TierListScreen(this)},
        };
        if (isAdmin) {
            // Only shown to admin accounts (the ELO server checks every admin action again).
            tools = java.util.Arrays.copyOf(tools, tools.length + 1);
            tools[tools.length - 1] = new Object[] {"Admin Panel", net.minecraft.item.Items.COMMAND_BLOCK, "Bans, badges, Elo",
                (java.util.function.Supplier<Screen>) () -> new TierListScreen(this, true)};
        }
        int half = (cw - 6) / 2;
        for (int i = 0; i < tools.length; i++) {
            Object[] t = tools[i];
            @SuppressWarnings("unchecked")
            var open = (java.util.function.Supplier<Screen>) t[3];
            int x = cx + (i % 2) * (half + 6);
            int y = cy + 4 + (i / 2) * 44;
            this.addDrawableChild(new UnkButton(x, y, half, 24, (String) t[0], UnkButton.Style.PLAIN, () -> this.client.setScreen(open.get()))
                .icon(new net.minecraft.item.ItemStack((net.minecraft.item.Item) t[1])));
        }
    }

    private void renderTools(DrawContext ctx) {
        String[] subs = {"Every potion, step by step", "Search what to craft and how", "Your stats, day by day", "Browse, copy and delete", "Records, reviews and coach", "Ranked Elo of every UNK player", "Bans, badges, Elo"};
        int half = (cw - 6) / 2;
        for (int i = 0; i < subs.length - (isAdmin ? 0 : 1); i++) {
            int x = cx + (i % 2) * (half + 6);
            int y = cy + 4 + (i / 2) * 44 + 27;
            ctx.drawCenteredTextWithShadow(this.textRenderer, subs[i], x + half / 2, y, Ui.MUTED);
        }
    }

    /* ---------- Mods ---------- */

    private static final int MOD_ROW = 26;
    private int lastMouseX;
    private int lastMouseY;
    private static String modSearch = "";
    private static int modScroll;
    private boolean modsDirty;
    private TextFieldWidget modSearchField;

    private List<Mod> filteredMods() {
        String q = modSearch.toLowerCase(Locale.ROOT).trim();
        List<Mod> out = new ArrayList<>();
        for (Mod m : Mods.all()) {
            if (q.isEmpty() || m.name.toLowerCase(Locale.ROOT).contains(q) || m.description.toLowerCase(Locale.ROOT).contains(q)) {
                out.add(m);
            }
        }
        return out;
    }

    private int modRows() {
        return Math.max(1, (ch - 26) / MOD_ROW);
    }

    private void initMods() {
        modSearchField = new TextFieldWidget(this.textRenderer, cx + 1, cy + 1, cw - 112, 18, Text.literal("Search mods"));
        modSearchField.setPlaceholder(Text.literal("Search mods..."));
        modSearchField.setText(modSearch);
        // Typing filters right away: only the rows below are rebuilt, the search box stays as it is.
        modSearchField.setChangedListener(t -> {
            modSearch = t;
            modScroll = 0;
            rebuildModRows();
        });
        this.addDrawableChild(modSearchField);
        this.addDrawableChild(new UnkButton(cx + cw - 106, cy, 106, 20, "Edit HUD Layout", UnkButton.Style.PLAIN, () -> this.client.setScreen(new HudEditorScreen(this))));
        modRowWidgets.clear();
        rebuildModRows();
    }

    private final List<UnkButton> modRowWidgets = new ArrayList<>();

    private void rebuildModRows() {
        for (UnkButton b : modRowWidgets) {
            this.remove(b);
        }
        modRowWidgets.clear();
        List<Mod> list = filteredMods();
        modScroll = Math.max(0, Math.min(modScroll, list.size() - modRows()));
        int y = cy + 26;
        for (int i = modScroll; i < Math.min(list.size(), modScroll + modRows()); i++) {
            Mod m = list.get(i);
            modRowWidgets.add(this.addDrawableChild(new UnkButton(cx + cw - 112, y + 2, 46, 20, m.enabled ? "ON" : "OFF", m.enabled ? UnkButton.Style.GREEN : UnkButton.Style.RED, () -> {
                m.enabled = !m.enabled;
                m.onToggle();
                Mods.save();
                modsDirty = true;
            })));
            modRowWidgets.add(this.addDrawableChild(new UnkButton(cx + cw - 62, y + 2, 62, 20, "Settings", UnkButton.Style.PLAIN, () -> this.client.setScreen(new ModSettingsScreen(this, m)))));
            y += MOD_ROW;
        }
    }

    private void renderMods(DrawContext ctx) {
        if (modsDirty) {
            modsDirty = false;
            rebuildModRows();
        }
        List<Mod> list = filteredMods();
        int y = cy + 26;
        int textW = cw - 142;
        for (int i = modScroll; i < Math.min(list.size(), modScroll + modRows()); i++) {
            Mod m = list.get(i);
            boolean hover = Ui.inside(lastMouseX, lastMouseY, cx, y, cw, MOD_ROW - 2);
            if (hover) {
                ctx.fill(cx - 2, y, cx + cw + 2, y + MOD_ROW - 1, 0x22FFFFFF);
            }
            // The mod's picture; switched-off mods are drawn dimmed.
            Icons.item(ctx, Icons.mod(m.id), cx + 2, y + 4, hover);
            if (!m.enabled) {
                ctx.fill(cx + 2, y + 4, cx + 18, y + 20, 0x90000000);
            }
            ctx.drawTextWithShadow(this.textRenderer, Ui.fit(this.textRenderer, m.name, textW), cx + 24, y + 3, m.enabled ? Ui.TEXT : Ui.MUTED);
            ctx.drawTextWithShadow(this.textRenderer, Ui.fit(this.textRenderer, m.description, textW), cx + 24, y + 14, Ui.MUTED);
            y += MOD_ROW;
        }
        if (list.isEmpty()) {
            ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal("No mods match \"" + modSearch + "\""), cx + cw / 2, cy + 40, Ui.MUTED);
        } else if (list.size() > modRows()) {
            String more = (modScroll + 1) + "-" + Math.min(list.size(), modScroll + modRows()) + " of " + list.size() + "  (scroll for more)";
            ctx.drawTextWithShadow(this.textRenderer, more, cx + cw - this.textRenderer.getWidth(more), cy + ch - 9, Ui.DIM);
        }
    }

    /* ---------- Music ---------- */

    private static final int COVER = 64;
    private String musicSignature = "";

    private String musicSignature() {
        return Music.active() + "|" + Music.playing() + "|" + MusicSettings.lyrics() + "|" + MusicSettings.nowPlaying();
    }

    private void initMusic() {
        musicSignature = musicSignature();
        int ty = cy + COVER + 8;
        if (Music.active()) {
            int bx = cx + COVER + 10;
            this.addDrawableChild(new UnkButton(bx, cy + 44, 30, 18, "|<", UnkButton.Style.PLAIN, () -> Music.command("prev")));
            this.addDrawableChild(new UnkButton(bx + 34, cy + 44, 56, 18, Music.playing() ? "Pause" : "Play", UnkButton.Style.ACCENT, () -> Music.command("toggle")));
            this.addDrawableChild(new UnkButton(bx + 94, cy + 44, 30, 18, ">|", UnkButton.Style.PLAIN, () -> Music.command("next")));
        }
        // Lyrics style: four choices side by side.
        int ly = ty + 14;
        int bw = (cw - 12) / 4;
        for (MusicSettings.LyricsMode m : MusicSettings.LyricsMode.values()) {
            boolean on = MusicSettings.lyrics() == m;
            this.addDrawableChild(new UnkButton(cx + m.ordinal() * (bw + 4), ly, bw, 18, m.label, on ? UnkButton.Style.ACCENT : UnkButton.Style.PLAIN, () -> {
                MusicSettings.setLyrics(m);
                this.clearAndInit();
            }));
        }
        boolean np = MusicSettings.nowPlaying();
        int third = (cw - 8) / 3;
        this.addDrawableChild(new UnkButton(cx, ly + 40, third, 18, "Now Playing: " + (np ? "On" : "Off"), np ? UnkButton.Style.ACCENT : UnkButton.Style.PLAIN, () -> {
            MusicSettings.setNowPlaying(!np);
            this.clearAndInit();
        }));
        this.addDrawableChild(new UnkButton(cx + third + 4, ly + 40, third, 18, "Font: " + MusicSettings.font().label, UnkButton.Style.PLAIN, () -> {
            MusicSettings.setFont(MusicSettings.font().next());
            this.clearAndInit();
        }));
        this.addDrawableChild(new UnkButton(cx + (third + 4) * 2, ly + 40, third, 18, "Lyrics Color...", UnkButton.Style.PLAIN,
            () -> this.client.setScreen(new ColorPickerScreen(this, "Lyrics Color", MusicSettings.lyricsColor(), false, MusicSettings::setLyricsColor))));
    }

    private void renderMusic(DrawContext ctx) {
        if (!musicSignature().equals(musicSignature)) {
            this.clearAndInit();
            return;
        }
        var font = this.textRenderer;
        if (Music.active()) {
            if (!Music.drawCover(ctx, cx, cy, COVER)) {
                Ui.box(ctx, cx, cy, COVER, COVER, Ui.AVATAR);
                ctx.drawText(font, "♪", cx + COVER / 2 - 3, cy + COVER / 2 - 4, Ui.TEXT, true);
            }
            int tx = cx + COVER + 10;
            int tw = cw - COVER - 10;
            ctx.drawText(font, Ui.fit(font, Music.title(), tw), tx, cy + 2, Ui.TEXT, true);
            ctx.drawText(font, Ui.fit(font, Music.artist(), tw), tx, cy + 13, Ui.MUTED, true);
            ctx.drawText(font, Ui.fit(font, "in " + Music.app(), tw), tx, cy + 24, Ui.DIM, true);
            long dur = Music.durationMs();
            long pos = Music.positionMs();
            int barY = cy + 36;
            ctx.fill(tx, barY, tx + tw, barY + 2, 0x40FFFFFF);
            if (dur > 0) {
                ctx.fill(tx, barY, tx + (int) (tw * Math.min(1.0, (double) pos / dur)), barY + 2, Ui.ACCENT_SOFT);
                String times = Music.time(pos) + " / " + Music.time(dur);
                ctx.drawText(font, times, tx + tw - font.getWidth(times), cy + 49, Ui.MUTED, true);
            }
        } else {
            String msg = PhoneBridge.available()
                ? "Play something in the Spotify or Apple Music app."
                : "Start Minecraft from UNK Client to use music.";
            Ui.box(ctx, cx, cy, COVER, COVER, Ui.RAISE);
            ctx.drawText(font, "♪", cx + COVER / 2 - 3, cy + COVER / 2 - 4, Ui.MUTED, true);
            for (var line : font.wrapLines(net.minecraft.text.StringVisitable.plain(msg), cw - COVER - 14)) {
                ctx.drawText(font, line, cx + COVER + 10, cy + 8, Ui.MUTED, true);
            }
        }

        int ty = cy + COVER + 8;
        ctx.drawText(font, "LYRICS", cx, ty + 2, Ui.MUTED, true);
        String status = switch (Music.lyricsStatus()) {
            case "synced" -> "Synced lyrics found";
            case "loading" -> "Finding lyrics...";
            case "instrumental" -> "Instrumental";
            case "none" -> "No synced lyrics for this song";
            default -> "";
        };
        if (Music.active() && !status.isEmpty()) {
            ctx.drawText(font, status, cx + cw - font.getWidth(status), ty + 2, Ui.DIM, true);
        }
        String what = switch (MusicSettings.lyrics()) {
            case OFF -> "No lyrics.";
            case BOX -> "A lyrics panel on the right of your screen.";
            case SKY -> "Big lyrics up in the sky, drifting to stay in front of you.";
            case FOLLOW -> "Each line pops up wherever you're looking, letter by letter.";
        };
        ctx.drawText(font, Ui.fit(font, what, cw), cx, ty + 36, Ui.MUTED, true);

        int ky = ty + 80;
        ctx.drawText(font, "HOTKEYS", cx, ky, Ui.MUTED, true);
        String keys = "Play/Pause " + keyName(UnkClient.musicToggleKey()) + "   Next " + keyName(UnkClient.musicNextKey())
            + "   Previous " + keyName(UnkClient.musicPrevKey()) + "   Lyrics style " + keyName(UnkClient.lyricsKey());
        int lineY = ky + 12;
        for (var line : font.wrapLines(net.minecraft.text.StringVisitable.plain(keys), cw)) {
            ctx.drawText(font, line, cx, lineY, Ui.TEXT, true);
            lineY += 10;
        }
        ctx.drawText(font, "Change them in Options > Controls > Key Binds > UNK Client.", cx, lineY + 2, Ui.DIM, true);
    }

    private static String keyName(net.minecraft.client.option.KeyBinding key) {
        return key.isUnbound() ? "[not set]" : "[" + key.getBoundKeyLocalizedText().getString() + "]";
    }

    private void initPresets() {
        String active = ProfileManager.activeName();
        int y = cy + 16;
        for (Profile p : ProfileManager.profiles()) {
            if (y + 20 > cy + ch) {
                break;
            }
            boolean on = p.name.equalsIgnoreCase(active);
            this.addDrawableChild(new UnkButton(cx, y, cw - 58, 20, on ? p.name + "  (active)" : p.name, on ? UnkButton.Style.ACCENT : UnkButton.Style.PLAIN, () -> {
                ProfileManager.apply(p.name);
                this.clearAndInit();
            }));
            this.addDrawableChild(new UnkButton(cx + cw - 54, y, 54, 20, "Edit", UnkButton.Style.PLAIN, () -> this.client.setScreen(new PresetEditScreen(this, p))));
            y += 24;
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        switch (category) {
            case FRIENDS -> friends.render(ctx, mouseX, mouseY, delta);
            case PARTY -> party.render(ctx, mouseX, mouseY, delta);
            case MUSIC -> renderMusic(ctx);
            case TOOLS -> renderTools(ctx);
            case PRESETS -> {
                String toggle = "Toggle key: " + UnkClient.toggleKey().getBoundKeyLocalizedText().getString()
                    + "   Next preset: " + UnkClient.cycleKey().getBoundKeyLocalizedText().getString();
                ctx.drawText(this.textRenderer, Ui.fit(this.textRenderer, toggle, cw), cx, cy, Ui.MUTED, true);
            }
            case MODS -> renderMods(ctx);
        }
        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta); // vanilla blur / panorama
        Ui.listBackground(ctx, 0, TAB_H, this.width, this.height - TAB_H - FOOTER_H);
        Ui.headerLine(ctx, 0, TAB_H - 2, this.width);
        Ui.footerLine(ctx, 0, this.height - FOOTER_H, this.width);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) {
            return true;
        }
        return category == Category.FRIENDS && friends.mouseClicked(click.x(), click.y());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (category == Category.FRIENDS && friends.mouseScrolled(mouseX, mouseY, vertical)) {
            return true;
        }
        if (category == Category.MODS) {
            modScroll = Math.max(0, modScroll - (int) Math.signum(vertical));
            modsDirty = true;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (category == Category.FRIENDS && friends.keyPressed(input)) {
            return true;
        }
        if (category == Category.PARTY && party.keyPressed(input)) {
            return true;
        }
        boolean typingSearch = category == Category.MODS && modSearchField != null && modSearchField.isFocused();
        if (UnkClient.menuKey().matchesKey(input) && !friends.typing() && !typingSearch && !(category == Category.PARTY && party.typing())) {
            this.close();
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
        this.client.setScreen(this.parent);
    }

    /* FriendsPanel.Host */

    @Override
    public void add(ClickableWidget widget) {
        this.addDrawableChild(widget);
    }

    @Override
    public void rebuild() {
        this.clearAndInit();
    }

    @Override
    public void focus(Element element) {
        this.setFocused(element);
    }

    @Override
    public TextRenderer font() {
        return this.textRenderer;
    }
}
