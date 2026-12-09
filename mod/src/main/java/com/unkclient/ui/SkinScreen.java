package com.unkclient.ui;

import com.unkclient.phone.PhoneBridge;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** Your skin in 3D (follows the mouse), and a button to change it in the launcher's wardrobe. */
public class SkinScreen extends Screen {
    private final Screen parent;

    public SkinScreen(Screen parent) {
        super(Text.literal("Skin"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ButtonWidget change = ButtonWidget.builder(Text.literal("Change Skin or Cape..."), b -> {
            PhoneBridge.action("openLauncher", "page", "wardrobe");
        }).dimensions(this.width / 2 - 100, this.height - 51, 200, 20).build();
        change.active = PhoneBridge.available();
        this.addDrawableChild(change);
        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> this.close()).dimensions(this.width / 2 - 100, this.height - 27, 200, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFFFF);
        if (this.client.player != null) {
            int size = Math.max(30, (this.height - 110) / 2);
            int cx = this.width / 2;
            InventoryScreen.drawEntity(ctx, cx - 80, 30, cx + 80, this.height - 60, size, 0.0625f, mouseX, mouseY, this.client.player);
            ctx.drawCenteredTextWithShadow(this.textRenderer, this.client.player.getName(), cx, this.height - 64, 0xFFFFFFFF);
        }
        if (!PhoneBridge.available()) {
            ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Start Minecraft from UNK Client to change your skin here."), this.width / 2, this.height - 74, 0xFFA0A0A0);
        }
    }

    @Override
    public void close() {
        this.client.setScreen(parent);
    }
}
