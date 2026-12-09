package com.unkclient.combat;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.unkclient.UnkClient;
import com.unkclient.world.WorldKey;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.c2s.play.ClientStatusC2SPacket;
import net.minecraft.stat.Stats;
import net.minecraft.util.Identifier;

/**
 * Your Minecraft statistics over time. Every few minutes it asks the server for your stats and
 * adds what changed to today's totals (play time, kills, deaths, distance, jumps), so you can see
 * graphs by day. Saved in config/unkclient/stats-history.json. Fight stats come from FightHistory.
 */
public final class StatsHistory {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("unkclient/stats-history.json");
    private static final long ASK_MS = 5 * 60_000;
    public static final String[] KEYS = {"play", "mobKills", "playerKills", "deaths", "walked", "jumps"};

    private static JsonObject root;
    private static long lastAsk;
    private static long readAt;

    private StatsHistory() {
    }

    private static JsonObject root() {
        if (root == null) {
            try {
                root = Files.exists(FILE) ? JsonParser.parseString(Files.readString(FILE)).getAsJsonObject() : new JsonObject();
            } catch (Exception e) {
                root = new JsonObject();
            }
            if (!root.has("days")) {
                root.add("days", new JsonObject());
            }
            if (!root.has("last")) {
                root.add("last", new JsonObject());
            }
        }
        return root;
    }

    /** Today's (or any day's) totals: play is seconds, walked is blocks. */
    public static JsonObject day(LocalDate date) {
        JsonObject days = root().getAsJsonObject("days");
        return days.has(date.toString()) ? days.getAsJsonObject(date.toString()) : new JsonObject();
    }

    public static void tick(MinecraftClient c) {
        if (c.player == null || c.getNetworkHandler() == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastAsk > ASK_MS) {
            lastAsk = now;
            readAt = now + 3000;
            c.getNetworkHandler().sendPacket(new ClientStatusC2SPacket(ClientStatusC2SPacket.Mode.REQUEST_STATS));
        } else if (readAt != 0 && now >= readAt) {
            readAt = 0;
            record(c);
        }
    }

    private static int stat(MinecraftClient c, Identifier id) {
        return c.player.getStatHandler().getStat(Stats.CUSTOM, id);
    }

    private static void record(MinecraftClient c) {
        int[] values = {
            stat(c, Stats.PLAY_TIME) / 20,
            stat(c, Stats.MOB_KILLS),
            stat(c, Stats.PLAYER_KILLS),
            stat(c, Stats.DEATHS),
            (stat(c, Stats.WALK_ONE_CM) + stat(c, Stats.SPRINT_ONE_CM)) / 100,
            stat(c, Stats.JUMP),
        };
        // The difference since the last reading on this server (or singleplayer world) goes to today.
        String key = WorldKey.world();
        JsonObject last = root().getAsJsonObject("last");
        JsonObject prev = last.has(key) ? last.getAsJsonObject(key) : null;
        JsonObject days = root().getAsJsonObject("days");
        String today = LocalDate.now().toString();
        JsonObject d = days.has(today) ? days.getAsJsonObject(today) : new JsonObject();
        JsonObject snap = new JsonObject();
        for (int i = 0; i < KEYS.length; i++) {
            snap.addProperty(KEYS[i], values[i]);
            if (prev != null && prev.has(KEYS[i])) {
                int delta = values[i] - prev.get(KEYS[i]).getAsInt();
                // Ignore resets and impossible jumps (a new world, a server wipe).
                if (delta > 0 && delta < 1_000_000) {
                    d.addProperty(KEYS[i], (d.has(KEYS[i]) ? d.get(KEYS[i]).getAsInt() : 0) + delta);
                }
            }
        }
        last.add(key, snap);
        days.add(today, d);
        save();
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(root()));
        } catch (Exception e) {
            UnkClient.LOGGER.warn("Could not save stats history", e);
        }
    }
}
