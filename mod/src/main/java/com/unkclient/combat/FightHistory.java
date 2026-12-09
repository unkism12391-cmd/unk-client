package com.unkclient.combat;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.unkclient.UnkClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

/** Every fight you've had (newest first), saved in config/unkclient/fights.json, plus this session's. */
public final class FightHistory {
    private static final Gson GSON = new GsonBuilder().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("unkclient/fights.json");
    private static final int KEEP = 500;

    private static List<Fight> all = new ArrayList<>();
    private static final List<Fight> session = new ArrayList<>();
    private static boolean loaded;

    private FightHistory() {
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        try {
            if (Files.exists(FILE)) {
                List<Fight> l = GSON.fromJson(Files.readString(FILE), new TypeToken<List<Fight>>() { }.getType());
                if (l != null) {
                    all = new ArrayList<>(l);
                }
            }
        } catch (Exception e) {
            UnkClient.LOGGER.warn("Could not read fights.json", e);
        }
    }

    public static void add(Fight f) {
        load();
        all.add(0, f);
        session.add(0, f);
        while (all.size() > KEEP) {
            all.remove(all.size() - 1);
        }
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(all));
        } catch (Exception e) {
            UnkClient.LOGGER.warn("Could not save fights.json", e);
        }
    }

    public static List<Fight> all() {
        load();
        return all;
    }

    public static List<Fight> session() {
        return session;
    }

    /** Totals over a list of fights. */
    public record Totals(int fights, int wins, int losses, int hits, int misses, float dealt, float taken, int bestStreak) {
        public int accuracy() {
            return hits + misses == 0 ? 0 : Math.round(100f * hits / (hits + misses));
        }

        public String kd() {
            return losses == 0 ? String.valueOf(wins) : String.format("%.2f", (float) wins / losses);
        }
    }

    public static Totals totals(List<Fight> list) {
        int w = 0;
        int l = 0;
        int h = 0;
        int m = 0;
        float d = 0;
        float t = 0;
        int streak = 0;
        int best = 0;
        // Oldest first, for streaks.
        for (int i = list.size() - 1; i >= 0; i--) {
            Fight f = list.get(i);
            if (f.result == Fight.Result.WIN) {
                w++;
                streak++;
                best = Math.max(best, streak);
            } else if (f.result == Fight.Result.LOSS) {
                l++;
                streak = 0;
            }
            h += f.hits;
            m += f.misses;
            d += f.damageDealt;
            t += f.damageTaken;
        }
        return new Totals(list.size(), w, l, h, m, d, t, best);
    }
}
