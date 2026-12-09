package com.unkclient.mods.hud;

import com.unkclient.mods.HudMod;
import com.unkclient.mods.Option;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/** Counts the items you pick (across your whole inventory) and shows each with its number above it. */
public class ItemCounterMod extends HudMod {
    public final Option.Items items = add(new Option.Items("items", "Items to Count",
        "minecraft:golden_apple", "minecraft:ender_pearl", "minecraft:totem_of_undying"));
    private final Option.Choice orientation = add(new Option.Choice("orientation", "Layout", 0, "Horizontal", "Vertical"));
    private final Option.Bool hideZero = add(new Option.Bool("hide_zero", "Hide Items You Have None Of", false));

    public ItemCounterMod() {
        super("item_counter", "Item Counter", "Counts items in your inventory, like gapples or pearls. Pick which items in its settings.", 0.45, 0.78, false);
        background.value = false;
    }

    private record Entry(ItemStack icon, int count) {
    }

    private List<Entry> entries(boolean preview) {
        List<Entry> out = new ArrayList<>();
        var p = mc().player;
        for (String id : items.value) {
            Identifier ident = Identifier.tryParse(id);
            if (ident == null || !Registries.ITEM.containsId(ident)) {
                continue;
            }
            Item item = Registries.ITEM.get(ident);
            int count = 0;
            if (p != null) {
                var inv = p.getInventory();
                for (int i = 0; i < inv.size(); i++) {
                    ItemStack st = inv.getStack(i);
                    if (st.isOf(item)) {
                        count += st.getCount();
                    }
                }
            }
            if (count == 0 && hideZero.value && !preview) {
                continue;
            }
            out.add(new Entry(new ItemStack(item), preview && count == 0 ? 16 : count));
        }
        return out;
    }

    @Override
    public boolean visible() {
        return !entries(false).isEmpty();
    }

    @Override
    public int width() {
        int n = Math.max(1, entries(true).size());
        return orientation.value == 0 ? n * 22 - 2 : 20;
    }

    @Override
    public int height() {
        int n = Math.max(1, entries(true).size());
        return orientation.value == 0 ? 28 : n * 28 - 2;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview) {
        List<Entry> list = entries(preview);
        if (background.value) {
            ctx.fill(-2, -2, width() + 2, height() + 2, backgroundColor.value);
        }
        for (int i = 0; i < list.size(); i++) {
            Entry e = list.get(i);
            int x = orientation.value == 0 ? i * 22 : 0;
            int y = orientation.value == 0 ? 0 : i * 28;
            String n = String.valueOf(e.count());
            // The number sits above the item.
            ctx.drawText(font(), n, x + 9 - font().getWidth(n) / 2, y, e.count() == 0 ? 0xFFFF5555 : textColor.value, shadow.value);
            ctx.drawItem(e.icon(), x + 1, y + 10);
        }
    }
}
