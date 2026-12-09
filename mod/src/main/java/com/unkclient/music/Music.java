package com.unkclient.music;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.unkclient.UnkClient;
import com.unkclient.phone.PhoneBridge;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.LockSupport;
import javax.imageio.ImageIO;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * What's playing in Spotify or Apple Music, from the launcher (which reads Windows' media
 * controls and looks up synced lyrics). Polled in the background; drawn by MusicHud and the
 * Music category of the UNK menu.
 */
public final class Music {
    public record Line(long t, String text) {
    }

    private static final Identifier COVER = Identifier.of("unkclient", "music_cover");
    private static final long POLL_MS = 500;
    private static final long LEAD_MS = 150; // show a line a touch early, it reads better

    private static volatile JsonObject state = new JsonObject();
    private static volatile long receivedAt;
    private static volatile String lyricsKey = "";
    private static volatile List<Line> lines = List.of();
    private static volatile String coverKey = "";
    private static volatile int[] pendingCover;
    private static volatile int pendingW;
    private static volatile int pendingH;
    private static NativeImageBackedTexture coverTexture;
    private static int coverW;
    private static int coverH;
    private static boolean coverReady;

    private Music() {
    }

    public static void start() {
        if (!PhoneBridge.available()) {
            return;
        }
        Thread t = new Thread(Music::loop, "UNK Music");
        t.setDaemon(true);
        t.start();
    }

    private static void loop() {
        while (true) {
            try {
                poll();
            } catch (Throwable e) {
                UnkClient.LOGGER.debug("UNK Music poll failed", e);
            }
            LockSupport.parkNanos(Duration.ofMillis(POLL_MS).toNanos());
        }
    }

    private static void poll() throws Exception {
        byte[] body = PhoneBridge.get("/music");
        if (body == null) {
            return;
        }
        JsonElement parsed = JsonParser.parseString(new String(body, StandardCharsets.UTF_8));
        if (!parsed.isJsonObject()) {
            return;
        }
        JsonObject s = parsed.getAsJsonObject();
        String key = PhoneBridge.str(s, "key");
        String status = PhoneBridge.str(s, "lyricsStatus");
        if (!(key + "|" + status).equals(lyricsKey)) {
            List<Line> parsedLines = new ArrayList<>();
            for (JsonElement e : PhoneBridge.arr(s, "lyrics")) {
                if (e.isJsonObject()) {
                    parsedLines.add(new Line(PhoneBridge.num(e.getAsJsonObject(), "t"), PhoneBridge.str(e.getAsJsonObject(), "text")));
                }
            }
            lines = List.copyOf(parsedLines);
            lyricsKey = key + "|" + status;
        }
        s.remove("lyrics"); // kept parsed in `lines`
        state = s;
        receivedAt = System.currentTimeMillis();
        if (PhoneBridge.bool(s, "hasCover") && !key.equals(coverKey)) {
            coverKey = key;
            byte[] img = PhoneBridge.get("/music/cover");
            BufferedImage decoded = img == null ? null : ImageIO.read(new ByteArrayInputStream(img));
            if (decoded != null) {
                int w = decoded.getWidth();
                int h = decoded.getHeight();
                pendingCover = decoded.getRGB(0, 0, w, h, null, 0, w);
                pendingW = w;
                pendingH = h;
            }
        } else if (!PhoneBridge.bool(s, "hasCover")) {
            coverKey = "";
            coverReady = false;
        }
    }

    /* ---------- Reading the state ---------- */

    public static boolean active() {
        return PhoneBridge.connected() && PhoneBridge.bool(state, "active") && System.currentTimeMillis() - receivedAt < 5000;
    }

    public static JsonObject state() {
        return state;
    }

    public static String title() {
        return PhoneBridge.str(state, "title");
    }

    public static String artist() {
        return PhoneBridge.str(state, "artist");
    }

    public static String app() {
        return PhoneBridge.str(state, "app");
    }

    public static boolean playing() {
        return PhoneBridge.bool(state, "playing");
    }

    public static long durationMs() {
        return PhoneBridge.num(state, "durationMs");
    }

    public static String lyricsStatus() {
        return PhoneBridge.str(state, "lyricsStatus");
    }

    public static List<Line> lines() {
        return lines;
    }

    /** Where the song is now, worked out from the last position the app reported. */
    public static long positionMs() {
        long pos = PhoneBridge.num(state, "positionMs");
        if (playing()) {
            pos += Math.max(0, System.currentTimeMillis() - PhoneBridge.num(state, "updatedAt"));
        }
        long dur = durationMs();
        return dur > 0 ? Math.min(pos, dur) : pos;
    }

    /** Index of the lyric line being sung now, or -1 before the first one. */
    public static int lineIndex() {
        List<Line> l = lines;
        long pos = positionMs() + LEAD_MS;
        int lo = 0;
        int hi = l.size() - 1;
        int found = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (l.get(mid).t() <= pos) {
                found = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return found;
    }

    public static void command(String cmd) {
        PhoneBridge.action("music", "cmd", cmd);
    }

    /* ---------- Album cover ---------- */

    /** Draws the cover in a square. Returns false if there isn't one. */
    public static boolean drawCover(DrawContext ctx, int x, int y, int size) {
        uploadCover();
        if (!coverReady || coverKey.isEmpty()) {
            return false;
        }
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, COVER, x, y, 0, 0, size, size, coverW, coverH, coverW, coverH);
        return true;
    }

    private static void uploadCover() {
        int[] px = pendingCover;
        if (px == null) {
            return;
        }
        pendingCover = null;
        int w = pendingW;
        int h = pendingH;
        MinecraftClient client = MinecraftClient.getInstance();
        if (coverTexture == null || coverW != w || coverH != h) {
            if (coverTexture != null) {
                client.getTextureManager().destroyTexture(COVER);
            }
            coverTexture = new NativeImageBackedTexture(() -> "UNK music cover", new NativeImage(w, h, false));
            coverW = w;
            coverH = h;
            client.getTextureManager().registerTexture(COVER, coverTexture);
        }
        NativeImage image = coverTexture.getImage();
        if (image == null) {
            return;
        }
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                image.setColorArgb(x, y, px[y * w + x] | 0xFF000000);
            }
        }
        coverTexture.upload();
        coverReady = true;
    }

    public static String time(long ms) {
        long s = Math.max(0, ms / 1000);
        return s / 60 + ":" + String.format("%02d", s % 60);
    }
}
