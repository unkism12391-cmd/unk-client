package com.unkclient.mods.hud;

import com.unkclient.mods.HudMod;
import com.unkclient.mods.Option;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/** Your attack cooldown, plus any items on cooldown (pearls, shields, chorus fruit, wind charges...). */
public class CooldownMod extends HudMod {
    private static final Item[] WATCHED = {
        Items.ENDER_PEARL, Items.SHIELD, Items.CHORUS_FRUIT, Items.WIND_CHARGE, Items.GOAT_HORN, Items.MACE,
    };

    private final Option.Bool attack = add(new Option.Bool("attack", "Attack Cooldown", true));
    private final Option.Bool items = add(new Option.Bool("items", "Item Cooldowns", true));
    private final Option.Color barColor = add(new Option.Color("bar_color", "Bar Color", 0xFF55FF55, false));
    private final Option.Bool hideWhenReady = add(new Option.Bool("hide_ready", "Hide When Ready", true));

    public CooldownMod() {
        super("cooldown", "Cooldowns", "Shows your attack cooldown as a bar, and items on cooldown like ender pearls or a disabled shield.", 0.45, 0.66, false);
    }

    private record Row(ItemStack icon, float progress, String label) {
    }

    private List<Row> rows(boolean preview) {
        List<Row> out = new ArrayList<>();
        var p = mc().player;
        if (p == null) {
            return out;
        }
        if (attack.value) {
            float a = p.getAttackCooldownProgress(0f);
            if (a < 1f || !hideWhenReady.value || preview) {
                out.add(new Row(p.getMainHandStack().isEmpty() ? new ItemStack(Items.IRON_SWORD) : p.getMainHandStack(), preview && a >= 1f ? 0.6f : a, "Attack"));
            }
        }
        if (items.value) {
            var cd = p.getItemCooldownManager();
            for (Item item : WATCHED) {
                ItemStack st = new ItemStack(item);
                if (cd.isCoolingDown(st)) {
                    out.add(new Row(st, 1f - cd.getCooldownProgress(st, 0f), ""));
                }
            }
            if (preview && out.size() < 2) {
                out.add(new Row(new ItemStack(Items.ENDER_PEARL), 0.3f, ""));
            }
        }
        return out;
    }

    @Override
    public boolean visible() {
        return !rows(false).isEmpty();
    }

    @Override
    public int width() {
        return 80;
    }

    @Override
    public int height() {
        return Math.max(1, rows(true).size()) * 18;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview) {
        List<Row> list = rows(preview);
        if (background.value) {
            ctx.fill(0, 0, width(), height(), backgroundColor.value);
        }
        int y = 1;
        for (Row r : list) {
            ctx.drawItem(r.icon(), 1, y);
            int bx = 20;
            int bw = width() - 24;
            ctx.fill(bx, y + 6, bx + bw, y + 10, 0x80000000);
            ctx.fill(bx, y + 6, bx + Math.round(bw * Math.max(0f, Math.min(1f, r.progress()))), y + 10, barColor.value | 0xFF000000);
            y += 18;
        }
    }
}
