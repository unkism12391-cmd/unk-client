package com.unkclient.world;

import com.unkclient.UnkClient;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * The map you've explored: one color and height per block column, kept in 512x512 "regions"
 * (32x32 chunks). Each region is a texture for drawing, and is saved to
 * config/unkclient/map/<server>/<dimension>/ so the world map remembers where you've been.
 */
public final class MapData {
    public static final int SIZE = 512;
    private static final Path ROOT = FabricLoader.getInstance().getConfigDir().resolve("unkclient/map");
    private static final int MAGIC = 0x554E4B4D; // "UNKM"
    private static final int UPLOADS_PER_FRAME = 3;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "UNK map saver");
        t.setDaemon(true);
        return t;
    });

    public static final class Region {
        public final int rx;
        public final int rz;
        final int[] colors = new int[SIZE * SIZE]; // ARGB, 0 = not explored yet
        final short[] heights = new short[SIZE * SIZE];
        boolean textureDirty = true;
        boolean unsaved;
        long uploadedAt;
        NativeImageBackedTexture texture;
        Identifier id;

        Region(int rx, int rz) {
            this.rx = rx;
            this.rz = rz;
        }
    }

    private static String key;
    private static final Map<Long, Region> REGIONS = new HashMap<>();
    private static int uploadsThisFrame;
    private static long lastSaveAt;
    private static int nextTextureId;

    private MapData() {
    }

    private static long pack(int a, int b) {
        return (long) a << 32 | (b & 0xFFFFFFFFL);
    }

    /** Switches to the right map when you change server or dimension. Call every tick. */
    public static void tick() {
        String world = WorldKey.world();
        String k = world == null ? null : world + "/" + WorldKey.dimension();
        if (k == null ? key != null : !k.equals(key)) {
            saveAll();
            clear();
            key = k;
        }
        if (key != null && System.currentTimeMillis() - lastSaveAt > 30000) {
            lastSaveAt = System.currentTimeMillis();
            saveAll();
        }
    }

    private static void clear() {
        MinecraftClient c = MinecraftClient.getInstance();
        for (Region r : REGIONS.values()) {
            if (r.id != null) {
                c.getTextureManager().destroyTexture(r.id);
            }
        }
        REGIONS.clear();
    }

    public static boolean active() {
        return key != null;
    }

    /** The region at these region coordinates, loading it from disk the first time. Null if never explored and {@code create} is false. */
    public static Region region(int rx, int rz, boolean create) {
        if (key == null) {
            return null;
        }
        long k = pack(rx, rz);
        Region r = REGIONS.get(k);
        if (r != null) {
            return r;
        }
        r = load(rx, rz);
        if (r == null && create) {
            r = new Region(rx, rz);
        }
        if (r != null) {
            REGIONS.put(k, r);
        }
        return r;
    }

    /** Stores one scanned chunk. */
    public static void putChunk(int cx, int cz, int[] colors, short[] heights) {
        Region r = region(cx >> 5, cz >> 5, true);
        if (r == null) {
            return;
        }
        int ox = (cx & 31) * 16;
        int oz = (cz & 31) * 16;
        for (int z = 0; z < 16; z++) {
            System.arraycopy(colors, z * 16, r.colors, (oz + z) * SIZE + ox, 16);
            System.arraycopy(heights, z * 16, r.heights, (oz + z) * SIZE + ox, 16);
        }
        r.textureDirty = true;
        r.unsaved = true;
    }

    /** Surface height at a block, or Integer.MIN_VALUE if unknown. */
    public static int height(int x, int z) {
        Region r = REGIONS.get(pack(x >> 9, z >> 9));
        if (r == null) {
            return Integer.MIN_VALUE;
        }
        int i = (z & 511) * SIZE + (x & 511);
        return r.colors[i] == 0 ? Integer.MIN_VALUE : r.heights[i];
    }

    /** The texture for drawing a region, (re)uploaded if it changed. Null if there's nothing to draw yet. */
    public static Identifier texture(Region r) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (r.texture == null) {
            r.texture = new NativeImageBackedTexture(() -> "UNK map region", new NativeImage(SIZE, SIZE, true));
            r.id = Identifier.of("unkclient", "map/region_" + (nextTextureId++));
            c.getTextureManager().registerTexture(r.id, r.texture);
            r.textureDirty = true;
        }
        // New textures go up quickly; ones that already show something refresh at most twice a second.
        long now = System.currentTimeMillis();
        boolean first = r.uploadedAt == 0;
        boolean allowed = first ? uploadsThisFrame < UPLOADS_PER_FRAME : uploadsThisFrame < 1 && now - r.uploadedAt > 500;
        if (r.textureDirty && allowed) {
            uploadsThisFrame++;
            r.uploadedAt = now;
            NativeImage img = r.texture.getImage();
            if (img != null) {
                int[] px = r.colors;
                for (int z = 0; z < SIZE; z++) {
                    int row = z * SIZE;
                    for (int x = 0; x < SIZE; x++) {
                        img.setColorArgb(x, z, px[row + x]);
                    }
                }
                r.texture.upload();
                r.textureDirty = false;
            }
        }
        return r.id;
    }

    /** Called once per frame by whoever draws the map, to spread texture uploads out. */
    public static void newFrame() {
        uploadsThisFrame = 0;
    }

    /* ---------- Saving ---------- */

    private static Path file(int rx, int rz) {
        return ROOT.resolve(key).resolve("r." + rx + "." + rz + ".bin");
    }

    private static Region load(int rx, int rz) {
        Path f = file(rx, rz);
        if (!Files.exists(f)) {
            return null;
        }
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(Files.newInputStream(f)))) {
            if (in.readInt() != MAGIC) {
                return null;
            }
            Region r = new Region(rx, rz);
            for (int i = 0; i < SIZE * SIZE; i++) {
                r.colors[i] = in.readInt();
            }
            for (int i = 0; i < SIZE * SIZE; i++) {
                r.heights[i] = in.readShort();
            }
            return r;
        } catch (IOException e) {
            UnkClient.LOGGER.warn("Could not read map region {} {}", rx, rz, e);
            return null;
        }
    }

    /** On quitting the game: save and wait (a few seconds at most) so nothing explored is lost. */
    public static void shutdown() {
        saveAll();
        IO.shutdown();
        try {
            IO.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    /** Writes changed regions in the background. */
    public static void saveAll() {
        if (key == null) {
            return;
        }
        List<Object[]> work = new ArrayList<>();
        for (Region r : REGIONS.values()) {
            if (r.unsaved) {
                r.unsaved = false;
                work.add(new Object[] {file(r.rx, r.rz), r.colors.clone(), r.heights.clone()});
            }
        }
        if (work.isEmpty()) {
            return;
        }
        IO.execute(() -> {
            for (Object[] w : work) {
                Path f = (Path) w[0];
                int[] colors = (int[]) w[1];
                short[] heights = (short[]) w[2];
                try {
                    Files.createDirectories(f.getParent());
                    try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(f)))) {
                        out.writeInt(MAGIC);
                        for (int c : colors) {
                            out.writeInt(c);
                        }
                        for (short h : heights) {
                            out.writeShort(h);
                        }
                    }
                } catch (IOException e) {
                    UnkClient.LOGGER.warn("Could not save map region {}", f, e);
                }
            }
        });
    }
}
