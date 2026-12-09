package com.unkclient.world;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

/**
 * Turns loaded chunks into map colors, a few at a time so it never stalls the game. Nearby
 * chunks are looked at again every couple of seconds so the map keeps up with changes.
 */
public final class MapScanner {
    private static final int PER_TICK = 12;
    private static final long NEAR_REFRESH_MS = 2000;
    private static final long FAR_REFRESH_MS = 30000;

    // Vanilla map shading: dark, normal, light.
    private static final int LOW = 180;
    private static final int NORMAL = 220;
    private static final int HIGH = 255;

    private static final Map<Long, Long> scannedAt = new HashMap<>();
    private static String scannedKey;

    private MapScanner() {
    }

    public static void tick() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld world = client.world;
        if (world == null || client.player == null || !MapData.active()) {
            scannedAt.clear();
            return;
        }
        String k = WorldKey.world() + "/" + WorldKey.dimension();
        if (!k.equals(scannedKey)) {
            scannedKey = k;
            scannedAt.clear();
        }
        int pcx = client.player.getBlockX() >> 4;
        int pcz = client.player.getBlockZ() >> 4;
        int radius = Math.min(client.options.getClampedViewDistance(), 16);
        long now = System.currentTimeMillis();
        int budget = PER_TICK;
        // Walk outward ring by ring, so the closest chunks are always done first.
        for (int ring = 0; ring <= radius && budget > 0; ring++) {
            for (int dx = -ring; dx <= ring && budget > 0; dx++) {
                for (int dz = -ring; dz <= ring && budget > 0; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    int cx = pcx + dx;
                    int cz = pcz + dz;
                    long key = (long) cx << 32 | (cz & 0xFFFFFFFFL);
                    Long last = scannedAt.get(key);
                    long refresh = ring <= 2 ? NEAR_REFRESH_MS : FAR_REFRESH_MS;
                    if (last != null && now - last < refresh) {
                        continue;
                    }
                    WorldChunk chunk = (WorldChunk) world.getChunk(cx, cz, ChunkStatus.FULL, false);
                    if (chunk == null) {
                        continue;
                    }
                    scan(world, chunk, cx, cz, client.player.getBlockY());
                    scannedAt.put(key, now);
                    budget--;
                }
            }
        }
    }

    private static void scan(ClientWorld world, WorldChunk chunk, int cx, int cz, int playerY) {
        int[] colors = new int[256];
        short[] heights = new short[256];
        boolean ceiling = world.getDimension().hasCeiling();
        int bottom = world.getBottomY();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int baseX = cx << 4;
        int baseZ = cz << 4;
        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                int x = baseX + lx;
                int z = baseZ + lz;
                int y;
                if (ceiling) {
                    // Under a roof (the Nether): start at your height and find the floor below.
                    y = Math.min(playerY + 1, chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz));
                    while (y > bottom && !chunk.getBlockState(pos.set(x, y, z)).isAir()) {
                        y--;
                    }
                } else {
                    y = chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz) - 1;
                }
                BlockState state = chunk.getBlockState(pos.set(x, y, z));
                MapColor color = state.getMapColor(world, pos);
                while (y > bottom && (color == MapColor.CLEAR || state.isAir())) {
                    y--;
                    state = chunk.getBlockState(pos.set(x, y, z));
                    color = state.getMapColor(world, pos);
                }
                int i = lz * 16 + lx;
                heights[i] = (short) y;
                FluidState fluid = state.getFluidState();
                if (fluid.isIn(FluidTags.WATER)) {
                    // Water: darker the deeper it is, with vanilla's checkered dither.
                    int depth = 0;
                    int wy = y;
                    while (wy > bottom && depth < 32 && chunk.getBlockState(pos.set(x, wy, z)).getFluidState().isIn(FluidTags.WATER)) {
                        depth++;
                        wy--;
                    }
                    double d = depth * 0.1 + ((lx + lz) & 1) * 0.2;
                    int shade = d < 0.5 ? HIGH : d > 0.9 ? LOW : NORMAL;
                    colors[i] = shaded(MapColor.WATER_BLUE.color, shade);
                    continue;
                }
                colors[i] = color.color; // shaded below, once all heights are known
            }
        }
        // Light on slopes facing north-west, dark on the other side, like vanilla maps.
        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                int i = lz * 16 + lx;
                if ((colors[i] & 0xFF000000) != 0) {
                    continue; // water, already done
                }
                int h = heights[i];
                int north = lz > 0 ? heights[i - 16] : MapData.height(baseX + lx, baseZ - 1);
                if (north == Integer.MIN_VALUE) {
                    north = h;
                }
                int shade = h > north ? HIGH : h < north ? LOW : NORMAL;
                colors[i] = shaded(colors[i], shade);
            }
        }
        MapData.putChunk(cx, cz, colors, heights);
    }

    private static int shaded(int rgb, int shade) {
        int r = ((rgb >> 16) & 0xFF) * shade / 255;
        int g = ((rgb >> 8) & 0xFF) * shade / 255;
        int b = (rgb & 0xFF) * shade / 255;
        return 0xFF000000 | r << 16 | g << 8 | b;
    }
}
