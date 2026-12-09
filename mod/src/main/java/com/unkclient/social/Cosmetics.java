package com.unkclient.social;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.unkclient.phone.PhoneBridge;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;

/**
 * Cosmetics other UNK players can see. Your UNK Client tells others what you wear when they ask,
 * and asks about players near you. It goes through the same network as UNK Phone, so it only
 * works with players who also run UNK Client. First cosmetic: the UNK badge next to your name.
 */
public final class Cosmetics {
    private static final long ASK_AGAIN_MS = 10 * 60_000;
    private static final Map<String, Long> asked = new HashMap<>();
    private static long lastScan;
    private static long lastSent;
    private static String sentSig;
    private static String sentServer;
    private static long lastServerSent;

    private Cosmetics() {
    }

    private static String id(UUID uuid) {
        return uuid.toString().replace("-", "").toLowerCase(java.util.Locale.ROOT);
    }

    /** What we know another player wears (empty if not an UNK player, or not known yet). */
    public static JsonObject of(UUID uuid) {
        JsonObject all = PhoneBridge.obj(PhoneBridge.state(), "cosmetics");
        return all == null ? null : PhoneBridge.obj(all, id(uuid));
    }

    public static boolean badge(UUID uuid) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player != null && c.player.getUuid().equals(uuid)) {
            return CosmeticSettings.badge();
        }
        return PhoneBridge.bool(of(uuid), "badge");
    }

    /** Every few seconds: ask new nearby players what they wear, and keep the launcher up to date on what you wear. */
    public static void tick() {
        MinecraftClient c = MinecraftClient.getInstance();
        long now = System.currentTimeMillis();
        if (!PhoneBridge.connected() || c.world == null || c.player == null || now - lastScan < 3000) {
            return;
        }
        lastScan = now;
        JsonObject mine = new JsonObject();
        mine.addProperty("badge", CosmeticSettings.badge());
        mine.addProperty("head", CosmeticSettings.slot("head"));
        mine.addProperty("back", CosmeticSettings.slot("back"));
        mine.addProperty("aura", CosmeticSettings.slot("aura"));
        String sig = mine.toString();
        if (!sig.equals(sentSig) || now - lastSent > 60000) {
            JsonObject a = new JsonObject();
            a.addProperty("type", "setCosmetics");
            a.add("cosmetics", mine);
            PhoneBridge.action(a);
            sentSig = sig;
            lastSent = now;
        }
        // Which server you're on, so friends can see it (the phone only shares it if you allow it).
        var entry = c.getCurrentServerEntry();
        String server = c.isInSingleplayer() ? "Singleplayer" : entry != null ? entry.address : "";
        if (!server.equals(sentServer) || now - lastServerSent > 10000) {
            JsonObject a = new JsonObject();
            a.addProperty("type", "setServer");
            a.addProperty("server", server);
            PhoneBridge.action(a);
            sentServer = server;
            lastServerSent = now;
        }
        JsonArray ask = new JsonArray();
        for (AbstractClientPlayerEntity p : c.world.getPlayers()) {
            if (p == c.player || ask.size() >= 16) {
                continue;
            }
            String id = id(p.getUuid());
            Long at = asked.get(id);
            if (at == null || now - at > ASK_AGAIN_MS) {
                asked.put(id, now);
                ask.add(id);
            }
        }
        if (!ask.isEmpty()) {
            JsonObject a = new JsonObject();
            a.addProperty("type", "cosmeticsQuery");
            a.add("uuids", ask);
            PhoneBridge.action(a);
        }
    }
}
