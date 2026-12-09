package com.unkclient.social;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** What you wear and your emote wheel, saved in config/unkclient/cosmetics.json. */
public final class CosmeticSettings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("unkclient/cosmetics.json");

    private static Data data = new Data();

    private static final class Data {
        boolean badge = true;
        String head = "";
        String back = "";
        String aura = "";
        String[] wheel = {"twerk", "scuba", "take_the_l", "wave", "floss"};
        boolean emoteThirdPerson = true;
    }

    private CosmeticSettings() {
    }

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                Data d = GSON.fromJson(Files.readString(FILE), Data.class);
                if (d != null) {
                    data = d;
                    if (data.wheel == null || data.wheel.length != 5) {
                        data.wheel = new Data().wheel;
                    }
                }
            }
        } catch (Exception ignored) {
            // defaults
        }
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(data));
        } catch (Exception ignored) {
            // not fatal
        }
    }

    public static boolean badge() {
        return data.badge;
    }

    public static void setBadge(boolean on) {
        data.badge = on;
        save();
    }

    /** The cosmetic in a slot ("head", "back", "aura"), or "" for none. */
    public static String slot(String slot) {
        String v = switch (slot) {
            case "head" -> data.head;
            case "back" -> data.back;
            case "aura" -> data.aura;
            default -> "";
        };
        return v == null ? "" : v;
    }

    public static void setSlot(String slot, String id) {
        switch (slot) {
            case "head" -> data.head = id;
            case "back" -> data.back = id;
            case "aura" -> data.aura = id;
            default -> {
            }
        }
        save();
    }

    public static String wheel(int i) {
        return data.wheel[i] == null ? "" : data.wheel[i];
    }

    public static void setWheel(int i, String id) {
        data.wheel[i] = id;
        save();
    }

    public static boolean emoteThirdPerson() {
        return data.emoteThirdPerson;
    }

    public static void setEmoteThirdPerson(boolean on) {
        data.emoteThirdPerson = on;
        save();
    }
}
