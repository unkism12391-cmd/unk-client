package com.unkclient.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.unkclient.UnkClient;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Emotes and cosmetics come from data files: the built-in ones in the mod, plus any extra
 * *.json files in config/unkclient/content/ (that's where updates can drop new ones).
 */
public final class Content {
    private static final Path EXTRA = FabricLoader.getInstance().getConfigDir().resolve("unkclient/content");
    private static final Map<String, JsonObject> EMOTES = new LinkedHashMap<>();
    private static final Map<String, JsonObject> COSMETICS = new LinkedHashMap<>();

    private Content() {
    }

    public static void load() {
        EMOTES.clear();
        COSMETICS.clear();
        for (String file : List.of("emotes.json", "cosmetics.json")) {
            try (InputStream in = Content.class.getResourceAsStream("/assets/unkclient/content/" + file)) {
                if (in != null) {
                    read(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)));
                }
            } catch (Exception e) {
                UnkClient.LOGGER.warn("Could not read built-in {}", file, e);
            }
        }
        if (Files.isDirectory(EXTRA)) {
            try (Stream<Path> files = Files.list(EXTRA)) {
                files.filter(p -> p.toString().endsWith(".json")).sorted().forEach(p -> {
                    try {
                        read(JsonParser.parseString(Files.readString(p)));
                    } catch (Exception e) {
                        UnkClient.LOGGER.warn("Could not read content file {}", p, e);
                    }
                });
            } catch (Exception ignored) {
                // no extras
            }
        }
        UnkClient.LOGGER.info("UNK content: {} emotes, {} cosmetics", EMOTES.size(), COSMETICS.size());
    }

    private static void read(JsonElement root) {
        if (!root.isJsonObject()) {
            return;
        }
        JsonObject o = root.getAsJsonObject();
        add(o, "emotes", EMOTES);
        add(o, "cosmetics", COSMETICS);
    }

    private static void add(JsonObject o, String key, Map<String, JsonObject> into) {
        if (!o.has(key) || !o.get(key).isJsonArray()) {
            return;
        }
        for (JsonElement e : o.getAsJsonArray(key)) {
            if (e.isJsonObject() && e.getAsJsonObject().has("id")) {
                into.put(e.getAsJsonObject().get("id").getAsString(), e.getAsJsonObject());
            }
        }
    }

    public static JsonObject emote(String id) {
        return id == null ? null : EMOTES.get(id);
    }

    public static List<String> emoteIds() {
        return new ArrayList<>(EMOTES.keySet());
    }

    public static JsonObject cosmetic(String id) {
        return id == null ? null : COSMETICS.get(id);
    }

    /** Cosmetic ids for one slot (head, back or aura). */
    public static List<String> cosmeticIds(String slot) {
        List<String> out = new ArrayList<>();
        for (var e : COSMETICS.entrySet()) {
            if (slot.equals(str(e.getValue(), "slot"))) {
                out.add(e.getKey());
            }
        }
        return out;
    }

    public static String name(JsonObject o) {
        return o == null ? "None" : str(o, "name");
    }

    public static String str(JsonObject o, String k) {
        return o != null && o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : "";
    }

    public static float num(JsonObject o, String k, float def) {
        try {
            return o != null && o.has(k) ? o.get(k).getAsFloat() : def;
        } catch (RuntimeException e) {
            return def;
        }
    }

    public static float[] floats(JsonArray a) {
        float[] f = new float[a.size()];
        for (int i = 0; i < f.length; i++) {
            f[i] = a.get(i).getAsFloat();
        }
        return f;
    }
}
