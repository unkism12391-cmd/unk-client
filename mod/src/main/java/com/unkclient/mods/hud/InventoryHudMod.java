package com.unkclient.mods.hud;

import com.unkclient.mods.HudMod;
import com.unkclient.mods.Option;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

/** Your whole inventory on the HUD, so you can see it without opening it. */
public class InventoryHudMod extends HudMod {
    private final Option.Bool hotbar = add(new Option.Bool("hotbar", "Include Hotbar Row", false));
    private final Option.Bool slots = add(new Option.Bool("slots", "Slot Squares", true));

    public InventoryHudMod() {
        super("inventory_hud", "Inventory HUD", "Shows your full inventory on screen while you play.", 0.33, 0.70, false);
    }

    private int rows() {
        return hotbar.value ? 4 : 3;
    }

    @Override
    public int width() {
        return 9 * 18 + 2;
    }

    @Override
    public int height() {
        return rows() * 18 + 2;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview) {
        if (background.value) {
            ctx.fill(0, 0, width(), height(), backgroundColor.value);
        }
        var p = mc().player;
        if (p == null) {
            return;
        }
        var inv = p.getInventory();
        for (int row = 0; row < rows(); row++) {
            for (int col = 0; col < 9; col++) {
                // Rows 1-3 of the inventory are slots 9-35; the hotbar is 0-8 and goes last.
                int slot = row < 3 ? 9 + row * 9 + col : col;
                int x = 1 + col * 18;
                int y = 1 + row * 18;
                if (slots.value) {
                    ctx.fill(x, y, x + 17, y + 17, 0x40000000);
                    ctx.fill(x, y, x + 17, y + 1, 0x30000000);
                }
                ItemStack st = inv.getStack(slot);
                if (!st.isEmpty()) {
                    ctx.drawItem(st, x, y);
                    ctx.drawStackOverlay(font(), st, x, y);
                }
            }
        }
    }
}
