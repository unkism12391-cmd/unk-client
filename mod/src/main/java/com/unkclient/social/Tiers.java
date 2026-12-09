package com.unkclient.social;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * PvP tier lists: looks players up on MCTiers, PvPTiers and SubTiers (by name) and caches the
 * answers. Lookups run in the background, a few at a time, so the sites aren't flooded.
 */
public final class Tiers {
    public enum System {
        MCTIERS("MCTiers", "https://mctiers.io/api/search_profile/"),
        PVPTIERS("PvPTiers", "https://pvptiers.com/api/search_profile/"),
        SUBTIERS("SubTiers", "https://subtiers.net/api/v2/profile/by-name/");

        public final String label;
        final String url;

        System(String label, String url) {
            this.label = label;
            this.url = url;
        }
    }

    /** One mode's tier: 1 (best) to 5, high or low, maybe retired. */
    public record Rank(String mode, int tier, boolean high, boolean retired) {
        /** E.g. "HT3", or "RLT2" if retired. */
        public String label() {
            return (retired ? "R" : "") + (high ? "HT" : "LT") + tier;
        }

        /** Smaller is better: HT1 = 2, LT1 = 3, HT2 = 4... */
        int score() {
            return tier * 2 + (high ? 0 : 1);
        }

        /** Gold for tier 1, silver, bronze, then gray. */
        public int color() {
            return switch (tier) {
                case 1 -> 0xFFFFD700;
                case 2 -> 0xFFC0D0E0;
                case 3 -> 0xFFE08040;
                case 4 -> 0xFF7FBF7F;
                default -> 0xFFA0A0A0;
            };
        }
    }

    /** What we know about a player on one system. */
    public static final class Result {
        public final boolean found;
        public final Map<String, Rank> ranks;

        Result(boolean found, Map<String, Rank> ranks) {
            this.found = found;
            this.ranks = ranks;
        }

        /** The best tier, optionally ignoring retired ones. */
        public Rank best(boolean includeRetired) {
            Rank best = null;
            for (Rank r : ranks.values()) {
                if (r.retired() && !includeRetired) {
                    continue;
                }
                if (best == null || r.score() < best.score()) {
                    best = r;
                }
            }
            return best;
        }
    }

    private static final long KEEP_MS = 15 * 60_000;
    private static final long RETRY_MS = 60_000;
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static final ExecutorService POOL = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "UNK tier lookups");
        t.setDaemon(true);
        return t;
    });
    private static final Map<String, Result> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Long> FETCHED_AT = new ConcurrentHashMap<>();
    private static final AtomicInteger IN_FLIGHT = new AtomicInteger();

    private Tiers() {
    }

    private static String key(System s, String name) {
        return s.name() + "|" + name.toLowerCase(java.util.Locale.ROOT);
    }

    /** The cached result, or null while it's being looked up (and starts a lookup if needed). */
    public static Result get(System s, String name) {
        String k = key(s, name);
        Result r = CACHE.get(k);
        Long at = FETCHED_AT.get(k);
        long now = java.lang.System.currentTimeMillis();
        boolean stale = at == null || now - at > (r == null ? RETRY_MS : KEEP_MS);
        if (stale && IN_FLIGHT.get() < 6) {
            FETCHED_AT.put(k, now);
            IN_FLIGHT.incrementAndGet();
            POOL.execute(() -> {
                try {
                    Result fetched = fetch(s, name);
                    if (fetched != null) {
                        CACHE.put(k, fetched);
                    }
                } finally {
                    IN_FLIGHT.decrementAndGet();
                }
            });
        }
        return r;
    }

    /** Looks someone up on every system at once, for the search screen. Blocks; call off the render thread. */
    public static Map<System, Result> searchAll(String name) {
        Map<System, Result> out = new LinkedHashMap<>();
        for (System s : System.values()) {
            Result r = fetch(s, name);
            out.put(s, r);
            if (r != null) {
                CACHE.put(key(s, name), r);
                FETCHED_AT.put(key(s, name), java.lang.System.currentTimeMillis());
            }
        }
        return out;
    }

    /** Null if the site couldn't be reached (try again later); found=false if the player isn't listed. */
    static Result fetch(System s, String name) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(s.url + URLEncoder.encode(name, StandardCharsets.UTF_8)))
                .timeout(Duration.ofSeconds(8))
                .header("User-Agent", "UNK Client")
                .GET().build();
            HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 404) {
                return new Result(false, Map.of());
            }
            if (res.statusCode() != 200) {
                return null;
            }
            JsonElement parsed = JsonParser.parseString(res.body());
            if (!parsed.isJsonObject()) {
                return new Result(false, Map.of());
            }
            JsonObject root = parsed.getAsJsonObject();
            Map<String, Rank> ranks = new LinkedHashMap<>();
            if (root.has("rankings") && root.get("rankings").isJsonObject()) {
                for (var e : root.getAsJsonObject("rankings").entrySet()) {
                    if (!e.getValue().isJsonObject()) {
                        continue;
                    }
                    JsonObject o = e.getValue().getAsJsonObject();
                    int tier = o.has("tier") ? o.get("tier").getAsInt() : 0;
                    if (tier <= 0) {
                        continue;
                    }
                    boolean high = o.has("pos") && o.get("pos").getAsInt() == 0;
                    boolean retired = o.has("retired") && o.get("retired").getAsBoolean();
                    ranks.put(e.getKey(), new Rank(e.getKey(), tier, high, retired));
                }
            }
            return new Result(true, ranks);
        } catch (Exception e) {
            return null;
        }
    }

    /** "neth_pot" to "Neth Pot". */
    public static String modeName(String mode) {
        List<String> parts = new ArrayList<>();
        for (String p : mode.split("_")) {
            if (!p.isEmpty()) {
                parts.add(Character.toUpperCase(p.charAt(0)) + p.substring(1));
            }
        }
        return String.join(" ", parts);
    }
}
