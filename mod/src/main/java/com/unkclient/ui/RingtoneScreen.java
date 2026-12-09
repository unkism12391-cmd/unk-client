package com.unkclient.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.unkclient.phone.PhoneBridge;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** Pick your ringtone: four built in, plus any sound file you put in the ringtones folder. Play to hear it first. */
public class RingtoneScreen extends Screen {
    private final Screen parent;
    private final List<String> builtIn = new ArrayList<>();
    private final List<String> custom = new ArrayList<>();
    private String current = "Classic";
    private int volume = 80;
    private boolean loaded;
    private int page;

    public RingtoneScreen(Screen parent) {
        super(Text.literal("Ringtone"));
        this.parent = parent;
        load();
    }

    private void load() {
        builtIn.clear();
        custom.clear();
        byte[] raw = PhoneBridge.get("/ringtones");
        loaded = raw != null;
        if (raw == null) {
            return;
        }
        try {
            JsonObject o = JsonParser.parseString(new String(raw, StandardCharsets.UTF_8)).getAsJsonObject();
            for (JsonElement e : PhoneBridge.arr(o, "builtIn")) {
                builtIn.add(e.getAsString());
            }
            for (JsonElement e : PhoneBridge.arr(o, "custom")) {
                custom.add(e.getAsString());
            }
            current = PhoneBridge.str(o, "name");
            volume = (int) PhoneBridge.num(o, "volume");
        } catch (RuntimeException e) {
            loaded = false;
        }
    }

    private void choose(String name) {
        current = name;
        JsonObject a = new JsonObject();
        a.addProperty("type", "setRingtone");
        a.addProperty("name", name);
        PhoneBridge.action(a);
        preview(name);
        this.clearAndInit();
    }

    private void preview(String name) {
        JsonObject a = new JsonObject();
        a.addProperty("type", "previewRingtone");
        a.addProperty("name", name);
        PhoneBridge.action(a);
    }

    @Override
    protected void init() {
        int w = Math.min(300, this.width - 20);
        int x = (this.width - w) / 2;
        int y = 40;
        List<String> all = new ArrayList<>(builtIn);
        all.addAll(custom);
        int perPage = Math.max(1, (this.height - 40 - 110) / 22);
        int pages = Math.max(1, (all.size() + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);
        for (int i = page * perPage; i < Math.min(all.size(), (page + 1) * perPage); i++) {
            String name = all.get(i);
            boolean on = name.equals(current);
            String label = (on ? "> " : "") + (custom.contains(name) ? name : name + "  (built in)");
            this.addDrawableChild(new UnkButton(x, y, w - 50, 20, label, on ? UnkButton.Style.ACCENT : UnkButton.Style.PLAIN, () -> choose(name)));
            this.addDrawableChild(new UnkButton(x + w - 46, y, 46, 20, "Play", UnkButton.Style.GREEN, () -> preview(name)));
            y += 22;
        }
        if (pages > 1) {
            this.addDrawableChild(new UnkButton(x, y, w / 2 - 2, 18, "< Previous", UnkButton.Style.PLAIN, () -> {
                page = Math.max(0, page - 1);
                this.clearAndInit();
            }));
            this.addDrawableChild(new UnkButton(x + w / 2 + 2, y, w / 2 - 2, 18, "Next >", UnkButton.Style.PLAIN, () -> {
                page++;
                this.clearAndInit();
            }));
        }
        int by = this.height - 78;
        this.addDrawableChild(new IntSlider(x, by, w, 20, 0, 100, 5, volume, v -> "Ring Volume: " + v + "%", v -> {
            volume = v;
            JsonObject a = new JsonObject();
            a.addProperty("type", "setRingtone");
            a.addProperty("volume", v);
            PhoneBridge.action(a);
        }));
        this.addDrawableChild(new UnkButton(x, by + 24, w / 2 - 2, 20, "Open Ringtones Folder", UnkButton.Style.PLAIN, () -> PhoneBridge.action("openRingtones")));
        this.addDrawableChild(new UnkButton(x + w / 2 + 2, by + 24, w / 2 - 2, 20, "Refresh List", UnkButton.Style.PLAIN, () -> {
            load();
            this.clearAndInit();
        }));
        this.addDrawableChild(new UnkButton(this.width / 2 - 100, this.height - 27, 200, 20, ScreenTexts.DONE.getString(), UnkButton.Style.PLAIN, this::close));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawItem(new net.minecraft.item.ItemStack(net.minecraft.item.Items.BELL), this.width / 2 - 40, 6);
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 10, 0xFFFFFFFF);
        String hint = loaded
            ? "Add your own: put .mp3, .ogg, .wav or .m4a files (up to 5 MB) in the ringtones folder, then Refresh."
            : "Start Minecraft from UNK Client to change your ringtone.";
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal(Ui.fit(this.textRenderer, hint, this.width - 20)), this.width / 2, 24, Ui.MUTED);
    }

    @Override
    public void close() {
        this.client.setScreen(parent);
    }
}
