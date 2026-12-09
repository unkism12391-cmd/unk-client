package com.unkclient.ui;

import com.google.gson.JsonObject;
import com.unkclient.UnkClient;
import com.unkclient.phone.PhoneBridge;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

import static com.unkclient.phone.PhoneBridge.bool;
import static com.unkclient.phone.PhoneBridge.num;
import static com.unkclient.phone.PhoneBridge.obj;
import static com.unkclient.phone.PhoneBridge.str;

/** While you play: who's calling, the call timer, and new messages or friend requests. */
public final class PhoneHud {
    private static final long NOTICE_MS = 5000;

    private static long lastToastAt;
    private static String notice = "";
    private static long noticeUntil;

    private static long ringStart;

    private PhoneHud() {
    }

    /** A phone that slides up from the bottom-right corner while someone calls you. */
    private static void drawPopupPhone(DrawContext ctx, TextRenderer font, JsonObject call, String key) {
        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();
        int pw = 96;
        int ph = 150;
        float t = Math.min(1f, (System.currentTimeMillis() - ringStart) / 350f);
        float ease = 1 - (1 - t) * (1 - t) * (1 - t);
        // A little wiggle, like a phone buzzing.
        int buzz = (System.currentTimeMillis() / 60) % 20 < 6 ? (int) ((System.currentTimeMillis() / 30) % 3) - 1 : 0;
        int px = sw - pw - 10 + buzz;
        int py = sh - (int) ((ph - 20) * ease);
        // Body: dark rounded-looking frame with a screen inside.
        ctx.fill(px - 2, py - 2, px + pw + 2, py + ph, 0xFF0B0B0F);
        ctx.fill(px, py, px + pw, py + ph, 0xFF1A1426);
        ctx.fill(px + pw / 2 - 12, py + 3, px + pw / 2 + 12, py + 6, 0xFF0B0B0F);
        String name = str(call, "name");
        String uuid = str(call, "uuid");
        int head = 32;
        int hx = px + (pw - head) / 2;
        int hy = py + 18;
        boolean pulse = (System.currentTimeMillis() / 500) % 2 == 0;
        ctx.fill(hx - 3, hy - 3, hx + head + 3, hy + head + 3, pulse ? 0x6055FF55 : 0x3055FF55);
        if (!Icons.head(ctx, uuid, hx, hy, head)) {
            ctx.fill(hx, hy, hx + head, hy + head, Ui.AVATAR);
            String initial = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
            ctx.drawText(font, initial, hx + (head - font.getWidth(initial)) / 2, hy + 12, Ui.TEXT, true);
        }
        ctx.drawCenteredTextWithShadow(font, Ui.fit(font, name, pw - 8), px + pw / 2, hy + head + 8, Ui.TEXT);
        ctx.drawCenteredTextWithShadow(font, "is calling...", px + pw / 2, hy + head + 19, Ui.MUTED);
        // Answer hint.
        int by = py + ph - 52;
        ctx.fill(px + 8, by, px + pw - 8, by + 16, pulse ? 0xFF2E9E44 : 0xFF237A35);
        ctx.drawCenteredTextWithShadow(font, "Answer: " + key, px + pw / 2, by + 4, 0xFFFFFFFF);
    }

    public static void render(DrawContext ctx, RenderTickCounter tick) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!PhoneBridge.connected() || client.options.hudHidden) {
            return;
        }
        TextRenderer font = client.textRenderer;
        JsonObject state = PhoneBridge.state();
        int right = ctx.getScaledWindowWidth() - 6;
        int y = 6;

        // New things to know about, shown once each.
        JsonObject toast = obj(state, "toast");
        long at = num(toast, "at");
        if (at > lastToastAt) {
            boolean first = lastToastAt == 0;
            lastToastAt = at;
            if (!first) {
                notice = str(toast, "text");
                noticeUntil = System.currentTimeMillis() + NOTICE_MS;
            }
        }

        if (client.currentScreen instanceof PhoneScreen || client.currentScreen instanceof UnkMenuScreen) {
            return;
        }

        JsonObject call = obj(state, "call");
        String key = UnkClient.phoneKey().getBoundKeyLocalizedText().getString();
        boolean ringingIn = call != null && "ringing".equals(str(call, "state")) && "in".equals(str(call, "dir"));
        if (ringingIn && ringStart == 0) {
            ringStart = System.currentTimeMillis();
        } else if (!ringingIn) {
            ringStart = 0;
        }
        var phone = com.unkclient.mods.social.PhoneMod.INSTANCE;
        if (ringingIn && phone != null && phone.popupOn()) {
            drawPopupPhone(ctx, font, call, key);
        } else if (ringingIn) {
            boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;
            String title = str(call, "name") + " is calling";
            String sub = "Press " + key + " to answer";
            int w = Math.max(font.getWidth(title), font.getWidth(sub)) + 20;
            Ui.panel(ctx, right - w, y, w, 30);
            Ui.dot(ctx, right - w + 8, y + 9, blink ? Ui.GREEN : Ui.OFFLINE);
            ctx.drawText(font, title, right - w + 14, y + 5, Ui.TEXT, true);
            ctx.drawText(font, sub, right - w + 14, y + 17, Ui.MUTED, true);
            y += 34;
        } else if (call != null) {
            String line = "ringing".equals(str(call, "state"))
                ? "Calling " + str(call, "name") + "..."
                : str(call, "name") + "  " + Ui.duration(Math.max(0, (System.currentTimeMillis() - num(call, "startedAt")) / 1000))
                    + (bool(call, "muted") ? "  muted" : "") + (bool(call, "pov") ? "  sharing POV" : "");
            int w = font.getWidth(line) + 20;
            Ui.panel(ctx, right - w, y, w, 16);
            Ui.dot(ctx, right - w + 8, y + 8, Ui.GREEN);
            ctx.drawText(font, line, right - w + 14, y + 4, Ui.TEXT, true);
            y += 20;
        }

        boolean popups = phone == null || phone.messagePopupsOn();
        if (popups && System.currentTimeMillis() < noticeUntil && !notice.isEmpty()) {
            String text = Ui.fit(font, notice, 220);
            String sub = "Press " + key + " to open your phone";
            int w = Math.max(font.getWidth(text), font.getWidth(sub)) + 16;
            Ui.panel(ctx, right - w, y, w, 28);
            ctx.drawText(font, text, right - w + 8, y + 5, Ui.TEXT, true);
            ctx.drawText(font, sub, right - w + 8, y + 16, Ui.MUTED, true);
        }
    }
}
