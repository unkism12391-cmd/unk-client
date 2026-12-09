package com.unkclient.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.unkclient.phone.PhoneBridge;
import com.unkclient.phone.PovFeed;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import static com.unkclient.phone.PhoneBridge.arr;
import static com.unkclient.phone.PhoneBridge.bool;
import static com.unkclient.phone.PhoneBridge.num;
import static com.unkclient.phone.PhoneBridge.obj;
import static com.unkclient.phone.PhoneBridge.str;

/**
 * Friends, requests, chat and calls, drawn inside any box. The UNK menu and the in-game phone
 * both use it. Everything it shows comes from the launcher's UNK Phone (see PhoneBridge).
 */
public final class FriendsPanel {
    /** The screen that holds the panel. */
    public interface Host {
        void add(ClickableWidget widget);
        void rebuild();
        void focus(Element element);
        TextRenderer font();
    }

    private static final int ROW = 24;
    private static final int MINI = 14;

    // Kept between screens, so the phone opens where you left it.
    private static String openChat;
    private static String addText = "";
    private static String chatText = "";
    private static long lastRead;

    private final Host host;
    private int x;
    private int y;
    private int w;
    private int h;
    private String signature = "";
    private TextFieldWidget addField;
    private TextFieldWidget chatField;
    private int listScroll;
    private int chatScroll;
    private final List<Hit> hits = new ArrayList<>();
    private String tooltip = "";

    private record Hit(int x, int y, int w, int h, Runnable action) {
    }

    public FriendsPanel(Host host) {
        this.host = host;
    }

