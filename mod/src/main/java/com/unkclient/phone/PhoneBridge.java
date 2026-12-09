package com.unkclient.phone;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.unkclient.UnkClient;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.locks.LockSupport;

/**
 * Talks to UNK Phone in the launcher over 127.0.0.1. The launcher starts the game with
 * -Dunk.bridge=port:token, so this only works when the game is launched from UNK Client.
 * The launcher does the real work (friends, chat, voice, POV); this mirrors its state.
 */
public final class PhoneBridge {
    private static final long FAST_MS = 250;
    private static final long SLOW_MS = 1000;
    private static final long STALE_MS = 4000;

    private static HttpClient http;
    private static String base;
    private static String token;
    private static Thread poller;
    private static volatile JsonObject state = new JsonObject();
    private static volatile long lastOk;
    private static volatile long fastUntil;

    private PhoneBridge() {
    }

    public static void start() {
        String arg = System.getProperty("unk.bridge", "");
        int colon = arg.indexOf(':');
        if (colon <= 0) {
            UnkClient.LOGGER.info("UNK Phone: game not started from UNK Client, friends and calls are off");
            return;
        }
        try {
            int port = Integer.parseInt(arg.substring(0, colon));
            base = "http://127.0.0.1:" + port;
            token = arg.substring(colon + 1);
        } catch (NumberFormatException e) {
            return;
        }
        http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        poller = new Thread(PhoneBridge::loop, "UNK Phone bridge");
        poller.setDaemon(true);
        poller.start();
    }

    /** True when the game was launched from UNK Client, so the phone can work at all. */
    public static boolean available() {
        return base != null;
    }

    /** True when the launcher answered recently and its phone is up. */
    public static boolean connected() {
        return System.currentTimeMillis() - lastOk < STALE_MS && bool(state, "ready");
    }

    public static JsonObject state() {
        return state;
    }

    /** Poll quickly for a while, used while a phone screen is open. */
    public static void keepFast() {
        fastUntil = System.currentTimeMillis() + 1500;
    }

    private static void loop() {
        while (true) {
            poll();
            boolean fast = System.currentTimeMillis() < fastUntil || state.has("call") && !state.get("call").isJsonNull();
            LockSupport.parkNanos(Duration.ofMillis(fast ? FAST_MS : SLOW_MS).toNanos());
        }
    }

    private static void poll() {
        try {
            HttpResponse<String> res = http.send(request("/state").timeout(Duration.ofSeconds(2)).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 200) {
                JsonElement parsed = JsonParser.parseString(res.body());
                if (parsed.isJsonObject()) {
                    state = parsed.getAsJsonObject();
                    lastOk = System.currentTimeMillis();
                }
            }
        } catch (Exception ignored) {
            // The launcher may be busy or closed; the next poll tries again.
        }
    }

