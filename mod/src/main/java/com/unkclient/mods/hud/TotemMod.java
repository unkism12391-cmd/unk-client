package com.unkclient.mods.hud;

import com.unkclient.mods.HudMod;
import com.unkclient.mods.Option;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/** Your totems (and whether one is in your offhand), plus who popped a totem and how many times. */
public class TotemMod extends HudMod {
    public static TotemMod INSTANCE;
    private static final long SHOW_POP_MS = 8000;

    private final Option.Bool pops = add(new Option.Bool("pops", "Show Others' Pops", true));
    public final Option.Bool nametags = add(new Option.Bool("nametags", "Pop Count on Nametags", true));
    private final Option.Bool hideWhenNone = add(new Option.Bool("hide_none", "Hide If You Have No Totems", false));

    private final Map<UUID, Integer> popCount = new HashMap<>();
    private final List<Object[]> recent = new ArrayList<>(); // {name, count, time}

    public TotemMod() {
        super("totem_status", "Totem Status", "How many totems you have and if one is in your offhand. Also counts every time a player pops a totem.", 0.005, 0.20, false);
        INSTANCE = this;
    }

    /** Someone used a totem (seen by everyone nearby). */
    public void onPop(Entity e) {
        if (!(e instanceof PlayerEntity p)) {
            return;
        }
        int n = popCount.merge(p.getUuid(), 1, Integer::sum);
        if (p != mc().player) {
            recent.removeIf(r -> r[0].equals(p.getName().getString()));
            recent.add(0, new Object[] {p.getName().getString(), n, System.currentTimeMillis()});
            if (recent.size() > 4) {
                recent.remove(recent.size() - 1);
            }
        }
    }

    public int pops(UUID id) {
        return popCount.getOrDefault(id, 0);
    }

    private int totems() {
        var p = mc().player;
        if (p == null) {
            return 0;
        }
        int n = 0;
        var inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) {
                n += inv.getStack(i).getCount();
            }
        }
        return n;
    }

    private boolean offhand() {
        return mc().player != null && mc().player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
    }

    private List<Object[]> shownPops() {
        long now = System.currentTimeMillis();
        recent.removeIf(r -> now - (long) r[2] > SHOW_POP_MS);
        return pops.value ? recent : List.of();
    }

    @Override
    public boolean visible() {
        return !(hideWhenNone.value && totems() == 0 && shownPops().isEmpty());
    }

    @Override
    public int width() {
        return 110;
    }

    @Override
    public int height() {
        return 20 + shownPops().size() * 10;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview) {
        if (background.value) {
            ctx.fill(0, 0, width(), height(), backgroundColor.value);
        }
        ctx.drawItem(new ItemStack(Items.TOTEM_OF_UNDYING), 2, 2);
        int n = totems();
        ctx.drawText(font(), "x" + n, 20, 6, n == 0 ? 0xFFFF5555 : textColor.value, shadow.value);
        boolean ready = offhand();
        String status = ready ? "Offhand: ready" : "Offhand: empty!";
        ctx.drawText(font(), status, 42, 6, ready ? 0xFF55FF55 : 0xFFFF5555, shadow.value);
        int y = 20;
        for (Object[] r : shownPops()) {
            ctx.drawText(font(), r[0] + " popped (" + r[1] + ")", 4, y, 0xFFFFAA00, shadow.value);
            y += 10;
        }
    }
}
