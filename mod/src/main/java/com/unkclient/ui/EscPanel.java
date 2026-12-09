package com.unkclient.ui;

import com.unkclient.phone.PhoneBridge;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/**
 * UNK's additions to the pause menu (Esc), balanced on both sides of vanilla's buttons:
 * left: Social (with how many friends are online);
 * right: your skin in 3D, looking at your mouse, with Cosmetics and Skin under it.
 * Vanilla's own buttons in the middle are untouched.
 */
public final class EscPanel {
    private static final int BTN_W = 96;

    private EscPanel() {
    }

    private static int friendsOnline() {
        int n = 0;
        for (var e : PhoneBridge.arr(PhoneBridge.state(), "friends")) {
            if (e.isJsonObject() && PhoneBridge.bool(e.getAsJsonObject(), "online")) {
                n++;
            }
        }
        return n;
    }

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof GameMenuScreen menu) || !menu.shouldShowMenu()) {
                return;
            }
            var buttons = Screens.getButtons(screen);
            // Left side, level with the middle of vanilla's buttons.
            int lx = Math.max(6, w / 2 - 102 - 16 - BTN_W);
            int midY = h / 2 - 22;
            int online = friendsOnline();
            String social = PhoneBridge.connected() && online > 0 ? "Social (" + online + " online)" : "Social";
            buttons.add(new UnkButton(lx, midY + 12, BTN_W, 20, social, UnkButton.Style.PLAIN, () -> {
                UnkMenuScreen.open(UnkMenuScreen.Category.FRIENDS);
                client.setScreen(new UnkMenuScreen(screen));
            }).icon(new net.minecraft.item.ItemStack(net.minecraft.item.Items.PLAYER_HEAD)));

            // Right side: your skin above Cosmetics and Skin.
            int rx = Math.min(w - BTN_W - 6, w / 2 + 102 + 16);
            int btnY = h / 2 + 24;
            buttons.add(new UnkButton(rx, btnY, BTN_W, 20, "Cosmetics", UnkButton.Style.PLAIN, () -> client.setScreen(new CosmeticsScreen(screen)))
                .icon(new net.minecraft.item.ItemStack(net.minecraft.item.Items.LEATHER_HELMET)));
            buttons.add(new UnkButton(rx, btnY + 24, BTN_W, 20, "Skin", UnkButton.Style.PLAIN, () -> client.setScreen(new SkinScreen(screen)))
                .icon(new net.minecraft.item.ItemStack(net.minecraft.item.Items.ARMOR_STAND)));

            ScreenEvents.afterRender(screen).register((s, ctx, mouseX, mouseY, delta) -> {
                MinecraftClient c = MinecraftClient.getInstance();
                if (c.player == null) {
                    return;
                }
                int top = Math.max(24, btnY - 120);
                int boxH = btnY - 6 - top;
                // A soft dark backing so the model stands out against the world.
                ctx.fill(rx, top, rx + BTN_W, btnY - 4, 0x50000000);
                ctx.drawStrokedRectangle(rx, top, BTN_W, btnY - 4 - top, 0x40FFFFFF);
                int size = Math.max(20, boxH / 2 - 4);
                InventoryScreen.drawEntity(ctx, rx, top + 2, rx + BTN_W, btnY - 8, size, 0.0625f, mouseX, mouseY, c.player);
                ctx.drawCenteredTextWithShadow(c.textRenderer, c.player.getName(), rx + BTN_W / 2, top - 11, 0xFFFFFFFF);
            });
        });
    }
}