    /** Asks the launcher's phone to do something, like send a message or answer a call. */
    public static void action(JsonObject action) {
        if (base == null) {
            return;
        }
        HttpRequest req = request("/action")
            .timeout(Duration.ofSeconds(3))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(action.toString(), StandardCharsets.UTF_8))
            .build();
        http.sendAsync(req, HttpResponse.BodyHandlers.discarding()).whenComplete((r, e) -> {
            keepFast();
            if (poller != null) {
                LockSupport.unpark(poller);
            }
        });
    }

    public static void action(String type) {
        JsonObject a = new JsonObject();
        a.addProperty("type", type);
        action(a);
    }

    public static void action(String type, String key, String value) {
        JsonObject a = new JsonObject();
        a.addProperty("type", type);
        a.addProperty(key, value);
        action(a);
    }

    /** POSTs JSON to the launcher and hands back its JSON answer (or an {"error": ...} object), off the game thread. */
    public static java.util.concurrent.CompletableFuture<JsonObject> ask(String path, JsonObject body, Duration timeout) {
        if (base == null) {
            JsonObject err = new JsonObject();
            err.addProperty("error", "Start Minecraft from UNK Client to use this.");
            return java.util.concurrent.CompletableFuture.completedFuture(err);
        }
        HttpRequest req = request(path)
            .timeout(timeout)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
            .build();
        return http.sendAsync(req, HttpResponse.BodyHandlers.ofString()).handle((res, e) -> {
            if (e == null && res != null) {
                try {
                    JsonElement parsed = JsonParser.parseString(res.body());
                    if (parsed.isJsonObject()) {
                        return parsed.getAsJsonObject();
                    }
                } catch (RuntimeException ignored) {
                    // falls through to the error below
                }
            }
            JsonObject err = new JsonObject();
            err.addProperty("error", e != null ? "UNK Client didn't answer in time. Try again." : "Something went wrong. Try again.");
            return err;
        });
    }

    private static volatile boolean povInFlight;

    /** Sends one frame of your POV to the launcher, which puts it on the call. Drops it if the last one is still on its way. */
    public static void sendPov(byte[] jpeg) {
        if (base == null || povInFlight) {
            return;
        }
        povInFlight = true;
        HttpRequest req = request("/pov")
            .timeout(Duration.ofSeconds(2))
            .header("Content-Type", "image/jpeg")
            .POST(HttpRequest.BodyPublishers.ofByteArray(jpeg))
            .build();
        http.sendAsync(req, HttpResponse.BodyHandlers.discarding()).whenComplete((r, e) -> povInFlight = false);
    }

    /** The newest frame of a friend's POV as JPEG bytes, or null if there's nothing newer than {@code since}. */
    public static Frame frame(long since) {
        if (base == null) {
            return null;
        }
        try {
            HttpResponse<byte[]> res = http.send(request("/frame?since=" + since).timeout(Duration.ofSeconds(2)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() != 200) {
                return null;
            }
            long seq = res.headers().firstValueAsLong("X-Frame-Seq").orElse(since + 1);
            return new Frame(seq, res.body());
        } catch (Exception e) {
            return null;
        }
    }

    public record Frame(long seq, byte[] jpeg) {
    }

    /** A GET to the launcher that may take a while (it talks to the internet), parsed as JSON, off the game thread. */
    public static java.util.concurrent.CompletableFuture<JsonObject> getJson(String path, Duration timeout) {
        if (base == null) {
            JsonObject err = new JsonObject();
            err.addProperty("error", "Start Minecraft from UNK Client to use this.");
            return java.util.concurrent.CompletableFuture.completedFuture(err);
        }
        return http.sendAsync(request(path).timeout(timeout).GET().build(), HttpResponse.BodyHandlers.ofString()).handle((res, e) -> {
            try {
                if (e == null && res != null && res.statusCode() == 200) {
                    JsonElement parsed = JsonParser.parseString(res.body());
                    if (parsed.isJsonObject()) {
                        return parsed.getAsJsonObject();
                    }
                }
            } catch (RuntimeException ignored) {
                // falls through to the error below
            }
            JsonObject err = new JsonObject();
            err.addProperty("error", "Couldn't load it. Try again.");
            return err;
        });
    }

    /** A GET to the launcher. Returns the body, or null if it failed or had nothing (204). */
    public static byte[] get(String path) {
        if (base == null) {
            return null;
        }
        try {
            HttpResponse<byte[]> res = http.send(request(path).timeout(Duration.ofSeconds(3)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
            return res.statusCode() == 200 ? res.body() : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(base + path)).header("X-Unk-Token", token);
    }

    /* Small helpers for reading the state JSON safely. */

    public static String str(JsonObject o, String key) {
        JsonElement e = o == null ? null : o.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsString() : "";
    }

    public static boolean bool(JsonObject o, String key) {
        JsonElement e = o == null ? null : o.get(key);
        return e != null && e.isJsonPrimitive() && e.getAsBoolean();
    }

    public static long num(JsonObject o, String key) {
        JsonElement e = o == null ? null : o.get(key);
        try {
            return e != null && e.isJsonPrimitive() ? e.getAsLong() : 0L;
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    public static JsonObject obj(JsonObject o, String key) {
        JsonElement e = o == null ? null : o.get(key);
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
    }

    public static JsonArray arr(JsonObject o, String key) {
        JsonElement e = o == null ? null : o.get(key);
        return e != null && e.isJsonArray() ? e.getAsJsonArray() : new JsonArray();
    }
}
