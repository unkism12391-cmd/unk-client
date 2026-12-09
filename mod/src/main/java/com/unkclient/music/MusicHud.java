package com.unkclient.music;

import com.unkclient.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

/**
 * Music on the HUD: the "now playing" card, and lyrics in one of three styles:
 * BOX    a panel on the right of the screen
 * SKY    big words high up in the sky, drifting slowly to stay in front of you
 * FOLLOW each line pops up in the world where you're looking, letter by letter, then floats away
 * SKY and FOLLOW are placed in 3D and projected onto the screen, so they stay put as you turn.
 */
public final class MusicHud {
    private static final int LYRIC = 0xFFFFFFFF;
    private static final int GLOW = 0x000000;
    private static final int SOFT = 0xA0A0A0;

    private static String trackKey = "";
    private static int index = -2;
    private static String current = "";
    private static String previous = "";
    private static long changedAt;
    private static long lineLengthMs = 3000;
    private static Vec3d anchor;
    private static Vec3d prevAnchor;
    private static float skyYaw = Float.NaN;
    private static long lastFrame;
    private static final Random RANDOM = new Random();

    private MusicHud() {
    }

    public static void render(DrawContext ctx, RenderTickCounter tick) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.options.hudHidden || !Music.active()) {
            index = -2;
            return;
        }
        TextRenderer font = client.textRenderer;
        if (MusicSettings.nowPlaying()) {
            nowPlaying(ctx, font);
        }
        MusicSettings.LyricsMode mode = MusicSettings.lyrics();
        if (mode == MusicSettings.LyricsMode.OFF) {
            return;
        }
        trackLine(client);
        switch (mode) {
            case BOX -> box(ctx, font);
            case SKY -> sky(ctx, font, client);
            case FOLLOW -> follow(ctx, font, client);
            default -> {
            }
        }
    }

    /* ---------- Which line we're on ---------- */

    private static void trackLine(MinecraftClient client) {
        String key = Music.state().has("key") ? Music.state().get("key").getAsString() : "";
        int i = Music.lineIndex();
        if (!key.equals(trackKey)) {
            trackKey = key;
            index = -2;
            current = "";
            previous = "";
        }
        if (i == index) {
            return;
        }
        List<Music.Line> lines = Music.lines();
        index = i;
        previous = current;
        prevAnchor = anchor;
        current = i >= 0 && i < lines.size() ? lines.get(i).text() : "";
        changedAt = System.currentTimeMillis();
        lineLengthMs = i >= 0 && i + 1 < lines.size() ? Math.max(500, lines.get(i + 1).t() - lines.get(i).t()) : 3000;

        // FOLLOW: the new line appears where you're looking right now, a few blocks out.
        Camera cam = client.gameRenderer.getCamera();
        if (cam != null && cam.isReady()) {
            Vec3d look = Vec3d.fromPolar(cam.getPitch(), cam.getYaw());
            Vec3d right = new Vec3d(-Math.cos(Math.toRadians(cam.getYaw())), 0, -Math.sin(Math.toRadians(cam.getYaw())));
            anchor = cam.getCameraPos()
                .add(look.multiply(4.5))
                .add(right.multiply((RANDOM.nextDouble() - 0.5) * 0.9))
                .add(0, 0.2 + (RANDOM.nextDouble() - 0.5) * 0.3, 0);
        }
    }

    /* ---------- Now playing card ---------- */

    private static void nowPlaying(DrawContext ctx, TextRenderer font) {
        int x = 6;
        int y = 6;
        int w = 160;
        int h = 40;
        Ui.panel(ctx, x, y, w, h);
        boolean hasCover = Music.drawCover(ctx, x + 4, y + 4, 32);
        if (!hasCover) {
            Ui.box(ctx, x + 4, y + 4, 32, 32, Ui.AVATAR);
            ctx.drawText(font, "♪", x + 17, y + 16, Ui.TEXT, false);
        }
        int tx = x + 42;
        int tw = w - 46;
        ctx.drawText(font, Ui.fit(font, Music.title(), tw), tx, y + 5, Ui.TEXT, false);
        ctx.drawText(font, Ui.fit(font, Music.artist(), tw), tx, y + 15, Ui.MUTED, false);
        long dur = Music.durationMs();
        long pos = Music.positionMs();
        ctx.fill(tx, y + 30, tx + tw, y + 32, 0x40FFFFFF);
        if (dur > 0) {
            ctx.fill(tx, y + 30, tx + (int) (tw * Math.min(1.0, (double) pos / dur)), y + 32, Ui.ACCENT_SOFT);
        }
        if (!Music.playing()) {
            ctx.drawText(font, "Paused", tx + tw - font.getWidth("Paused"), y + 15, Ui.MUTED, false);
        }
    }

    /* ---------- BOX ---------- */

    private static void box(DrawContext ctx, TextRenderer font) {
        int w = 200;
        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();
        int x = sw - w - 6;
        String status = Music.lyricsStatus();
        List<Music.Line> lines = Music.lines();
        if (!"synced".equals(status) || lines.isEmpty()) {
            String msg = switch (status) {
                case "loading" -> "Finding lyrics...";
                case "instrumental" -> "Instrumental";
                default -> "No synced lyrics for this song";
            };
            int y = sh / 2 - 10;
            Ui.panel(ctx, x, y, w, 20);
            ctx.drawText(font, msg, x + (w - font.getWidth(msg)) / 2, y + 6, Ui.MUTED, false);
            return;
        }
        // The line now, one before it and two after, each wrapped to fit.
        List<String[]> rows = new ArrayList<>();
        for (int i = index - 1; i <= index + 2; i++) {
            if (i < 0 || i >= lines.size()) {
                continue;
            }
            String text = lines.get(i).text().isEmpty() ? "♪" : lines.get(i).text();
            for (var line : font.wrapLinesWithoutLanguage(styled(text), w - 16)) {
                rows.add(new String[] {line.getString(), i == index ? "now" : (i < index ? "past" : "next")});
            }
        }
        int h = rows.size() * 11 + 18;
        int y = sh / 2 - h / 2;
        Ui.panel(ctx, x, y, w, h);
        ctx.drawText(font, "♪ Lyrics", x + 8, y + 5, Ui.ACCENT_SOFT, false);
        float fade = Math.min(1f, (System.currentTimeMillis() - changedAt) / 250f);
        int ly = y + 16;
        for (String[] row : rows) {
            int color = switch (row[1]) {
                case "now" -> withAlpha(lyricsRgb(), 0.5f + 0.5f * fade);
                case "past" -> 0x80A99BC0;
                default -> 0xB0A99BC0;
            };
            if ("now".equals(row[1])) {
                ctx.fill(x + 4, ly - 1, x + 6, ly + 9, Ui.ACCENT);
            }
            ctx.drawText(font, styled(row[0]), x + 10, ly, color, "now".equals(row[1]));
            ly += 11;
        }
    }

    /* ---------- SKY ---------- */

    private static void sky(DrawContext ctx, TextRenderer font, MinecraftClient client) {
        Camera cam = client.gameRenderer.getCamera();
        if (cam == null || !cam.isReady() || client.world == null) {
            return;
        }
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0 ? 0 : Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        // The words sit high in the sky and slowly swing round to stay in front of you.
        float target = cam.getYaw();
        if (Float.isNaN(skyYaw)) {
            skyYaw = target;
        }
        float diff = wrapDegrees(target - skyYaw);
        skyYaw += diff * (1f - (float) Math.exp(-dt * 0.9f));

        Vec3d dir = Vec3d.fromPolar(-32f, skyYaw);
        Projection p = project(cam, dir.multiply(100), ctx, client);
        if (p == null) {
            return;
        }
        float scale = clamp(p.pxPerBlock * 7f / 9f, 0.8f, 6f);
        float age = (now - changedAt) / 600f;

        if (!previous.isEmpty() && age < 1f) {
            int a = (int) ((1f - age) * 255);
            drawLines(ctx, font, previous, p.x, p.y - age * 18 * scale / 3f, scale, a, 0.85f);
        }
        if (!current.isEmpty()) {
            float in = Math.min(1f, age);
            drawLines(ctx, font, current, p.x, p.y + (1f - in) * 10, scale * (0.92f + 0.08f * in), (int) (in * 255), 1f);
            String next = nextLine();
            if (!next.isEmpty()) {
                drawLines(ctx, font, next, p.x, p.y + 14 * scale, scale * 0.55f, (int) (in * 90), 1f);
            }
        }
    }

    /* ---------- FOLLOW ---------- */

    private static void follow(DrawContext ctx, TextRenderer font, MinecraftClient client) {
        Camera cam = client.gameRenderer.getCamera();
        if (cam == null || !cam.isReady() || client.world == null) {
            return;
        }
        long now = System.currentTimeMillis();

        // The last line floats up and fades out where it was.
        float out = (now - changedAt) / 800f;
        if (!previous.isEmpty() && prevAnchor != null && out < 1f) {
            Projection pp = project(cam, prevAnchor.add(0, 0.6 * out, 0).subtract(cam.getCameraPos()), ctx, client);
            if (pp != null) {
                float s = clamp(pp.pxPerBlock * 0.3f / 9f, 0.3f, 5f) * (1f + 0.25f * out);
                drawLines(ctx, font, previous, pp.x, pp.y, s, (int) ((1f - out) * 200), 1f);
            }
        }

        if (current.isEmpty() || anchor == null) {
            return;
        }
        double bob = Math.sin(now / 650.0) * 0.04;
        Projection p = project(cam, anchor.add(0, bob, 0).subtract(cam.getCameraPos()), ctx, client);
        if (p == null) {
            return;
        }
        float scale = clamp(p.pxPerBlock * 0.3f / 9f, 0.3f, 5f);
        // Letters appear one after another across the first part of the line, each rising into place.
        long reveal = Math.max(250, Math.min(1500, lineLengthMs / 2));
        List<String> rows = wrap(font, current, 220);
        int total = current.codePointCount(0, current.length());
        int seen = 0;
        float y0 = p.y - rows.size() * 11 * scale / 2f;
        for (int r = 0; r < rows.size(); r++) {
            String row = rows.get(r);
            float rowW = font.getWidth(styled(row)) * scale;
            float cx = p.x - rowW / 2f;
            float cy = y0 + r * 11 * scale;
            for (int off = 0; off < row.length(); ) {
                int cp = row.codePointAt(off);
                String ch = new String(Character.toChars(cp));
                off += Character.charCount(cp);
                float start = total <= 1 ? 0 : (float) seen / (total - 1) * reveal;
                float t = clamp((now - changedAt - start) / 260f, 0f, 1f);
                float ease = 1f - (1f - t) * (1f - t);
                seen++;
                float w = font.getWidth(styled(ch)) * scale;
                if (t > 0f && !ch.isBlank()) {
                    int rgb = lerpColor(SOFT, lyricsRgb(), ease);
                    drawGlyph(ctx, font, ch, cx, cy + (1f - ease) * 8f * scale, scale, (int) (ease * 255), rgb);
                }
                cx += w;
            }
        }
    }

    /* ---------- 3D to screen ---------- */

    private record Projection(float x, float y, float pxPerBlock) {
    }

    /** Where a point (relative to the camera) lands on the screen, in GUI pixels. Null if it's behind you. */
    private static Projection project(Camera cam, Vec3d rel, DrawContext ctx, MinecraftClient client) {
        double yaw = Math.toRadians(cam.getYaw());
        double pitch = Math.toRadians(cam.getPitch());
        double fx = -Math.sin(yaw) * Math.cos(pitch);
        double fy = -Math.sin(pitch);
        double fz = Math.cos(yaw) * Math.cos(pitch);
        double rx = -Math.cos(yaw);
        double rz = -Math.sin(yaw);
        // up = right x forward
        double ux = -rz * fy;
        double uy = rz * fx - rx * fz;
        double uz = rx * fy;
        double cx = rel.x * rx + rel.z * rz;
        double cy = rel.x * ux + rel.y * uy + rel.z * uz;
        double cz = rel.x * fx + rel.y * fy + rel.z * fz;
        if (cz < 0.3) {
            return null;
        }
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        double fov = client.options.getFov().getValue();
        double focal = (h / 2.0) / Math.tan(Math.toRadians(fov) / 2.0);
        return new Projection((float) (w / 2.0 + cx / cz * focal), (float) (h / 2.0 - cy / cz * focal), (float) (focal / cz));
    }

    /* ---------- Drawing helpers ---------- */

    private static void drawLines(DrawContext ctx, TextRenderer font, String text, float x, float y, float scale, int alpha, float bright) {
        if (alpha < 8) {
            return;
        }
        List<String> rows = wrap(font, text, Math.max(80, (int) (ctx.getScaledWindowWidth() * 0.8f / scale)));
        float top = y - rows.size() * 11 * scale / 2f;
        for (int i = 0; i < rows.size(); i++) {
            String row = rows.get(i);
            float rowY = top + i * 11 * scale;
            float rowX = x - font.getWidth(styled(row)) * scale / 2f;
            drawGlyph(ctx, font, row, rowX, rowY, scale, alpha, lerpColor(SOFT, lyricsRgb(), bright));
        }
    }

    /** Text with a dark outline (like vanilla glowing signs), so it reads on both bright sky and dark caves. */
    private static void drawGlyph(DrawContext ctx, TextRenderer font, String text, float x, float y, float scale, int alpha, int rgb) {
        if (alpha < 8) {
            return;
        }
        int glow = withAlpha(GLOW, alpha / 255f * 0.55f);
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(scale, scale);
        Text styledText = styled(text);
        ctx.drawText(font, styledText, -1, 0, glow, false);
        ctx.drawText(font, styledText, 1, 0, glow, false);
        ctx.drawText(font, styledText, 0, -1, glow, false);
        ctx.drawText(font, styledText, 0, 1, glow, false);
        ctx.drawText(font, styledText, 0, 0, withAlpha(rgb, alpha / 255f), false);
        m.popMatrix();
    }

    private static List<String> wrap(TextRenderer font, String text, int width) {
        List<String> rows = new ArrayList<>();
        StringBuilder row = new StringBuilder();
        for (String word : text.split(" ")) {
            String trial = row.isEmpty() ? word : row + " " + word;
            if (font.getWidth(styled(trial)) > width && !row.isEmpty()) {
                rows.add(row.toString());
                row = new StringBuilder(word);
            } else {
                row = new StringBuilder(trial);
            }
        }
        if (!row.isEmpty()) {
            rows.add(row.toString());
        }
        return rows;
    }

    /** Lyrics text in the chosen font. */
    private static Text styled(String s) {
        return MusicSettings.lyricsText(s);
    }

    private static int lyricsRgb() {
        return MusicSettings.lyricsColor() & 0xFFFFFF;
    }

    private static String nextLine() {
        List<Music.Line> lines = Music.lines();
        return index + 1 >= 0 && index + 1 < lines.size() ? lines.get(index + 1).text() : "";
    }

    private static int withAlpha(int rgb, float alpha) {
        int a = (int) (clamp(alpha, 0f, 1f) * 255);
        return Math.max(a, 0) << 24 | (rgb & 0xFFFFFF);
    }

    private static int lerpColor(int a, int b, float t) {
        int r = (int) (((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = (int) (((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = (int) ((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return r << 16 | g << 8 | bl;
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static float wrapDegrees(float d) {
        d %= 360f;
        if (d >= 180f) {
            d -= 360f;
        }
        if (d < -180f) {
            d += 360f;
        }
        return d;
    }
}
