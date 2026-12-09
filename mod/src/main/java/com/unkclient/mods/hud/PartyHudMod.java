package com.unkclient.mods.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.unkclient.mods.HudMod;
import com.unkclient.mods.Option;
import com.unkclient.phone.PhoneBridge;
import com.unkclient.ui.Icons;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * Your party on screen: each member's face, name, and how far away they are with an arrow
 * pointing at them (when they're on your server and in your dimension). Also sends your own
 * position to the party every 2 seconds while you're in one.
 */
public class PartyHudMod extends HudMod {
    public static PartyHudMod INSTANCE;
    private static final int ROW = 18;
    private static long lastSent;

    private final Option.Bool arrows = add(new Option.Bool("arrows", "Direction Arrows", true));
    private final Option.Bool share = add(new Option.Bool("share", "Share My Position With Party", true));

    public PartyHudMod() {
        super("party_hud", "Party HUD", "Shows your party members, how far away they are and which way to go. Make a party in Right Shift > Party & Groups.",
            0.005, 0.55, true);
        INSTANCE = this;
    }

    private static List<JsonObject> others() {
        List<JsonObject> out = new ArrayList<>();
        JsonObject party = PhoneBridge.obj(PhoneBridge.state(), "party");
        JsonObject me = PhoneBridge.obj(PhoneBridge.state(), "me");
        String mine = PhoneBridge.str(me, "uuid");
        for (JsonElement e : PhoneBridge.arr(party, "members")) {
            if (e.isJsonObject() && !mine.equals(PhoneBridge.str(e.getAsJsonObject(), "uuid"))) {
                out.add(e.getAsJsonObject());
            }
        }
        return out;
    }

    /** Every tick: send where you are to the party (every 2 s). */
    public void tick() {
        MinecraftClient c = MinecraftClient.getInstance();
        long now = System.currentTimeMillis();
        if (!enabled || !share.value || c.player == null || c.world == null || now - lastSent < 2000
            || PhoneBridge.obj(PhoneBridge.state(), "party") == null) {
            return;
        }
        lastSent = now;
        var entry = c.getCurrentServerEntry();
        JsonObject a = new JsonObject();
        a.addProperty("type", "partyPos");
        a.addProperty("server", c.isInSingleplayer() ? "Singleplayer" : entry != null ? entry.address : "");
        a.addProperty("dim", c.world.getRegistryKey().getValue().toString());
        a.addProperty("x", Math.round(c.player.getX()));
        a.addProperty("y", Math.round(c.player.getY()));
        a.addProperty("z", Math.round(c.player.getZ()));
        PhoneBridge.action(a);
    }

    @Override
    public boolean visible() {
        return !others().isEmpty();
    }

    @Override
    public int width() {
        return 130;
    }

    @Override
    public int height() {
        return Math.max(1, others().size()) * ROW + 4;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview) {
        List<JsonObject> list = others();
        var font = font();
        if (background.value) {
            ctx.fill(0, 0, width(), height(), backgroundColor.value);
        }
        if (list.isEmpty()) {
            ctx.drawText(font, "Party: (no one yet)", 4, 6, textColor.value, shadow.value);
            return;
        }
        MinecraftClient c = MinecraftClient.getInstance();
        int y = 2;
        for (JsonObject m : list) {
            String uuid = PhoneBridge.str(m, "uuid");
            if (!Icons.head(ctx, uuid, 3, y + 1, 14)) {
                ctx.fill(3, y + 1, 17, y + 15, 0xFF6B21A8);
            }
            ctx.drawText(font, com.unkclient.ui.Ui.fit(font, PhoneBridge.str(m, "name"), 90), 21, y + 1, textColor.value, shadow.value);
            String where = com.unkclient.ui.PartyPanel.whereShort(m, c);
            ctx.drawText(font, where, 21, y + 9, PhoneBridge.bool(m, "fresh") ? 0xFF8FE88F : 0xFF808080, shadow.value);
            if (arrows.value && c.player != null && m.has("x") && where.endsWith("m")) {
                double dx = m.get("x").getAsDouble() - c.player.getX();
                double dz = m.get("z").getAsDouble() - c.player.getZ();
                double angle = Math.toDegrees(Math.atan2(-dx, dz)) - c.player.getYaw();
                String[] dirs = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
                int idx = (int) Math.round(((angle % 360 + 360) % 360) / 45.0) % 8;
                ctx.drawText(font, dirs[idx], width() - 12, y + 4, 0xFFFFFF55, shadow.value);
            }
            y += ROW;
        }
    }
}
