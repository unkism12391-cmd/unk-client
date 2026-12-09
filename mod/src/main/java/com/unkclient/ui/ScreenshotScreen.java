package com.unkclient.ui;

import com.google.gson.JsonObject;
import com.unkclient.phone.PhoneBridge;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Screenshot manager: your screenshots as a grid of thumbnails, newest first. Click one to see it
 * big, then copy it to the clipboard, show it in its folder, or move it to the Recycle Bin.
 */
public class ScreenshotScreen extends Screen {
    private static final int THUMB_W = 128;
    private static final int THUMB_H = 72;

    private record Thumb(Identifier id, int w, int h) {
    }

    private final Screen parent;
    private final List<Path> files = new ArrayList<>();
    private final Map<String, Thumb> thumbs = new HashMap<>();
    private final Map<String, Boolean> loading = new HashMap<>();
    private int page;
    private int cols;
    private int rows;
    private int gx;
    private int gy;
    private Path open;
    private String note = "";

    public ScreenshotScreen(Screen parent) {
        super(Text.literal("Screenshots"));
        this.parent = parent;
        Path dir = MinecraftClient.getInstance().runDirectory.toPath().resolve("screenshots");
        try (Stream<Path> s = Files.exists(dir) ? Files.list(dir) : Stream.empty()) {
            s.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".png"))
                .sorted((a, b) -> Long.compare(b.toFile().lastModified(), a.toFile().lastModified()))
                .forEach(files::add);
        } catch (Exception ignored) {
            // no screenshots folder yet
        }
    }

    private int perPage() {
        return cols * rows;
    }

    @Override
    protected void init() {
        cols = Math.max(1, (this.width - 20) / (THUMB_W + 6));
        rows = Math.max(1, (this.height - 30 - 60) / (THUMB_H + 6));
        gx = (this.width - cols * (THUMB_W + 6)) / 2;
        gy = 28;
        int by = this.height - 52;
        if (open == null) {
            int pages = Math.max(1, (files.size() + perPage() - 1) / perPage());
            page = Math.min(page, pages - 1);
            UnkButton prev = new UnkButton(this.width / 2 - 104, by, 100, 20, "< Newer", UnkButton.Style.PLAIN, () -> turn(-1));
            UnkButton next = new UnkButton(this.width / 2 + 4, by, 100, 20, "Older >", UnkButton.Style.PLAIN, () -> turn(1));
            prev.active = page > 0;
            next.active = page < pages - 1;
            this.addDrawableChild(prev);
            this.addDrawableChild(next);
        } else {
            int bw = 90;
            int x = this.width / 2 - (bw * 4 + 12) / 2;
            this.addDrawableChild(new UnkButton(x, by, bw, 20, "Back", UnkButton.Style.PLAIN, () -> {
                open = null;
                note = "";
                this.clearAndInit();
            }));
            this.addDrawableChild(new UnkButton(x + bw + 4, by, bw, 20, "Copy", UnkButton.Style.ACCENT, () -> shotAction("shotCopy", "Copied to clipboard.")));
            this.addDrawableChild(new UnkButton(x + (bw + 4) * 2, by, bw, 20, "Show in Folder", UnkButton.Style.PLAIN, () -> shotAction("shotReveal", "")));
            this.addDrawableChild(new UnkButton(x + (bw + 4) * 3, by, bw, 20, "Delete", UnkButton.Style.RED, () -> {
                shotAction("shotTrash", "Moved to the Recycle Bin.");
                files.remove(open);
                forget(open);
                open = null;
                this.clearAndInit();
            }));
        }
        this.addDrawableChild(new UnkButton(this.width / 2 - 100, this.height - 27, 200, 20, ScreenTexts.DONE.getString(), UnkButton.Style.PLAIN, this::close));
    }

    private void shotAction(String type, String done) {
        if (!PhoneBridge.available()) {
            note = "Start Minecraft from UNK Client to use this.";
            return;
        }
        JsonObject a = new JsonObject();
        a.addProperty("type", type);
        a.addProperty("path", open.toAbsolutePath().toString());
        PhoneBridge.action(a);
        note = done;
    }

    private void turn(int by) {
        // Free the thumbnails of the page we're leaving.
        for (Path p : pageFiles()) {
            forget(p);
        }
        page += by;
        this.clearAndInit();
    }

    private List<Path> pageFiles() {
        int from = page * perPage();
        return files.subList(Math.min(from, files.size()), Math.min(from + perPage(), files.size()));
    }

    private void forget(Path p) {
        for (String key : new ArrayList<>(thumbs.keySet())) {
            if (key.startsWith(p + "|")) {
                MinecraftClient.getInstance().getTextureManager().destroyTexture(thumbs.remove(key).id());
            }
        }
    }

    /** Loads a smaller copy of the screenshot off the game thread, then uploads it. */
    private Thumb thumb(Path p, int maxW) {
        String key = p + "|" + maxW;
        Thumb t = thumbs.get(key);
        if (t != null || loading.containsKey(key)) {
            return t;
        }
        loading.put(key, true);
        CompletableFuture.supplyAsync(() -> {
            try (InputStream in = Files.newInputStream(p); NativeImage full = NativeImage.read(in)) {
                int step = Math.max(1, full.getWidth() / maxW);
                int w = full.getWidth() / step;
                int h = full.getHeight() / step;
                NativeImage small = new NativeImage(w, h, false);
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        small.setColorArgb(x, y, full.getColorArgb(x * step, y * step));
                    }
                }
                return small;
            } catch (Exception e) {
                return null;
            }
        }).thenAccept(img -> MinecraftClient.getInstance().execute(() -> {
            loading.remove(key);
            if (img == null) {
                return;
            }
            if (this.client == null || this.client.currentScreen != this) {
                img.close();
                return;
            }
            Identifier id = Identifier.of("unkclient", "shot/" + Integer.toHexString(p.hashCode()) + "_" + maxW);
            this.client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "unk screenshot", img));
            thumbs.put(key, new Thumb(id, img.getWidth(), img.getHeight()));
        }));
        return null;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        var font = this.textRenderer;
        ctx.drawCenteredTextWithShadow(font, this.title + "  (" + files.size() + ")", this.width / 2, 10, 0xFFFFFFFF);
        if (open != null) {
            int maxW = this.width - 40;
            int maxH = this.height - 30 - 62;
            Thumb big = thumb(open, 960);
            if (big == null) {
                ctx.drawCenteredTextWithShadow(font, "Loading...", this.width / 2, this.height / 2, Ui.MUTED);
            } else {
                double s = Math.min((double) maxW / big.w(), (double) maxH / big.h());
                int w = (int) (big.w() * s);
                int h = (int) (big.h() * s);
                int x = (this.width - w) / 2;
                ctx.drawTexture(RenderPipelines.GUI_TEXTURED, big.id(), x, 26, 0, 0, w, h, big.w(), big.h(), big.w(), big.h());
            }
            String info = open.getFileName() + "  -  " + new SimpleDateFormat("MMM d yyyy, HH:mm").format(new Date(open.toFile().lastModified()));
            ctx.drawCenteredTextWithShadow(font, note.isEmpty() ? info : note, this.width / 2, this.height - 64, note.isEmpty() ? Ui.MUTED : Ui.GREEN);
            return;
        }
        if (files.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, "No screenshots yet. Press F2 in game to take one.", this.width / 2, this.height / 2, Ui.MUTED);
            return;
        }
        List<Path> list = pageFiles();
        for (int i = 0; i < list.size(); i++) {
            int x = gx + (i % cols) * (THUMB_W + 6);
            int y = gy + (i / cols) * (THUMB_H + 6);
            Path p = list.get(i);
            boolean hover = Ui.inside(mouseX, mouseY, x, y, THUMB_W, THUMB_H);
            ctx.fill(x - 1, y - 1, x + THUMB_W + 1, y + THUMB_H + 1, hover ? 0xFFFFFFFF : 0xFF000000);
            Thumb t = thumb(p, THUMB_W * 2);
            if (t == null) {
                ctx.fill(x, y, x + THUMB_W, y + THUMB_H, 0xFF202020);
            } else {
                ctx.drawTexture(RenderPipelines.GUI_TEXTURED, t.id(), x, y, 0, 0, THUMB_W, THUMB_H, t.w(), t.h(), t.w(), t.h());
            }
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (open == null) {
            List<Path> list = pageFiles();
            for (int i = 0; i < list.size(); i++) {
                int x = gx + (i % cols) * (THUMB_W + 6);
                int y = gy + (i / cols) * (THUMB_H + 6);
                if (Ui.inside(click.x(), click.y(), x, y, THUMB_W, THUMB_H)) {
                    open = list.get(i);
                    note = "";
                    this.clearAndInit();
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public void removed() {
        for (Thumb t : thumbs.values()) {
            MinecraftClient.getInstance().getTextureManager().destroyTexture(t.id());
        }
        thumbs.clear();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        this.client.setScreen(parent);
    }
}