    public void setBounds(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    /* ---------- What's on screen right now ---------- */

    private static JsonObject state() {
        return PhoneBridge.state();
    }

    private static JsonObject call() {
        return obj(state(), "call");
    }

    private static JsonObject friend(String uuid) {
        for (JsonElement e : arr(state(), "friends")) {
            if (e.isJsonObject() && str(e.getAsJsonObject(), "uuid").equals(uuid)) {
                return e.getAsJsonObject();
            }
        }
        return null;
    }

    private enum Mode { OFF, CONNECTING, SIGNED_OUT, LIST, CHAT, CALL }

    private Mode mode() {
        if (!PhoneBridge.available()) {
            return Mode.OFF;
        }
        if (!PhoneBridge.connected()) {
            return Mode.CONNECTING;
        }
        if (obj(state(), "me") == null) {
            return Mode.SIGNED_OUT;
        }
        if (call() != null) {
            return Mode.CALL;
        }
        if (openChat != null && friend(openChat) != null) {
            return Mode.CHAT;
        }
        return Mode.LIST;
    }

    private String computeSignature() {
        Mode m = mode();
        JsonObject c = call();
        StringBuilder s = new StringBuilder(m.name());
        if (c != null) {
            s.append('|').append(str(c, "state")).append('|').append(str(c, "dir"))
                .append('|').append(bool(c, "muted")).append('|').append(bool(c, "pov"));
        }
        if (m == Mode.CHAT) {
            s.append('|').append(openChat);
        }
        if (m == Mode.LIST) {
            s.append('|').append(myStatus()).append('|').append(bool(state(), "shareServer"));
        }
        return s.toString();
    }

    /* ---------- Widgets for the current mode ---------- */

    public void init() {
        signature = computeSignature();
        addField = null;
        chatField = null;
        TextRenderer font = host.font();
        switch (mode()) {
            case LIST -> {
                // Wide (Right Shift menu): everything on one row. Narrow (the phone): status and server on a second row.
                boolean wide = !twoRows();
                int rowY = wide ? y : y + 22;
                int sw = wide ? 92 : (w - 4) / 2;
                int vw = wide ? 74 : w - 4 - sw;
                int sx = wide ? x + w - sw : x;
                int vx = wide ? x + w - sw - vw - 4 : x + sw + 4;
                int used = wide ? sw + vw + 8 : 0;
                // Whether friends can see which server you're on.
                boolean share = !state().has("shareServer") || bool(state(), "shareServer");
                host.add(new UnkButton(vx, rowY, vw, 18, share ? "Server: Shown" : "Server: Hidden", share ? UnkButton.Style.PLAIN : UnkButton.Style.RED, () -> {
                    JsonObject a = new JsonObject();
                    a.addProperty("type", "shareServer");
                    a.addProperty("on", !share);
                    PhoneBridge.action(a);
                }));
                addField = new TextFieldWidget(font, x + 1, y + 1, w - 52 - used, 16, Text.literal("Add friend"));
                addField.setMaxLength(16);
                addField.setPlaceholder(Text.literal("Add friend by name"));
                addField.setText(addText);
                addField.setChangedListener(t -> addText = t);
                host.add(addField);
                host.add(new UnkButton(x + w - 46 - used, y, 46, 18, "Add", UnkButton.Style.ACCENT, this::submitAdd));
                // Your status: Online -> Do Not Disturb -> Appear Offline.
                String st = myStatus();
                String label = switch (st) {
                    case "dnd" -> "Do Not Disturb";
                    case "invisible" -> "Appear Offline";
                    default -> "Online";
                };
                host.add(new UnkButton(sx, rowY, sw, 18, label, "dnd".equals(st) ? UnkButton.Style.RED : "invisible".equals(st) ? UnkButton.Style.PLAIN : UnkButton.Style.GREEN, () -> {
                    pickedStatus = switch (st) {
                        case "online" -> "dnd";
                        case "dnd" -> "invisible";
                        default -> "online";
                    };
                    pickedAt = System.currentTimeMillis();
                    PhoneBridge.action("setStatus", "status", pickedStatus);
                    host.rebuild();
                }));
            }
            case CHAT -> {
                host.add(new UnkButton(x, y, 18, 18, "<", UnkButton.Style.PLAIN, () -> {
                    openChat = null;
                    host.rebuild();
                }));
                host.add(new UnkButton(x + w - 40, y, 40, 18, "Call", UnkButton.Style.GREEN, () -> PhoneBridge.action("call", "uuid", openChat)));
                chatField = new TextFieldWidget(font, x + 1, y + h - 17, w - 54, 16, Text.literal("Message"));
                chatField.setMaxLength(500);
                chatField.setPlaceholder(Text.literal("Message"));
                chatField.setText(chatText);
                chatField.setChangedListener(t -> chatText = t);
                host.add(chatField);
                host.add(new UnkButton(x + w - 48, y + h - 18, 48, 18, "Send", UnkButton.Style.ACCENT, this::submitChat));
                host.focus(chatField);
            }
            case CALL -> initCallButtons();
            default -> {
            }
        }
    }

    private static String pickedStatus = "";
    private static long pickedAt;

    /** Your status; just after you change it, what you picked (the phone takes a moment to confirm). */
    private static String myStatus() {
        if (System.currentTimeMillis() - pickedAt < 3000 && !pickedStatus.isEmpty()) {
            return pickedStatus;
        }
        String s = str(state(), "status");
        return s.isEmpty() ? "online" : s;
    }

    private void initCallButtons() {
        JsonObject c = call();
        String st = str(c, "state");
        boolean incoming = "in".equals(str(c, "dir"));
        int by = y + h - 20;
        if ("ringing".equals(st) && incoming) {
            int bw = Math.min(90, (w - 8) / 2);
            host.add(new UnkButton(x + w / 2 - bw - 4, by, bw, 20, "Decline", UnkButton.Style.RED, () -> PhoneBridge.action("decline")));
            host.add(new UnkButton(x + w / 2 + 4, by, bw, 20, "Answer", UnkButton.Style.GREEN, () -> PhoneBridge.action("accept")));
        } else if ("ringing".equals(st)) {
            host.add(new UnkButton(x + w / 2 - 45, by, 90, 20, "Cancel", UnkButton.Style.RED, () -> PhoneBridge.action("hangup")));
        } else {
            int bw = Math.min(70, (w - 16) / 3);
            int left = x + (w - bw * 3 - 8) / 2;
            host.add(new UnkButton(left, by, bw, 20, bool(c, "muted") ? "Unmute" : "Mute", bool(c, "muted") ? UnkButton.Style.ACCENT : UnkButton.Style.PLAIN, () -> PhoneBridge.action("mute")));
            host.add(new UnkButton(left + bw + 4, by, bw, 20, bool(c, "pov") ? "Stop POV" : "Share POV", bool(c, "pov") ? UnkButton.Style.ACCENT : UnkButton.Style.PLAIN, () -> PhoneBridge.action("pov")));
            host.add(new UnkButton(left + (bw + 4) * 2, by, bw, 20, "Hang up", UnkButton.Style.RED, () -> PhoneBridge.action("hangup")));
        }
    }

    private void submitAdd() {
        String name = addText.trim();
        if (name.isEmpty()) {
            return;
        }
        PhoneBridge.action("addFriend", "name", name);
        addText = "";
        if (addField != null) {
            addField.setText("");
        }
    }

    private void submitChat() {
        String text = chatText.trim();
        if (text.isEmpty() || openChat == null) {
            return;
        }
        JsonObject a = new JsonObject();
        a.addProperty("type", "send");
        a.addProperty("uuid", openChat);
        a.addProperty("text", text);
        PhoneBridge.action(a);
        chatText = "";
        chatScroll = 0;
        if (chatField != null) {
            chatField.setText("");
        }
    }

    /* ---------- Drawing ---------- */

    public void render(DrawContext ctx, int mx, int my, float delta) {
        PhoneBridge.keepFast();
        if (!computeSignature().equals(signature)) {
            host.rebuild();
            return;
        }
        hits.clear();
        tooltip = "";
        TextRenderer font = host.font();
        switch (mode()) {
            case OFF -> message(ctx, font, "Start Minecraft from UNK Client to use friends, chat and calls.");
            case CONNECTING -> message(ctx, font, "Connecting to UNK Client...");
            case SIGNED_OUT -> message(ctx, font, "Sign in to UNK Client to get your number.");
            case LIST -> renderList(ctx, font, mx, my);
            case CHAT -> renderChat(ctx, font, mx, my);
            case CALL -> renderCall(ctx, font);
        }
        if (!tooltip.isEmpty()) {
            int tw = font.getWidth(tooltip) + 8;
            int tx = Math.max(2, mx - tw - 4);
            ctx.fill(tx, my - 14, tx + tw, my - 2, 0xE0000000);
            ctx.drawText(font, tooltip, tx + 4, my - 12, Ui.TEXT, true);
        }
    }

    private void message(DrawContext ctx, TextRenderer font, String text) {
        List<OrderedText> lines = font.wrapLines(StringVisitable.plain(text), w - 20);
        int ty = y + h / 2 - lines.size() * 5;
        for (OrderedText line : lines) {
            ctx.drawText(font, line, x + (w - font.getWidth(line)) / 2, ty, Ui.MUTED, true);
            ty += 10;
        }
    }

    private boolean twoRows() {
        return w < 300;
    }

    private void renderList(DrawContext ctx, TextRenderer font, int mx, int my) {
        int top = y + (twoRows() ? 46 : 24);
        int bottom = y + h;
        if (!bool(state(), "online")) {
            ctx.drawText(font, "Offline, reconnecting...", x + 2, top, 0xFFFCA5A5, true);
            top += 12;
        }
        List<Runnable> draws = new ArrayList<>();
        int cy = top - listScroll;

        JsonArray incoming = arr(state(), "incoming");
        JsonArray outgoing = arr(state(), "outgoing");
        if (!incoming.isEmpty() || !outgoing.isEmpty()) {
            cy = header(ctx, font, "REQUESTS", cy, top, bottom);
            for (JsonElement e : incoming) {
                JsonObject r = e.getAsJsonObject();
                String uuid = str(r, "uuid");
                if (visible(cy, top, bottom)) {
                    row(ctx, font, cy, uuid, str(r, "name"), "wants to be friends", Ui.ACCENT_SOFT, 0, mx, my);
                    mini(ctx, font, x + w - MINI * 2 - 6, cy + 5, "x", Ui.RAISE, mx, my, () -> PhoneBridge.action("declineFriend", "uuid", uuid));
                    mini(ctx, font, x + w - MINI - 2, cy + 5, "+", Ui.GREEN, mx, my, () -> PhoneBridge.action("acceptFriend", "uuid", uuid));
                }
                cy += ROW;
            }
            for (JsonElement e : outgoing) {
                JsonObject r = e.getAsJsonObject();
                String uuid = str(r, "uuid");
                if (visible(cy, top, bottom)) {
                    row(ctx, font, cy, uuid, str(r, "name"), "request sent", Ui.MUTED, 0, mx, my);
                    mini(ctx, font, x + w - MINI - 2, cy + 5, "x", Ui.RAISE, mx, my, () -> PhoneBridge.action("cancelRequest", "uuid", uuid));
                }
                cy += ROW;
            }
            cy += 4;
        }

        JsonArray friends = arr(state(), "friends");
        cy = header(ctx, font, "FRIENDS  " + friends.size(), cy, top, bottom);
        if (friends.isEmpty() && visible(cy, top, bottom)) {
            List<OrderedText> lines = font.wrapLines(StringVisitable.plain("Add a friend who uses UNK Client. Once they accept, you can chat and call."), w - 8);
            for (OrderedText line : lines) {
                ctx.drawText(font, line, x + 4, cy, Ui.MUTED, true);
                cy += 10;
            }
        }
        for (JsonElement e : friends) {
            JsonObject f = e.getAsJsonObject();
            String uuid = str(f, "uuid");
            if (visible(cy, top, bottom)) {
                boolean online = bool(f, "online");
                boolean dnd = online && "dnd".equals(str(f, "status"));
                String preview = str(f, "preview");
                String server = online ? str(f, "server") : "";
                String sub = !server.isEmpty() ? "Playing on " + server
                    : !preview.isEmpty() ? preview : (dnd ? "Do Not Disturb" : online ? "Online" : "Offline");
                int rowY = cy;
                boolean hover = Ui.inside(mx, my, x, rowY, w - MINI - 8, ROW - 2);
                row(ctx, font, rowY, uuid, str(f, "name"), sub, dnd ? Ui.RED : online ? Ui.GREEN : Ui.OFFLINE, (int) num(f, "unread"), mx, my);
                if (hover) {
                    Ui.box(ctx, x, rowY, w, ROW - 2, Ui.RAISE);
                }
                hits.add(new Hit(x, rowY, w - MINI * 2 - 8, ROW - 2, () -> openChat(uuid)));
                mini(ctx, font, x + w - MINI - 2, rowY + 5, "C", Ui.GREEN, mx, my, () -> PhoneBridge.action("call", "uuid", uuid));
                // J: join the server they're on.
                if (JoinServer.canJoin(server)) {
                    mini(ctx, font, x + w - MINI * 2 - 6, rowY + 5, "J", Ui.RAISE, mx, my, () -> JoinServer.join(server));
                    if (Ui.inside(mx, my, x + w - MINI * 2 - 6, rowY + 5, MINI, MINI)) {
                        tooltip = "Join " + server;
                    }
                }
            }
            cy += ROW;
        }
        int content = cy + listScroll - top;
        listScroll = Math.max(0, Math.min(listScroll, content - (bottom - top)));
    }

    private boolean visible(int cy, int top, int bottom) {
        return cy >= top - 2 && cy + ROW <= bottom + 2;
    }

    private int header(DrawContext ctx, TextRenderer font, String text, int cy, int top, int bottom) {
        if (cy >= top - 2 && cy + 12 <= bottom) {
            ctx.drawText(font, text, x + 2, cy + 2, Ui.MUTED, true);
        }
        return cy + 14;
    }

    private void row(DrawContext ctx, TextRenderer font, int cy, String uuid, String name, String sub, int dotColor, int unread, int mx, int my) {
        int avatar = 16;
        if (!Icons.head(ctx, uuid, x + 2, cy + 3, avatar)) {
            Ui.box(ctx, x + 2, cy + 3, avatar, avatar, Ui.AVATAR);
            String initial = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
            ctx.drawText(font, initial, x + 2 + (avatar - font.getWidth(initial)) / 2, cy + 7, Ui.TEXT, true);
        }
        Ui.dot(ctx, x + 2 + avatar, cy + 3 + avatar, dotColor);
        int textX = x + avatar + 8;
        int textW = w - avatar - 8 - MINI * 2 - 12;
        if (unread > 0) {
            String badge = String.valueOf(Math.min(unread, 99));
            int bw = font.getWidth(badge) + 6;
            Ui.box(ctx, x + w - MINI * 2 - 10 - bw, cy + 7, bw, 10, 0xFFAA0000);
            ctx.drawText(font, badge, x + w - MINI * 2 - 7 - bw, cy + 8, Ui.TEXT, true);
            textW -= bw + 4;
        }
        ctx.drawText(font, Ui.fit(font, name, textW), textX, cy + 3, Ui.TEXT, true);
        ctx.drawText(font, Ui.fit(font, sub, textW), textX, cy + 13, Ui.MUTED, true);
    }

    private void mini(DrawContext ctx, TextRenderer font, int bx, int by, String label, int color, int mx, int my, Runnable action) {
        boolean hover = Ui.inside(mx, my, bx, by, MINI, MINI);
        Ui.button(ctx, bx, by, MINI, MINI, hover);
        int text = color == Ui.GREEN ? Ui.GREEN : (label.equals("x") ? Ui.RED : Ui.TEXT);
        ctx.drawText(font, label, bx + (MINI - font.getWidth(label)) / 2 + 1, by + 3, text, true);
        hits.add(0, new Hit(bx, by, MINI, MINI, action));
    }

    private void openChat(String uuid) {
        openChat = uuid;
        chatScroll = 0;
        PhoneBridge.action("read", "uuid", uuid);
        host.rebuild();
    }

    private void renderChat(DrawContext ctx, TextRenderer font, int mx, int my) {
        JsonObject f = friend(openChat);
        if (f == null) {
            return;
        }
        boolean online = bool(f, "online");
        boolean dnd = online && "dnd".equals(str(f, "status"));
        Ui.dot(ctx, x + 26, y + 9, dnd ? Ui.RED : online ? Ui.GREEN : Ui.OFFLINE);
        ctx.drawText(font, Ui.fit(font, str(f, "name"), w - 80), x + 32, y + 1, Ui.TEXT, true);
        String server = online ? str(f, "server") : "";
        String sub = (dnd ? "Do Not Disturb" : online ? "Online" : "Offline") + (server.isEmpty() ? "" : "  -  Playing on " + server);
        ctx.drawText(font, Ui.fit(font, sub, w - 80), x + 32, y + 10, server.isEmpty() ? Ui.MUTED : Ui.GREEN, true);
        if (num(f, "unread") > 0 && System.currentTimeMillis() - lastRead > 1000) {
            lastRead = System.currentTimeMillis();
            PhoneBridge.action("read", "uuid", openChat);
        }

        int top = y + 24;
        int bottom = y + h - 22;
        int maxW = Math.max(60, (int) (w * 0.72));
        JsonArray msgs = arr(obj(state(), "chats"), openChat);

        // Lay out from the newest message up, so the chat sticks to the bottom.
        List<Object[]> laid = new ArrayList<>();
        int total = 0;
        for (JsonElement e : msgs) {
            JsonObject m = e.getAsJsonObject();
            boolean mine = "me".equals(str(m, "from"));
            List<OrderedText> lines = font.wrapLines(StringVisitable.plain(str(m, "text")), maxW - 8);
            String status = str(m, "status");
            String note = mine && "failed".equals(status) ? "Not delivered (click to retry)" : mine && "sending".equals(status) ? "Sending..." : "";
            int bh = lines.size() * 10 + 6 + (note.isEmpty() ? 0 : 10);
            laid.add(new Object[] {m, mine, lines, note, bh});
            total += bh + 4;
        }
        int viewH = bottom - top;
        chatScroll = Math.max(0, Math.min(chatScroll, Math.max(0, total - viewH)));
        int cy = bottom - total + chatScroll;
        if (msgs.isEmpty()) {
            message(ctx, font, "Say hi to " + str(f, "name") + "!");
        }
        ctx.enableScissor(x, top, x + w, bottom);
        for (Object[] item : laid) {
            JsonObject m = (JsonObject) item[0];
            boolean mine = (boolean) item[1];
            @SuppressWarnings("unchecked")
            List<OrderedText> lines = (List<OrderedText>) item[2];
            String note = (String) item[3];
            int bh = (int) item[4];
            if (cy + bh >= top && cy <= bottom) {
                int lineW = 0;
                for (OrderedText line : lines) {
                    lineW = Math.max(lineW, font.getWidth(line));
                }
                int bw = Math.max(lineW, note.isEmpty() ? 0 : font.getWidth(note)) + 8;
                int bx = mine ? x + w - bw - 2 : x + 2;
                int textH = lines.size() * 10 + 6;
                Ui.box(ctx, bx, cy, bw, textH, mine ? 0xC0404040 : 0xC0202020);
                int ly = cy + 4;
                for (OrderedText line : lines) {
                    ctx.drawText(font, line, bx + 4, ly, Ui.TEXT, true);
                    ly += 10;
                }
                if (!note.isEmpty()) {
                    int noteColor = note.startsWith("Not") ? 0xFFFCA5A5 : Ui.MUTED;
                    ctx.drawText(font, note, x + w - font.getWidth(note) - 2, cy + textH + 1, noteColor, true);
                    if (note.startsWith("Not") && cy + textH >= top && cy + textH + 10 <= bottom) {
                        String id = str(m, "id");
                        String uuid = openChat;
                        hits.add(new Hit(x + w - font.getWidth(note) - 2, cy + textH, font.getWidth(note), 10, () -> {
                            JsonObject a = new JsonObject();
                            a.addProperty("type", "retry");
                            a.addProperty("uuid", uuid);
                            a.addProperty("id", id);
                            PhoneBridge.action(a);
                        }));
                    }
                }
            }
            cy += bh + 4;
        }
        ctx.disableScissor();
    }

    private void renderCall(DrawContext ctx, TextRenderer font) {
        JsonObject c = call();
        String name = str(c, "name");
        String st = str(c, "state");
        boolean incoming = "in".equals(str(c, "dir"));
        int areaBottom = y + h - 26;

        if ("active".equals(st) && bool(c, "theirPov")) {
            int vh = areaBottom - y - 14;
            boolean shown = PovFeed.draw(ctx, x, y, w, vh);
            if (!shown) {
                Ui.box(ctx, x, y, w, vh, 0xFF05030A);
                String wait = "Loading " + name + "'s POV...";
                ctx.drawText(font, wait, x + (w - font.getWidth(wait)) / 2, y + vh / 2 - 4, Ui.MUTED, true);
            }
            Ui.box(ctx, x + 3, y + 3, font.getWidth(name + "'s POV") + 8, 12, Ui.RED);
            ctx.drawText(font, name + "'s POV", x + 7, y + 5, Ui.TEXT, true);
            String line = callLine(c);
            ctx.drawText(font, line, x + (w - font.getWidth(line)) / 2, areaBottom - 10, Ui.MUTED, true);
            return;
        }

        int cy = y + Math.max(8, (areaBottom - y) / 2 - 34);
        int size = 40;
        Ui.box(ctx, x + (w - size) / 2, cy, size, size, Ui.AVATAR);
        String initial = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x + w / 2f, cy + size / 2f);
        ctx.getMatrices().scale(2f, 2f);
        ctx.drawText(font, initial, -font.getWidth(initial) / 2, -4, Ui.TEXT, true);
        ctx.getMatrices().popMatrix();
        String title = Ui.fit(font, name, w - 10);
        ctx.drawText(font, title, x + (w - font.getWidth(title)) / 2, cy + size + 8, Ui.TEXT, true);
        String sub = "ringing".equals(st)
            ? (incoming ? "is calling you..." : (bool(c, "reached") ? "Ringing..." : "Calling..."))
            : callLine(c);
        ctx.drawText(font, sub, x + (w - font.getWidth(sub)) / 2, cy + size + 20, Ui.MUTED, true);
        if (bool(c, "pov")) {
            String sharing = "You're sharing your POV";
            ctx.drawText(font, sharing, x + (w - font.getWidth(sharing)) / 2, cy + size + 32, Ui.ACCENT_SOFT, true);
        }
    }

