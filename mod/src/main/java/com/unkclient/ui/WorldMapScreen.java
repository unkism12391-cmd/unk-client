package com.unkclient.ui;

import com.unkclient.world.MapData;
import com.unkclient.world.Waypoint;
import com.unkclient.world.Waypoints;
import com.unkclient.world.WorldKey;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * The world map: everywhere you've explored in this dimension. Drag to move, scroll to zoom,
 * right-click to drop a waypoint. Explored land is remembered between sessions.
 */
public class WorldMapScreen extends Screen {
    private static double centerX = Double.NaN;
    private static double centerZ;
    private static float zoom = 1f; // screen pixels per block

    private boolean dragging;
    private double lastX;
    private double lastY;
    private int hoverX;
    private int hoverZ;

    public WorldMapScreen() {
        super(Text.literal("World Map"));
    }

    @Override
    protected void init() {
        if (Double.isNaN(centerX) && this.client.player != null) {
            centerOnMe();
        }
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Center on Me"), b -> centerOnMe()).dimensions(this.width - 206, this.height - 26, 100, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Waypoints..."), b -> this.client.setScreen(new WaypointsScreen(this)))
            .dimensions(this.width - 102, this.height - 26, 96, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal(Waypoints.shown() ? "Hide Waypoints" : "Show Waypoints"), b -> {
            Waypoints.setShown(!Waypoints.shown());
            b.setMessage(Text.literal(Waypoints.shown() ? "Hide Waypoints" : "Show Waypoints"));
        }).dimensions(this.width - 206, this.height - 50, 200, 20).build());
    }

    private void centerOnMe() {
        if (this.client.player != null) {
            centerX = this.client.player.getX();
            centerZ = this.client.player.getZ();
        }
    }

    private double toWorldX(double sx) {
        return centerX + (sx - this.width / 2.0) / zoom;
    }

    private double toWorldZ(double sy) {
        return centerZ + (sy - this.height / 2.0) / zoom;
    }

    private float toScreenX(double wx) {
        return (float) ((wx - centerX) * zoom + this.width / 2.0);
    }

    private float toScreenY(double wz) {
        return (float) ((wz - centerZ) * zoom + this.height / 2.0);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, this.width, this.height, 0xFF0C0C0C);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        MapData.newFrame();
        // Explored land.
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(this.width / 2f, this.height / 2f);
        m.scale(zoom, zoom);
        m.translate((float) -centerX, (float) -centerZ);
        int minRx = (int) Math.floor(toWorldX(0) / MapData.SIZE);
        int maxRx = (int) Math.floor(toWorldX(this.width) / MapData.SIZE);
        int minRz = (int) Math.floor(toWorldZ(0) / MapData.SIZE);
        int maxRz = (int) Math.floor(toWorldZ(this.height) / MapData.SIZE);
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

        // Waypoints.
        if (Waypoints.shown()) {
            for (Waypoint w : Waypoints.here()) {
                if (!w.visible) {
                    continue;
                }
                int x = Math.round(toScreenX(w.x + 0.5));
                int y = Math.round(toScreenY(w.z + 0.5));
                ctx.fill(x - 4, y - 4, x + 4, y + 4, 0xFF000000);
                ctx.fill(x - 3, y - 3, x + 3, y + 3, 0xFF000000 | w.color);
                if (zoom >= 0.5f || Ui.inside(mouseX, mouseY, x - 5, y - 5, 10, 10)) {
                    ctx.drawCenteredTextWithShadow(this.textRenderer, w.name, x, y + 6, 0xFF000000 | w.color);
                }
            }
        }
        // You.
        if (this.client.player != null) {
            int x = Math.round(toScreenX(this.client.player.getX()));
            int y = Math.round(toScreenY(this.client.player.getZ()));
            m.pushMatrix();
            m.translate(x, y);
            m.rotate((float) Math.toRadians(this.client.player.getYaw() + 180f));
            ctx.fill(-3, -1, 4, 2, 0xFF000000);
            ctx.fill(-1, -5, 2, 4, 0xFF000000);
            ctx.fill(-2, 0, 3, 1, 0xFFFFFFFF);
            ctx.fill(0, -4, 1, 3, 0xFFFFFFFF);
            ctx.fill(-1, -5, 2, -3, 0xFFFF5555);
            m.popMatrix();
        }

        // Info along the top.
        hoverX = (int) Math.floor(toWorldX(mouseX));
        hoverZ = (int) Math.floor(toWorldZ(mouseY));
        int h = MapData.height(hoverX, hoverZ);
        String where = "X " + hoverX + "  Z " + hoverZ + (h == Integer.MIN_VALUE ? "" : "  Y " + h);
        ctx.fill(0, 0, this.width, 14, 0x90000000);
        ctx.drawTextWithShadow(this.textRenderer, "World Map  -  " + WorldKey.dimension().replace('_', ' '), 4, 3, 0xFFFFFFFF);
        ctx.drawTextWithShadow(this.textRenderer, where, this.width - this.textRenderer.getWidth(where) - 4, 3, 0xFFFFFF55);
        ctx.drawTextWithShadow(this.textRenderer, "Drag to move, scroll to zoom, right-click to add a waypoint", 4, this.height - 12, 0xFFA0A0A0);
        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) {
            return true;
        }
        if (click.button() == 1) {
            int x = (int) Math.floor(toWorldX(click.x()));
            int z = (int) Math.floor(toWorldZ(click.y()));
            int h = MapData.height(x, z);
            int y = h == Integer.MIN_VALUE ? (this.client.player == null ? 64 : this.client.player.getBlockY()) : h + 1;
            Waypoint w = new Waypoint(Waypoints.defaultName(), x, y, z, WorldKey.dimension(), Waypoints.nextColor());
            this.client.setScreen(new WaypointEditScreen(this, w, true));
            return true;
        }
        dragging = true;
        lastX = click.x();
        lastY = click.y();
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragging) {
            centerX -= (click.x() - lastX) / zoom;
            centerZ -= (click.y() - lastY) / zoom;
            lastX = click.x();
            lastY = click.y();
            return true;
        }
        return super.mouseDragged(click, dx, dy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = false;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        // Zoom around the mouse, so the spot under it stays put.
        double wx = toWorldX(mouseX);
        double wz = toWorldZ(mouseY);
        zoom = Math.max(0.0625f, Math.min(16f, zoom * (vertical > 0 ? 1.25f : 0.8f)));
        centerX = wx - (mouseX - this.width / 2.0) / zoom;
        centerZ = wz - (mouseY - this.height / 2.0) / zoom;
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (com.unkclient.mods.world.WorldMapMod.key != null && com.unkclient.mods.world.WorldMapMod.key.matchesKey(input)) {
            this.close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        MapData.saveAll();
        this.client.setScreen(null);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
