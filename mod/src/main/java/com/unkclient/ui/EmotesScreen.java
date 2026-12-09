package com.unkclient.ui;

import com.unkclient.UnkClient;
import com.unkclient.content.Content;
import com.unkclient.content.Emotes;
import com.unkclient.social.CosmeticSettings;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** Emotes: set the 5 wheel slots, play any emote, and pick the camera. Opened from Cosmetics. */
public class EmotesScreen extends Screen {
    private final Screen parent;

    public EmotesScreen(Screen parent) {
        super(Text.literal("Emotes"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        var ids = Content.emoteIds();
        int x = this.width / 2 + 10;
        int w = Math.min(200, this.width / 2 - 20);
        int y = 50;
        // The 5 wheel slots: click to cycle through every emote (and Empty).
        for (int i = 0; i < 5; i++) {
            int slot = i;
            String cur = CosmeticSettings.wheel(i);
            String label = "Slot " + (i + 1) + ": " + (cur.isEmpty() ? "Empty" : Content.name(Content.emote(cur)));
            this.addDrawableChild(new UnkButton(x, y, w, 18, label, UnkButton.Style.PLAIN, () -> {
                int at = ids.indexOf(CosmeticSettings.wheel(slot));
                CosmeticSettings.setWheel(slot, at + 1 >= ids.size() ? "" : ids.get(at + 1));
                this.clearAndInit();
            }));
            y += 20;
        }
        y += 14;
        // Every emote with a Play button, two per row.
        int half = (w - 4) / 2;
        int col = 0;
        for (String id : ids) {
            if (y + 18 > this.height - 58) {
                break;
            }
            this.addDrawableChild(new UnkButton(x + col * (half + 4), y, half, 18, Content.name(Content.emote(id)), UnkButton.Style.ACCENT, () -> {
                this.client.setScreen(null);
                Emotes.thirdPerson = CosmeticSettings.emoteThirdPerson();
                Emotes.play(id);
            }));
            if (++col == 2) {
                col = 0;
                y += 20;
            }
        }
        boolean tp = CosmeticSettings.emoteThirdPerson();
        this.addDrawableChild(new UnkButton(x, this.height - 52, w, 20, "Camera: " + (tp ? "See yourself" : "Stay as is"), UnkButton.Style.PLAIN, () -> {
            CosmeticSettings.setEmoteThirdPerson(!tp);
            this.clearAndInit();
        }));
        this.addDrawableChild(new UnkButton(this.width / 2 - 100, this.height - 27, 200, 20, ScreenTexts.DONE.getString(), UnkButton.Style.PLAIN, this::close));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFFFF);
        var key = UnkClient.emoteKey();
        String k = key == null || key.isUnbound() ? "[not set]" : key.getBoundKeyLocalizedText().getString();
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Hold " + k + ", point at an emote, let go. Other UNK players see your emotes."), this.width / 2, 26, 0xFFA0A0A0);
        int x = this.width / 2 + 10;
        ctx.drawTextWithShadow(this.textRenderer, "EMOTE WHEEL (click a slot to change it)", x, 40, Ui.MUTED);
        ctx.drawTextWithShadow(this.textRenderer, "PLAY NOW", x, 50 + 5 * 20 + 4, Ui.MUTED);
        if (this.client.player != null) {
            int cx = this.width / 2 - 80;
            InventoryScreen.drawEntity(ctx, cx - 60, 44, cx + 60, this.height - 40, Math.max(30, (this.height - 90) / 2 - 10), 0.0625f, mouseX, mouseY, this.client.player);
        }
    }

    @Override
    public void close() {
        this.client.setScreen(parent);
    }
}
