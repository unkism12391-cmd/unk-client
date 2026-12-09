package com.unkclient.world;

import net.minecraft.client.MinecraftClient;

/** A safe folder name for the server or singleplayer world you're in, and the dimension. */
public final class WorldKey {
    private WorldKey() {
    }

    /** E.g. "mc.hypixel.net" or "sp_New World". Null when not in a world. */
    public static String world() {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.world == null) {
            return null;
        }
        String raw;
        if (c.getCurrentServerEntry() != null) {
            raw = c.getCurrentServerEntry().address;
        } else if (c.getServer() != null) {
            raw = "sp_" + c.getServer().getSaveProperties().getLevelName();
        } else {
            raw = "unknown";
        }
        return clean(raw);
    }

    /** E.g. "overworld", "the_nether". */
    public static String dimension() {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.world == null) {
            return "overworld";
        }
        return clean(c.world.getRegistryKey().getValue().getNamespace().equals("minecraft")
            ? c.world.getRegistryKey().getValue().getPath()
            : c.world.getRegistryKey().getValue().toString());
    }

    public static String clean(String s) {
        String out = s.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9._ -]", "_").trim();
        return out.isEmpty() ? "world" : out.length() > 64 ? out.substring(0, 64) : out;
    }
}
