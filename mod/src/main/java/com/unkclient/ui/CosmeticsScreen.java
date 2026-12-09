package com.unkclient.ui;

import com.unkclient.content.Content;
import com.unkclient.social.CosmeticSettings;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** Pick what you wear: one cosmetic each for head, back and aura, plus the UNK badge. UNK players see it on you. */
public class CosmeticsScreen extends Screen {
    private static final String[][] SLOTS = {{"head", "Head"}, {"back", "Back"}, {"aura", "Aura"}};

    private final Screen parent;

    public CosmeticsScreen(Screen parent) {
        super(Text.literal("Cosmetics"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int x = this.width / 2 + 10;
        int y = 50;
        for (String[] s : SLOTS) {
            String slot = s[0];
            String cur = CosmeticSettings.slot(slot);
            String label = s[1] + ": " + (cur.isEmpty() ? "None" : Content.name(Content.cosmetic(cur)));
            this.addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> {
                List<String> ids = Content.cosmeticIds(slot);
                int at = ids.indexOf(CosmeticSettings.slot(slot));
                CosmeticSettings.setSlot(slot, at + 1 >= ids.size() ? "" : ids.get(at + 1));
                this.clearAndInit();
            }).dimensions(x, y, 160, 20).build());
            y += 24;
        }
        this.addDrawableChild(ButtonWidget.builder(Text.literal("UNK Badge: " + (CosmeticSettings.badge() ? "ON" : "OFF")), b -> {
            CosmeticSettings.setBadge(!CosmeticSettings.badge());
            this.clearAndInit();
        }).dimensions(x, y, 160, 20).build());
        this.addDrawableChild(new UnkButton(x, y + 30, 160, 20, "Emotes & Wheel...", UnkButton.Style.ACCENT, () -> this.client.setScreen(new EmotesScreen(this)))
            .icon(new net.minecraft.item.ItemStack(net.minecraft.item.Items.FIREWORK_ROCKET)));
        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> this.close()).dimensions(this.width / 2 - 100, this.height - 27, 200, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Click a slot to cycle through what's available. Other UNK players see these on you."), this.width / 2, 26, 0xFFA0A0A0);
        if (this.client.player != null) {
            int cx = this.width / 2 - 80;
            InventoryScreen.drawEntity(ctx, cx - 60, 44, cx + 60, this.height - 40, Math.max(30, (this.height - 90) / 2 - 10), 0.0625f, mouseX, mouseY, this.client.player);
        }
        ctx.drawTextWithShadow(this.textRenderer, Text.literal("Tip: press F5 in game to see your cosmetics on you."), this.width / 2 + 10, 50 + 4 * 24 + 32 + 6, 0xFF707070);
    }

    @Override
    public void close() {
        this.client.setScreen(parent);
    }
}
