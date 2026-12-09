package com.unkclient.mods.world;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import com.unkclient.ui.WorldMapScreen;
import com.unkclient.world.MapData;
import com.unkclient.world.MapScanner;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;

/**
 * Keeps the map of where you've explored (used by the minimap and the world map) and opens the
 * world map with M. Turning this off stops mapping, which also blanks the minimap.
 */
public class WorldMapMod extends Mod {
    public static WorldMapMod INSTANCE;
    public static KeyBinding key;

    public final Option.Action open = add(new Option.Action("open", "Open World Map", parent -> new WorldMapScreen()));

    public WorldMapMod() {
        super("world_map", "World Map", Category.WORLD,
            "Remembers everywhere you explore, per server and dimension. Press M for a full-screen map: drag, zoom, and right-click to add waypoints.", true);
        INSTANCE = this;
    }

    public void tick() {
        MinecraftClient client = MinecraftClient.getInstance();
        MapData.tick();
        if (!enabled) {
            return;
        }
        MapScanner.tick();
        if (key != null) {
            while (key.wasPressed()) {
                if (client.world != null && client.currentScreen == null) {
                    client.setScreen(new WorldMapScreen());
                }
            }
        }
    }
}
