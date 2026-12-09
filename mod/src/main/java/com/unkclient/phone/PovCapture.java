package com.unkclient.phone;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.unkclient.UnkClient;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.Iterator;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;

/**
 * Your POV for calls: only the world as your character sees it. Grabbed right after the world
 * is drawn and before any HUD, chat, inventory, menu or phone goes on top, so none of that
 * ever reaches your friend.
 *
 * The GPU copies the frame into a buffer; the render thread only copies the raw bytes out, and a
 * background thread shrinks, flips and JPEG-encodes it before handing it to the launcher.
 */
public final class PovCapture {
    private static final long FRAME_MS = 66; // about 15 frames a second
    private static final int MAX_WIDTH = 960;
    private static final float QUALITY = 0.72f;

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "UNK Phone POV encoder");
        t.setDaemon(true);
        return t;
    });

    private static GpuBuffer buffer;
    private static long bufferSize;
    private static boolean copying;
    private static volatile boolean encoding;
    private static long lastFrameAt;
    private static boolean failed;

    private PovCapture() {
    }

    /** True while you're in a call and sharing your POV. */
    private static boolean sharing() {
        JsonObject call = PhoneBridge.obj(PhoneBridge.state(), "call");
        return call != null && "active".equals(PhoneBridge.str(call, "state")) && PhoneBridge.bool(call, "pov");
    }

    /** Called every frame between drawing the world and drawing the GUI. */
    public static void afterWorld(MinecraftClient client) {
        if (failed || client.world == null || !PhoneBridge.connected() || !sharing()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (copying || encoding || now - lastFrameAt < FRAME_MS) {
            return;
        }
        lastFrameAt = now;
        try {
            capture(client.getFramebuffer());
        } catch (Throwable t) {
            failed = true; // don't spam errors every frame; sharing just stops
            copying = false;
            UnkClient.LOGGER.error("UNK Phone: POV capture failed, turning it off for this session", t);
        }
    }

    private static void capture(Framebuffer framebuffer) {
        GpuTexture texture = framebuffer.getColorAttachment();
        if (texture == null) {
            return;
        }
        int w = framebuffer.textureWidth;
        int h = framebuffer.textureHeight;
        int pixel = texture.getFormat().pixelSize();
        long size = (long) w * h * pixel;
        if (pixel < 3 || size <= 0 || size > Integer.MAX_VALUE) {
            return;
        }
        GpuDevice device = RenderSystem.getDevice();
        if (buffer == null || buffer.isClosed() || bufferSize != size) {
            if (buffer != null && !buffer.isClosed()) {
                buffer.close();
            }
            buffer = device.createBuffer(() -> "UNK Phone POV", GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, size);
            bufferSize = size;
        }
        GpuBuffer target = buffer;
        CommandEncoder encoder = device.createCommandEncoder();
        copying = true;
        encoder.copyTextureToBuffer(texture, target, 0L, () -> {
            try (GpuBuffer.MappedView view = encoder.mapBuffer(target, true, false)) {
                ByteBuffer data = view.data();
                byte[] raw = new byte[(int) size];
                data.get(0, raw);
                encoding = true;
                WORKER.execute(() -> {
                    try {
                        byte[] jpeg = encode(raw, w, h, pixel);
                        if (jpeg != null) {
                            PhoneBridge.sendPov(jpeg);
                        }
                    } catch (Throwable t) {
                        UnkClient.LOGGER.warn("UNK Phone: could not encode a POV frame", t);
                    } finally {
                        encoding = false;
                    }
                });
            } catch (Throwable t) {
                UnkClient.LOGGER.warn("UNK Phone: could not read a POV frame", t);
            } finally {
                copying = false;
            }
        }, 0);
    }

    /** Shrinks the frame to at most 960 wide, flips it the right way up and makes a JPEG. */
    private static byte[] encode(byte[] raw, int w, int h, int pixel) throws Exception {
        int step = Math.max(1, (w + MAX_WIDTH - 1) / MAX_WIDTH);
        int ow = w / step;
        int oh = h / step;
        int[] rgb = new int[ow * oh];
        for (int y = 0; y < oh; y++) {
            int srcRow = (h - 1 - y * step) * w; // the GPU stores rows bottom to top
            int out = y * ow;
            for (int x = 0; x < ow; x++) {
                int i = (srcRow + x * step) * pixel;
                rgb[out + x] = (raw[i] & 0xFF) << 16 | (raw[i + 1] & 0xFF) << 8 | (raw[i + 2] & 0xFF);
            }
        }
        BufferedImage image = new BufferedImage(ow, oh, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, ow, oh, rgb, 0, ow);

        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            return null;
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(64 * 1024);
        try (MemoryCacheImageOutputStream out = new MemoryCacheImageOutputStream(bytes)) {
            writer.setOutput(out);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(QUALITY);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }
}
