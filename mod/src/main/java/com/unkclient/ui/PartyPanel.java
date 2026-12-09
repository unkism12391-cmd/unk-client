package com.unkclient.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.unkclient.phone.PhoneBridge;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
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

/** The Party & Groups tab: your party (live, with where everyone is) and your group chats. */
public class PartyPanel {
    private enum Mode { OFF, LIST, NEW_GROUP, GROUP }

    private final FriendsPanel.Host host;
    private int x;
    private int y;
    private int w;
    private int h;
    private String signature = "";
    private static String openGid;
    private static int inviteIndex;
    private static int addIndex;
    private static String draft = "";
    private static String newName = "";
    private static final Set<String> picked = new HashSet<>();
    private TextFieldWidget field;

    public PartyPanel(FriendsPanel.Host host) {
        this.host = host;
    }

    public void setBounds(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    private static JsonObject state() {
        return PhoneBridge.state();
    }

    private Mode mode() {
        if (!PhoneBridge.connected() || obj(state(), "me") == null) {
            return Mode.OFF;
        }
        if (openGid != null && group(openGid) != null) {
            return Mode.GROUP;
        }
        if (openGid != null && openGid.equals("new")) {
            return Mode.NEW_GROUP;
        }
        return Mode.LIST;
    }

    private static JsonObject group(String gid) {
        for (JsonElement e : arr(state(), "groups")) {
            if (e.isJsonObject() && gid.equals(str(e.getAsJsonObject(), "gid"))) {
                return e.getAsJsonObject();
            }
        }
        return null;
    }

    private static List<JsonObject> onlineFriendsNotIn(Set<String> skip) {
        List<JsonObject> out = new ArrayList<>();
        for (JsonElement e : arr(state(), "friends")) {
            JsonObject f = e.getAsJsonObject();
            if (bool(f, "online") && !skip.contains(str(f, "uuid"))) {
                out.add(f);
            }
        }
        return out;
    }

    private static Set<String> uuidsOf(JsonArray members) {
        Set<String> s = new HashSet<>();
        for (JsonElement e : members) {
            s.add(str(e.getAsJsonObject(), "uuid"));
        }
        return s;
    }

    private String computeSignature() {
        Mode m = mode();
        JsonObject party = obj(state(), "party");
        StringBuilder s = new StringBuilder(m.name()).append('|').append(openGid);
        s.append('|').append(party == null ? "-" : arr(party, "members").size() + str(party, "leader"));
        s.append('|').append(obj(state(), "partyInvite") != null);
        s.append('|').append(arr(state(), "groups").size()).append('|').append(arr(state(), "friends").size());
        if (m == Mode.GROUP) {
            s.append('|').append(arr(group(openGid), "members").size());
        }
        return s.toString();
    }

    public void init() {
        signature = computeSignature();
        field = null;
        TextRenderer font = host.font();
        JsonObject me = obj(state(), "me");
        String myUuid = str(me, "uuid");
        switch (mode()) {
            case LIST -> {
                int half = (w - 8) / 2;
                int rx = x + half + 8;
                // Party side.
                JsonObject inv = obj(state(), "partyInvite");
                int py = y + 14;
                if (inv != null) {
                    host.add(new UnkButton(x, py + 12, half / 2 - 2, 18, "Join", UnkButton.Style.GREEN, () -> PhoneBridge.action("partyAccept")));
                    host.add(new UnkButton(x + half / 2 + 2, py + 12, half / 2 - 2, 18, "Decline", UnkButton.Style.RED, () -> PhoneBridge.action("partyDecline")));
                }
                JsonObject party = obj(state(), "party");
                Set<String> inParty = party == null ? Set.of() : uuidsOf(arr(party, "members"));
                List<JsonObject> invitable = onlineFriendsNotIn(inParty);
                boolean leader = party == null || myUuid.equals(str(party, "leader"));
                int by = y + h - 20;
                if (leader && !invitable.isEmpty()) {
                    inviteIndex = Math.floorMod(inviteIndex, invitable.size());
                    JsonObject pick = invitable.get(inviteIndex);
                    host.add(new UnkButton(x, by - 22, half - 52, 18, "Friend: " + str(pick, "name"), UnkButton.Style.PLAIN, () -> {
                        inviteIndex++;
                        host.rebuild();
                    }));
                    host.add(new UnkButton(x + half - 48, by - 22, 48, 18, "Invite", UnkButton.Style.ACCENT, () -> PhoneBridge.action("partyInvite", "uuid", str(pick, "uuid"))));
                }
                if (party != null) {
                    host.add(new UnkButton(x, by, half, 20, "Leave Party", UnkButton.Style.RED, () -> PhoneBridge.action("partyLeave")));
                }
                // Groups side.
                int gy = y + 14;
                for (JsonElement e : arr(state(), "groups")) {
                    JsonObject g = e.getAsJsonObject();
                    if (gy + 20 > by - 2) {
                        break;
                    }
                    String gid = str(g, "gid");
                    int unread = (int) num(g, "unread");
                    String label = str(g, "name") + "  (" + arr(g, "members").size() + ")" + (unread > 0 ? "  [" + unread + " new]" : "");
                    host.add(new UnkButton(rx, gy, half, 20, label, unread > 0 ? UnkButton.Style.ACCENT : UnkButton.Style.PLAIN, () -> openGroup(gid))
                        .icon(new net.minecraft.item.ItemStack(net.minecraft.item.Items.OAK_SIGN)));
                    gy += 22;
                }
                host.add(new UnkButton(rx, by, half, 20, "New Group", UnkButton.Style.GREEN, () -> {
                    openGid = "new";
                    picked.clear();
                    newName = "";
                    host.rebuild();
                }));
            }
            case NEW_GROUP -> {
                field = new TextFieldWidget(font, x + 1, y + 15, w - 2, 16, Text.literal("Group name"));
                field.setMaxLength(24);
                field.setPlaceholder(Text.literal("Group name"));
                field.setText(newName);
                field.setChangedListener(t -> newName = t);
                host.add(field);
                host.focus(field);
                int fy = y + 40;
                int col = 0;
                int bw = (w - 4) / 2;
                for (JsonElement e : arr(state(), "friends")) {
                    JsonObject f = e.getAsJsonObject();
                    if (fy + 20 > y + h - 24) {
                        break;
                    }
                    String uuid = str(f, "uuid");
                    boolean on = picked.contains(uuid);
                    host.add(new UnkButton(x + col * (bw + 4), fy, bw, 18, (on ? "[x] " : "[ ] ") + str(f, "name"), on ? UnkButton.Style.ACCENT : UnkButton.Style.PLAIN, () -> {
                        if (!picked.remove(uuid)) {
                            picked.add(uuid);
                        }
                        host.rebuild();
                    }));
                    if (++col == 2) {
                        col = 0;
                        fy += 20;
                    }
                }
                int by = y + h - 20;
                host.add(new UnkButton(x, by, w / 2 - 2, 20, "Cancel", UnkButton.Style.PLAIN, () -> {
                    openGid = null;
                    host.rebuild();
                }));
                UnkButton create = new UnkButton(x + w / 2 + 2, by, w / 2 - 2, 20, "Create Group", UnkButton.Style.GREEN, () -> {
                    JsonObject a = new JsonObject();
                    a.addProperty("type", "groupCreate");
                    a.addProperty("name", newName);
                    JsonArray list = new JsonArray();
                    picked.forEach(list::add);
                    a.add("uuids", list);
                    PhoneBridge.action(a);
                    openGid = null;
                    host.rebuild();
                });
                create.active = !picked.isEmpty();
                host.add(create);
            }
            case GROUP -> {
                JsonObject g = group(openGid);
                String gid = openGid;
                host.add(new UnkButton(x, y, 18, 18, "<", UnkButton.Style.PLAIN, () -> {
                    openGid = null;
                    PhoneBridge.action("groupOpen", "gid", "");
                    host.rebuild();
                }));
                host.add(new UnkButton(x + w - 44, y, 44, 18, "Leave", UnkButton.Style.RED, () -> {
                    PhoneBridge.action("groupLeave", "gid", gid);
                    openGid = null;
                    host.rebuild();
                }));
                if (myUuid.equals(str(g, "owner"))) {
                    List<JsonObject> addable = onlineFriendsNotIn(uuidsOf(arr(g, "members")));
                    if (addable.isEmpty()) {
                        addable = new ArrayList<>();
                        for (JsonElement e : arr(state(), "friends")) {
                            if (!uuidsOf(arr(g, "members")).contains(str(e.getAsJsonObject(), "uuid"))) {
                                addable.add(e.getAsJsonObject());
                            }
                        }
                    }
                    if (!addable.isEmpty()) {
                        addIndex = Math.floorMod(addIndex, addable.size());
                        JsonObject pick = addable.get(addIndex);
                        host.add(new UnkButton(x + w - 44 - 4 - 120, y, 84, 18, str(pick, "name"), UnkButton.Style.PLAIN, () -> {
                            addIndex++;
                            host.rebuild();
                        }));
                        host.add(new UnkButton(x + w - 44 - 4 - 34, y, 32, 18, "Add", UnkButton.Style.ACCENT, () -> {
                            JsonObject a = new JsonObject();
                            a.addProperty("type", "groupAdd");
                            a.addProperty("gid", gid);
                            a.addProperty("uuid", str(pick, "uuid"));
                            PhoneBridge.action(a);
                        }));
                    }
                }
                field = new TextFieldWidget(font, x + 1, y + h - 17, w - 54, 16, Text.literal("Message"));
                field.setMaxLength(500);
                field.setPlaceholder(Text.literal("Message " + str(g, "name")));
                field.setText(draft);
                field.setChangedListener(t -> draft = t);
                host.add(field);
                host.focus(field);
                host.add(new UnkButton(x + w - 48, y + h - 18, 48, 18, "Send", UnkButton.Style.ACCENT, this::sendGroup));
            }
            default -> {
            }
        }
    }

    private void openGroup(String gid) {
        openGid = gid;
        PhoneBridge.action("groupOpen", "gid", gid);
        host.rebuild();
    }

    private void sendGroup() {
        if (openGid == null || draft.trim().isEmpty()) {
            return;
        }
        JsonObject a = new JsonObject();
        a.addProperty("type", "groupSend");
        a.addProperty("gid", openGid);
        a.addProperty("text", draft.trim());
        PhoneBridge.action(a);
        draft = "";
        if (field != null) {
            field.setText("");
        }
    }

    public boolean typing() {
        return field != null && field.isFocused();
    }

    public boolean keyPressed(KeyInput input) {
        if ((input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER) && mode() == Mode.GROUP) {
            sendGroup();
            return true;
        }
        return false;
    }

    public void render(DrawContext ctx, int mx, int my, float delta) {
        PhoneBridge.keepFast();
        if (!computeSignature().equals(signature)) {
            host.rebuild();
            return;
        }
        TextRenderer font = host.font();
        switch (mode()) {
            case OFF -> ctx.drawCenteredTextWithShadow(font, PhoneBridge.available() ? "Connecting to UNK Client..." : "Start Minecraft from UNK Client to use parties and groups.",
                x + w / 2, y + h / 2, Ui.MUTED);
            case LIST -> renderList(ctx, font);
            case NEW_GROUP -> {
                ctx.drawTextWithShadow(font, "NEW GROUP CHAT: name it and pick friends (up to 11)", x, y + 2, Ui.MUTED);
            }
            case GROUP -> renderGroup(ctx, font);
        }
    }

    private void renderList(DrawContext ctx, TextRenderer font) {
        int half = (w - 8) / 2;
        int rx = x + half + 8;
        ctx.drawTextWithShadow(font, "PARTY", x, y + 2, Ui.MUTED);
        ctx.drawTextWithShadow(font, "GROUP CHATS", rx, y + 2, Ui.MUTED);
        int py = y + 14;
        JsonObject inv = obj(state(), "partyInvite");
        if (inv != null) {
            ctx.drawTextWithShadow(font, Ui.fit(font, str(inv, "name") + " invited you!", half), x, py, 0xFFFFFF55);
            py += 34;
        }
        JsonObject party = obj(state(), "party");
        MinecraftClient c = MinecraftClient.getInstance();
        if (party == null) {
            for (OrderedText line : font.wrapLines(StringVisitable.plain("Not in a party. Pick an online friend below and invite them. Party members see where each other are."), half)) {
                ctx.drawTextWithShadow(font, line, x, py, Ui.MUTED);
                py += 10;
            }
        } else {
            String leader = str(party, "leader");
            for (JsonElement e : arr(party, "members")) {
                JsonObject m = e.getAsJsonObject();
                String uuid = str(m, "uuid");
                if (!Icons.head(ctx, uuid, x, py, 16)) {
                    ctx.fill(x, py, x + 16, py + 16, Ui.AVATAR);
                }
                String name = str(m, "name") + (uuid.equals(leader) ? "  (leader)" : "");
                ctx.drawTextWithShadow(font, Ui.fit(font, name, half - 20), x + 20, py, Ui.TEXT);
                ctx.drawTextWithShadow(font, Ui.fit(font, where(m, c), half - 20), x + 20, py + 9, bool(m, "fresh") ? Ui.GREEN : Ui.DIM);
                py += 20;
            }
        }
        if (arr(state(), "groups").isEmpty()) {
            for (OrderedText line : font.wrapLines(StringVisitable.plain("No group chats yet. Make one with your friends."), half)) {
                ctx.drawTextWithShadow(font, line, rx, y + 16, Ui.MUTED);
            }
        }
    }

    /** Short form for the HUD: "120m" when near you, else their server. */
    public static String whereShort(JsonObject m, MinecraftClient c) {
        String w = where(m, c);
        return w.endsWith(" blocks away") ? w.replace(" blocks away", "m") : w;
    }

    /** "Same server, 120 blocks away" or "on mc.hypixel.net". */
    static String where(JsonObject m, MinecraftClient c) {
        String server = str(m, "server");
        if (server.isEmpty()) {
            return "Not in a game";
        }
        var entry = c.getCurrentServerEntry();
        String mine = c.isInSingleplayer() ? "Singleplayer" : entry != null ? entry.address : "";
        boolean same = server.equalsIgnoreCase(mine) && c.player != null && c.world != null
            && str(m, "dim").equals(c.world.getRegistryKey().getValue().toString()) && m.has("x");
        if (same) {
            double dx = m.get("x").getAsDouble() - c.player.getX();
            double dz = m.get("z").getAsDouble() - c.player.getZ();
            return Math.round(Math.sqrt(dx * dx + dz * dz)) + " blocks away";
        }
        return "on " + server;
    }

    private void renderGroup(DrawContext ctx, TextRenderer font) {
        JsonObject g = group(openGid);
        if (g == null) {
            return;
        }
        ctx.drawTextWithShadow(font, Ui.fit(font, str(g, "name"), w - 220), x + 24, y + 1, Ui.TEXT);
        List<String> names = new ArrayList<>();
        for (JsonElement e : arr(g, "members")) {
            names.add(str(e.getAsJsonObject(), "name"));
        }
        ctx.drawTextWithShadow(font, Ui.fit(font, String.join(", ", names), w - 220), x + 24, y + 10, Ui.MUTED);
        int top = y + 24;
        int bottom = y + h - 22;
        int maxW = (int) (w * 0.72);
        JsonArray msgs = arr(g, "chats");
        List<Object[]> rows = new ArrayList<>();
        int total = 0;
        for (JsonElement e : msgs) {
            JsonObject m = e.getAsJsonObject();
            boolean mine = "me".equals(str(m, "from"));
            String text = mine ? str(m, "text") : str(m, "name") + ": " + str(m, "text");
            List<OrderedText> lines = font.wrapLines(StringVisitable.plain(text), maxW - 8);
            rows.add(new Object[] {mine, lines});
            total += lines.size() * 10 + 10;
        }
        int cy = Math.min(top, bottom - total);
        ctx.enableScissor(x, top, x + w, bottom);
        for (Object[] r : rows) {
            boolean mine = (boolean) r[0];
            @SuppressWarnings("unchecked")
            List<OrderedText> lines = (List<OrderedText>) r[1];
            int bw = 0;
            for (OrderedText l : lines) {
                bw = Math.max(bw, font.getWidth(l));
            }
            bw += 8;
            int bh = lines.size() * 10 + 6;
            int bx = mine ? x + w - bw : x;
            ctx.fill(bx, cy, bx + bw, cy + bh, mine ? 0xC03A2D5C : 0xC0202020);
            int ly = cy + 3;
            for (OrderedText l : lines) {
                ctx.drawTextWithShadow(font, l, bx + 4, ly, Ui.TEXT);
                ly += 10;
            }
            cy += bh + 4;
        }
        ctx.disableScissor();
        if (msgs.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, "Say hi to the group!", x + w / 2, (top + bottom) / 2, Ui.MUTED);
        }
    }
}
