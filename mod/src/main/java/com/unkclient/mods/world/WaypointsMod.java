package com.unkclient.mods.world;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import com.unkclient.mods.WorldToScreen;
import com.unkclient.ui.WaypointEditScreen;
import com.unkclient.ui.WaypointsScreen;
import com.unkclient.world.Waypoint;
import com.unkclient.world.Waypoints;
import com.unkclient.world.WorldKey;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Waypoints: saved spots with a name and color, shown in the world as a marker with the distance,
 * and optionally a beam of light. B adds one where you stand, N hides or shows them all.
 */
public class WaypointsMod extends Mod {
    public static WaypointsMod INSTANCE;
    public static KeyBinding addKey;
    public static KeyBinding toggleKey;

    public final Option.Action manage = add(new Option.Action("manage", "Manage Waypoints", WaypointsScreen::new));
    private final Option.Bool labels = add(new Option.Bool("labels", "Show In World", true));
    private final Option.Bool beams = add(new Option.Bool("beams", "Light Beams", true));
    private final Option.Bool distance = add(new Option.Bool("distance", "Show Distance", true));
    private final Option.Int maxDistance = add(new Option.Int("max_distance", "Hide Further Than", 5000, 100, 20000, 100, " blocks"));
    private final Option.Int labelSize = add(new Option.Int("label_size", "Label Size", 100, 50, 200, 10, "%"));
    private final Option.Bool death = add(new Option.Bool("death", "Waypoint Where You Die", true));

    private boolean wasDead;

    public WaypointsMod() {
        super("waypoints", "Waypoints", Category.WORLD,
            "Save spots with a name and color. They show in the world, on the minimap and on the world map. "
                + "B adds one where you stand, N hides or shows them all (change keys in Controls).", true);
        INSTANCE = this;
    }

    public void tick() {
        MinecraftClient client = MinecraftClient.getInstance();
        Waypoints.tick();
        if (client.player == null) {
            return;
        }
        if (enabled && addKey != null) {
            while (addKey.wasPressed()) {
                client.setScreen(new WaypointEditScreen(client.currentScreen, Waypoints.createHere(Waypoints.defaultName()), true));
            }
            while (toggleKey.wasPressed()) {
                Waypoints.setShown(!Waypoints.shown());
                client.inGameHud.setOverlayMessage(Text.literal(Waypoints.shown() ? "Waypoints shown" : "Waypoints hidden"), false);
            }
        }
        boolean dead = client.player.isDead();
        if (enabled && death.value && dead && !wasDead) {
            Waypoint w = Waypoints.createHere("Death");
            w.color = 0xFF5555;
            Waypoints.add(w);
        }
        wasDead = dead;
    }

    private boolean showing() {
        MinecraftClient c = MinecraftClient.getInstance();
        return enabled && Waypoints.shown() && c.player != null && c.world != null;
    }

    /** Markers with name and distance, drawn on the HUD over where each waypoint is. */
    public void drawLabels(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!showing() || !labels.value || client.options.hudHidden) {
            return;
        }
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        Vec3d me = client.player.getEntityPos();
        for (Waypoint wp : Waypoints.here()) {
            if (!wp.visible) {
                continue;
            }
            Vec3d pos = new Vec3d(wp.x + 0.5, wp.y + 1.2, wp.z + 0.5);
            double dist = pos.distanceTo(me);
            if (dist > maxDistance.value) {
                continue;
            }
            // Far away waypoints are pulled in closer so they don't vanish behind the fog.
            Vec3d drawAt = dist > 64 ? client.gameRenderer.getCamera().getCameraPos().add(pos.subtract(client.gameRenderer.getCamera().getCameraPos()).normalize().multiply(64)) : pos;
            WorldToScreen.Point p = WorldToScreen.project(drawAt, w, h);
            if (p == null) {
                continue;
            }
            float scale = MathHelper.clamp(p.pxPerBlock() / 30f, 0.6f, 1.4f) * labelSize.value / 100f;
            String text = wp.name + (distance.value ? "  " + Math.round(dist) + "m" : "");
            var font = client.textRenderer;
            int tw = font.getWidth(text);
            var m = ctx.getMatrices();
            m.pushMatrix();
            m.translate(p.x(), p.y());
            m.scale(scale, scale);
            int color = 0xFF000000 | wp.color;
            // A little diamond with the first letter, and the name under it.
            ctx.fill(-6, -16, 6, -4, 0xFF000000);
            ctx.fill(-5, -15, 5, -5, color);
            ctx.drawText(font, wp.initial(), -font.getWidth(wp.initial()) / 2, -14, contrast(wp.color), false);
            ctx.fill(-tw / 2 - 2, -1, tw / 2 + 2, 10, 0x90000000);
            ctx.drawTextWithShadow(font, text, -tw / 2, 0, color);
            m.popMatrix();
        }
    }

    /** Beams of light in the waypoint's color, drawn in the world. */
    public void drawBeams(WorldRenderContext context) {
        if (!showing() || !beams.value) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        Vec3d cam = client.gameRenderer.getCamera().getCameraPos();
        MatrixStack matrices = context.matrices();
        VertexConsumer vc = context.consumers().getBuffer(RenderLayers.debugQuads());
        int bottom = client.world.getBottomY();
        int top = client.world.getTopYInclusive() + 1;
        for (Waypoint wp : Waypoints.here()) {
            if (!wp.visible) {
                continue;
            }
            double dx = wp.x + 0.5 - cam.x;
            double dz = wp.z + 0.5 - cam.z;
            double flat = Math.sqrt(dx * dx + dz * dz);
            if (flat > Math.min(maxDistance.value, client.options.getClampedViewDistance() * 16 + 32)) {
                continue;
            }
            matrices.push();
            matrices.translate(dx, bottom - cam.y, dz);
            Matrix4f mat = matrices.peek().getPositionMatrix();
            float r = 0.15f;
            float height = top - bottom;
            int color = 0x55000000 | wp.color;
            quad(vc, mat, -r, 0, -r, r, height, -r, color);
            quad(vc, mat, r, 0, r, -r, height, r, color);
            quad(vc, mat, -r, 0, r, -r, height, -r, color);
            quad(vc, mat, r, 0, -r, r, height, r, color);
            matrices.pop();
        }
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, int color) {
        vc.vertex(m, x1, y1, z1).color(color);
        vc.vertex(m, x2, y1, z2).color(color);
        vc.vertex(m, x2, y2, z2).color(color);
        vc.vertex(m, x1, y2, z1).color(color);
        // And the back side, so it shows from both directions.
        vc.vertex(m, x1, y2, z1).color(color);
        vc.vertex(m, x2, y2, z2).color(color);
        vc.vertex(m, x2, y1, z2).color(color);
        vc.vertex(m, x1, y1, z1).color(color);
    }

    /** Black or white, whichever reads better on this color. */
    public static int contrast(int rgb) {
        int lum = ((rgb >> 16) & 0xFF) * 299 + ((rgb >> 8) & 0xFF) * 587 + (rgb & 0xFF) * 114;
        return lum > 150000 ? 0xFF000000 : 0xFFFFFFFF;
    }

    public static String dimension() {
        return WorldKey.dimension();
    }
}
