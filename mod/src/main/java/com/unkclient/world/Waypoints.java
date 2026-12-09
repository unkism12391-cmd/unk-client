package com.unkclient.world;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.unkclient.UnkClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

/**
 * Your waypoints, kept per server (or singleplayer world) in config/unkclient/waypoints/.
 * Switching servers loads that server's list.
 */
public final class Waypoints {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("unkclient/waypoints");
    /** Bright colors new waypoints pick from. */
    private static final int[] COLORS = {0xFF5555, 0x55FF55, 0x5555FF, 0xFFFF55, 0xFF55FF, 0x55FFFF, 0xFFAA00, 0xAA00AA, 0x00AAAA, 0xFFFFFF};

    private static String loadedFor;
    private static List<Waypoint> list = new ArrayList<>();
    /** The "show all / hide all" switch. */
    private static boolean shown = true;
    private static final Random RANDOM = new Random();

    private Waypoints() {
    }

    /** Loads the right list when you join or switch servers. Call every tick. */
    public static void tick() {
        String key = WorldKey.world();
        if (key == null) {
            if (loadedFor != null) {
                save();
                loadedFor = null;
                list = new ArrayList<>();
            }
            return;
        }
        if (!key.equals(loadedFor)) {
            if (loadedFor != null) {
                save();
            }
            loadedFor = key;
            load(key);
        }
    }

    private static Path file(String key) {
        return DIR.resolve(key + ".json");
    }

    private static void load(String key) {
        list = new ArrayList<>();
        Path f = file(key);
        if (!Files.exists(f)) {
            return;
        }
        try {
            List<Waypoint> loaded = GSON.fromJson(Files.readString(f), new TypeToken<List<Waypoint>>() { }.getType());
            if (loaded != null) {
                list = new ArrayList<>(loaded);
            }
        } catch (Exception e) {
            UnkClient.LOGGER.warn("Could not read waypoints for {}", key, e);
        }
    }

    public static void save() {
        if (loadedFor == null) {
            return;
        }
        try {
            Files.createDirectories(DIR);
            Files.writeString(file(loadedFor), GSON.toJson(list));
        } catch (Exception e) {
            UnkClient.LOGGER.warn("Could not save waypoints", e);
        }
    }

    public static List<Waypoint> all() {
        return list;
    }

    /** Waypoints in the dimension you're in. */
    public static List<Waypoint> here() {
        String dim = WorldKey.dimension();
        List<Waypoint> out = new ArrayList<>();
        for (Waypoint w : list) {
            if (dim.equals(w.dimension)) {
                out.add(w);
            }
        }
        return out;
    }

    public static boolean shown() {
        return shown;
    }

    public static void setShown(boolean on) {
        shown = on;
    }

    public static int nextColor() {
        return COLORS[RANDOM.nextInt(COLORS.length)];
    }

    /** A new waypoint where you're standing. */
    public static Waypoint createHere(String name) {
        MinecraftClient c = MinecraftClient.getInstance();
        BlockPos p = c.player == null ? BlockPos.ORIGIN : c.player.getBlockPos();
        return new Waypoint(name, p.getX(), p.getY(), p.getZ(), WorldKey.dimension(), nextColor());
    }

    public static void add(Waypoint w) {
        list.add(w);
        save();
    }

    public static void remove(Waypoint w) {
        list.remove(w);
        save();
    }

    public static String defaultName() {
        return "Waypoint " + (list.size() + 1);
    }
}
