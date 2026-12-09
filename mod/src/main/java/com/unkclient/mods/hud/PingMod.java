package com.unkclient.mods.hud;

import com.unkclient.mods.HudMod;
import com.unkclient.mods.Option;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;

public class PingMod extends HudMod {
    private final Option.Bool colored = add(new Option.Bool("colored", "Color by ping", true));

    public PingMod() {
        super("ping", "Ping Counter", "Shows your ping to the server (from the player list). Singleplayer shows 0.", 0.005, 0.38, false);
    }

    private int ping() {
        var handler = mc().getNetworkHandler();
        if (handler == null || mc().player == null) {
            return 0;
        }
        PlayerListEntry entry = handler.getPlayerListEntry(mc().player.getUuid());
        return entry == null ? 0 : entry.getLatency();
    }

    private String text() {
        return ping() + " ms";
    }

    @Override
    public int width() {
        return textBoxWidth(text());
    }

    @Override
    public int height() {
        return 16;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview) {
        int w = width();
        if (background.value) {
            ctx.fill(0, 0, w, 16, backgroundColor.value);
        }
        int p = ping();
        int color = !colored.value ? textColor.value : p < 60 ? 0xFF55FF55 : p < 120 ? 0xFFFFFF55 : p < 200 ? 0xFFFFAA00 : 0xFFFF5555;
        String t = text();
        ctx.drawText(font(), t, (w - font().getWidth(t)) / 2, 4, color, shadow.value);
    }
}
