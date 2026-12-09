package com.unkclient.mods.world;

import com.unkclient.mods.HudMod;
import com.unkclient.mods.Option;
import com.unkclient.world.MapData;
import com.unkclient.world.Waypoint;
import com.unkclient.world.Waypoints;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;

/** A map of what's around you, with players, mobs and your waypoints. */
public class MinimapMod extends HudMod {
    private final Option.Int size = add(new Option.Int("size", "Size", 110, 60, 200, 5, " px"));
    private final Option.Int zoom = add(new Option.Int("zoom", "Zoom", 100, 50, 400, 25, "%"));
    private final Option.Bool rotate = add(new Option.Bool("rotate", "Turn With You", true));
    private final Option.Bool coords = add(new Option.Bool("coords", "Coordinates Under Map", true));
    private final Option.Bool compass = add(new Option.Bool("compass", "N E S W Letters", true));
    private final Option.Bool players = add(new Option.Bool("players", "Show Players", true));
    private final Option.Bool hostile = add(new Option.Bool("hostile", "Show Hostile Mobs", true));
    private final Option.Bool friendly = add(new Option.Bool("friendly", "Show Animals", false));
    private final Option.Bool items = add(new Option.Bool("items", "Show Dropped Items", false));
    private final Option.Bool waypoints = add(new Option.Bool("waypoints", "Show Waypoints", true));
    private final Option.Color frame = add(new Option.Color("frame", "Frame Color", 0xFF000000, true));

    public MinimapMod() {
        super("minimap", "Minimap", "A map of the land around you, with players, mobs and your waypoints. Press M for the full world map.", 0.84, 0.01, false);
        background.value = false;
    }

    @Override
    public int width() {
        return size.value;
    }

    @Override
    public int height() {
        return size.value + (coords.value ? 12 : 0);
    }

    @Override
    public void draw(DrawContext ctx, boolean preview) {
        MinecraftClient client = MinecraftClient.getInstance();
        int s = size.value;
        ctx.fill(-1, -1, s + 1, s + 1, frame.value);
        ctx.fill(0, 0, s, s, 0xFF101010);
        if (client.player == null || !MapData.active()) {
            ctx.drawCenteredTextWithShadow(client.textRenderer, "Map", s / 2, s / 2 - 4, 0xFFA0A0A0);
            return;
        }
        MapData.newFrame();
        float tick = client.getRenderTickCounter().getTickProgress(true);
        var pos = client.player.getLerpedPos(tick);
        double px = pos.x;
        double pz = pos.z;
        float yaw = client.player.getYaw(tick);
        float ppb = zoom.value / 100f; // pixels per block
        float angle = rotate.value ? (float) Math.toRadians(180f - yaw) : 0f;

        // The land: region textures, moved so you're in the middle, turned to face your way.
        ctx.enableScissor(0, 0, s, s);
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(s / 2f, s / 2f);
        m.rotate(angle);
        m.scale(ppb, ppb);
        m.translate((float) -px, (float) -pz);
        double reach = s / ppb; // covers the corners when turned
        int minRx = (int) Math.floor((px - reach) / MapData.SIZE);
        int maxRx = (int) Math.floor((px + reach) / MapData.SIZE);
        int minRz = (int) Math.floor((pz - reach) / MapData.SIZE);
        int maxRz = (int) Math.floor((pz + reach) / MapData.SIZE);
        for (int rx = minRx; rx <= maxRx; rx++) {
            for (int rz = minRz; rz <= maxRz; rz++) {
                MapData.Region r = MapData.region(rx, rz, false);
                if (r == null) {
                    continue;
                }
                Identifier id = MapData.texture(r);
                if (id != null) {
                    ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, rx * MapData.SIZE, rz * MapData.SIZE, 0, 0, MapData.SIZE, MapData.SIZE, MapData.SIZE, MapData.SIZE);
                }
            }
        }
        m.popMatrix();

