package com.unkclient.phone;

import com.unkclient.UnkClient;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.time.Duration;
import java.util.concurrent.locks.LockSupport;
import javax.imageio.ImageIO;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Shows a friend's POV inside Minecraft. The launcher's phone turns their video into JPEG frames;
 * a background thread fetches and decodes them while something is drawing the feed, and the
 * render thread uploads the newest one into a texture.
 */
public final class PovFeed {
    private static final Identifier TEXTURE = Identifier.of("unkclient", "pov_feed");
    private static final long WANTED_FOR_MS = 1000;
    private static final long FRAME_MS = 80;

    private static volatile long wantedAt;
    private static volatile Decoded pending;
    private static Thread worker;
    private static NativeImageBackedTexture texture;
    private static int texW;
    private static int texH;
    private static long lastFrameAt;

    private record Decoded(int width, int height, int[] argb) {
    }

    private PovFeed() {
    }

    private static synchronized void ensureWorker() {
        if (worker != null) {
            return;
        }
        worker = new Thread(PovFeed::loop, "UNK Phone POV");
        worker.setDaemon(true);
        worker.start();
    }

    private static void loop() {
        long seq = 0;
        while (true) {
            if (System.currentTimeMillis() - wantedAt > WANTED_FOR_MS) {
                LockSupport.parkNanos(Duration.ofMillis(250).toNanos());
                continue;
            }
            PhoneBridge.Frame frame = PhoneBridge.frame(seq);
            if (frame != null) {
                seq = frame.seq();
                try {
                    BufferedImage img = ImageIO.read(new ByteArrayInputStream(frame.jpeg()));
                    if (img != null) {
                        int w = img.getWidth();
                        int h = img.getHeight();
                        pending = new Decoded(w, h, img.getRGB(0, 0, w, h, null, 0, w));
                    }
                } catch (Throwable t) {
                    UnkClient.LOGGER.warn("UNK Phone: could not decode a POV frame", t);
                }
            }
            LockSupport.parkNanos(Duration.ofMillis(FRAME_MS).toNanos());
        }
    }

    /** Draws the newest frame fitted into the box. Returns false if there's no picture yet. */
    public static boolean draw(DrawContext ctx, int x, int y, int w, int h) {
        wantedAt = System.currentTimeMillis();
        ensureWorker();
        upload();
        if (texture == null || System.currentTimeMillis() - lastFrameAt > 5000) {
            return false;
        }
        float scale = Math.min((float) w / texW, (float) h / texH);
        int dw = Math.max(1, Math.round(texW * scale));
        int dh = Math.max(1, Math.round(texH * scale));
        int dx = x + (w - dw) / 2;
        int dy = y + (h - dh) / 2;
        ctx.fill(x, y, x + w, y + h, 0xFF000000);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, TEXTURE, dx, dy, 0, 0, dw, dh, texW, texH, texW, texH);
        return true;
    }

    private static void upload() {
        Decoded d = pending;
        if (d == null) {
            return;
        }
        pending = null;
        MinecraftClient client = MinecraftClient.getInstance();
        if (texture == null || texW != d.width() || texH != d.height()) {
            if (texture != null) {
                client.getTextureManager().destroyTexture(TEXTURE);
            }
            texture = new NativeImageBackedTexture(() -> "UNK Phone POV", new NativeImage(d.width(), d.height(), false));
            texW = d.width();
            texH = d.height();
            client.getTextureManager().registerTexture(TEXTURE, texture);
        }
        NativeImage image = texture.getImage();
        if (image == null) {
            return;
        }
        int[] px = d.argb();
        for (int py = 0; py < texH; py++) {
            int row = py * texW;
            for (int pxX = 0; pxX < texW; pxX++) {
                image.setColorArgb(pxX, py, px[row + pxX] | 0xFF000000);
            }
        }
        texture.upload();
        lastFrameAt = System.currentTimeMillis();
    }
}