    private static String callLine(JsonObject c) {
        if (bool(c, "reconnecting")) {
            return "Reconnecting...";
        }
        long started = num(c, "startedAt");
        long secs = started > 0 ? Math.max(0, (System.currentTimeMillis() - started) / 1000) : 0;
        return "In call " + Ui.duration(secs) + (bool(c, "relayed") ? " (relayed)" : "") + (bool(c, "muted") ? "  - muted" : "");
    }

    /* ---------- Input ---------- */

    public boolean mouseClicked(double mx, double my) {
        for (Hit hit : hits) {
            if (Ui.inside(mx, my, hit.x(), hit.y(), hit.w(), hit.h())) {
                hit.action().run();
                return true;
            }
        }
        return false;
    }

    public boolean mouseScrolled(double mx, double my, double amount) {
        if (!Ui.inside(mx, my, x, y, w, h)) {
            return false;
        }
        if (mode() == Mode.LIST) {
            listScroll = Math.max(0, listScroll - (int) (amount * 18));
            return true;
        }
        if (mode() == Mode.CHAT) {
            chatScroll = Math.max(0, chatScroll + (int) (amount * 18));
            return true;
        }
        return false;
    }

    /** Enter sends the message or the friend request. */
    public boolean keyPressed(KeyInput input) {
        boolean enter = input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER;
        if (!enter) {
            return false;
        }
        if (chatField != null && chatField.isFocused()) {
            submitChat();
            return true;
        }
        if (addField != null && addField.isFocused()) {
            submitAdd();
            return true;
        }
        return false;
    }

    /** True while typing in one of the panel's text boxes, so hotkeys don't fire. */
    public boolean typing() {
        return chatField != null && chatField.isFocused() || addField != null && addField.isFocused();
    }
}