        // Things on the map.
        float half = s / 2f;
        double range2 = Math.pow(half / ppb * 1.42, 2);
        if (client.world != null) {
            for (Entity e : client.world.getEntities()) {
                if (e == client.player) {
                    continue;
                }
                int color;
                if (e instanceof PlayerEntity) {
                    if (!players.value) {
                        continue;
                    }
                    color = 0xFFFFFFFF;
                } else if (e instanceof Monster) {
                    if (!hostile.value) {
                        continue;
                    }
                    color = 0xFFFF5555;
                } else if (e instanceof PassiveEntity) {
                    if (!friendly.value) {
                        continue;
                    }
                    color = 0xFF55FF55;
                } else if (e instanceof ItemEntity) {
                    if (!items.value) {
                        continue;
                    }
                    color = 0xFFFFFF55;
                } else {
                    continue;
                }
                var ep = e.getLerpedPos(tick);
                double dx = ep.x - px;
                double dz = ep.z - pz;
                if (dx * dx + dz * dz > range2) {
                    continue;
                }
                float[] sp = toMap(dx, dz, angle, ppb, half);
                if (sp[0] < 1 || sp[1] < 1 || sp[0] > s - 1 || sp[1] > s - 1) {
                    continue;
                }
                int x = Math.round(sp[0]);
                int y = Math.round(sp[1]);
                ctx.fill(x - 2, y - 2, x + 2, y + 2, 0xFF000000);
                ctx.fill(x - 1, y - 1, x + 1, y + 1, color);
            }
        }
        if (waypoints.value && Waypoints.shown()) {
            for (Waypoint w : Waypoints.here()) {
                if (!w.visible) {
                    continue;
                }
                float[] sp = toMap(w.x + 0.5 - px, w.z + 0.5 - pz, angle, ppb, half);
                // Waypoints off the map stick to its edge, pointing the way.
                float cx = Math.max(4, Math.min(s - 4, sp[0]));
                float cy = Math.max(4, Math.min(s - 4, sp[1]));
                int x = Math.round(cx);
                int y = Math.round(cy);
                ctx.fill(x - 3, y - 3, x + 3, y + 3, 0xFF000000);
                ctx.fill(x - 2, y - 2, x + 2, y + 2, 0xFF000000 | w.color);
            }
        }
        ctx.disableScissor();

        // You: an arrow in the middle pointing the way you face.
        m.pushMatrix();
        m.translate(half, half);
        m.rotate(rotate.value ? 0f : (float) Math.toRadians(yaw + 180f));
        ctx.fill(-1, -4, 1, 3, 0xFF000000);
        ctx.fill(-3, -1, 3, 2, 0xFF000000);
        ctx.fill(0, -3, 1, 2, 0xFFFFFFFF);
        ctx.fill(-2, 0, 3, 1, 0xFFFFFFFF);
        ctx.fill(-1, -4, 2, -2, 0xFFFF5555);
        m.popMatrix();

        if (compass.value) {
            String[] letters = {"N", "E", "S", "W"};
            double[][] dirs = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
            for (int i = 0; i < 4; i++) {
                float[] sp = toMap(dirs[i][0] * 1000, dirs[i][1] * 1000, angle, 1f, half);
                float cx = Math.max(5, Math.min(s - 5, sp[0]));
                float cy = Math.max(5, Math.min(s - 5, sp[1]));
                ctx.drawCenteredTextWithShadow(client.textRenderer, letters[i], Math.round(cx), Math.round(cy) - 4, i == 0 ? 0xFFFF5555 : 0xFFFFFFFF);
            }
        }
        if (coords.value) {
            String c = client.player.getBlockX() + ", " + client.player.getBlockY() + ", " + client.player.getBlockZ();
            ctx.drawCenteredTextWithShadow(client.textRenderer, c, s / 2, s + 3, textColor.value);
        }
    }

    /** A spot relative to you (in blocks) to a spot on the map (in pixels). */
    private static float[] toMap(double dx, double dz, float angle, float ppb, float half) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double rx = dx * cos - dz * sin;
        double rz = dx * sin + dz * cos;
        return new float[] {(float) (half + rx * ppb), (float) (half + rz * ppb)};
    }
}
