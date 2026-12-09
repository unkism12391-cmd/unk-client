package com.unkclient.ui;

import com.unkclient.world.Waypoint;
import com.unkclient.world.Waypoints;
import com.unkclient.world.WorldKey;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** Every waypoint in this dimension: show or hide each one, edit, delete, or add one where you stand. */
public class WaypointsScreen extends Screen {
    private static final int ROW = 24;

    private final Screen parent;
    private int scroll;

    public WaypointsScreen(Screen parent) {
        super(Text.literal("Waypoints"));
        this.parent = parent;
    }

    private List<Waypoint> list() {
        return Waypoints.here();
    }

    private int listTop() {
        return 58;
    }

    private int rows() {
        return Math.max(1, (this.height - listTop() - 40) / ROW);
    }

    @Override
    protected void init() {
        int left = this.width / 2 - 155;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("All Waypoints: " + (Waypoints.shown() ? "Shown" : "Hidden")), b -> {
            Waypoints.setShown(!Waypoints.shown());
            this.clearAndInit();
        }).dimensions(left, 30, 150, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("+ Add Where I Stand"), b ->
            this.client.setScreen(new WaypointEditScreen(this, Waypoints.createHere(Waypoints.defaultName()), true)))
            .dimensions(left + 160, 30, 150, 20).build());

        List<Waypoint> list = list();
        scroll = Math.max(0, Math.min(scroll, list.size() - rows()));
        int y = listTop();
        for (int i = scroll; i < Math.min(list.size(), scroll + rows()); i++) {
            Waypoint w = list.get(i);
            int right = this.width / 2 + 155;
            this.addDrawableChild(ButtonWidget.builder(Text.literal(w.visible ? "Shown" : "Hidden"), b -> {
                w.visible = !w.visible;
                Waypoints.save();
                this.clearAndInit();
            }).dimensions(right - 150, y, 50, 20).build());
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Edit"), b -> this.client.setScreen(new WaypointEditScreen(this, w, false)))
                .dimensions(right - 96, y, 44, 20).build());
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Delete"), b -> {
                Waypoints.remove(w);
                this.clearAndInit();
            }).dimensions(right - 48, y, 48, 20).build());
            y += ROW;
        }
        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> this.close()).dimensions(this.width / 2 - 100, this.height - 27, 200, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFFFF);
        List<Waypoint> list = list();
        int left = this.width / 2 - 155;
        int y = listTop();
        var me = this.client.player;
        for (int i = scroll; i < Math.min(list.size(), scroll + rows()); i++) {
            Waypoint w = list.get(i);
            ctx.fill(left, y + 2, left + 16, y + 18, 0xFF000000);
            ctx.fill(left + 1, y + 3, left + 15, y + 17, 0xFF000000 | w.color);
            ctx.drawText(this.textRenderer, w.initial(), left + 8 - this.textRenderer.getWidth(w.initial()) / 2, y + 6,
                com.unkclient.mods.world.WaypointsMod.contrast(w.color), false);
            int textW = 155 - 22 + 4;
            ctx.drawTextWithShadow(this.textRenderer, Ui.fit(this.textRenderer, w.name, textW), left + 22, y + 1, w.visible ? 0xFFFFFFFF : 0xFF808080);
            String sub = w.x + ", " + w.y + ", " + w.z;
            if (me != null) {
                sub += "  (" + Math.round(Math.sqrt(me.squaredDistanceTo(w.x + 0.5, w.y, w.z + 0.5))) + "m)";
            }
            ctx.drawTextWithShadow(this.textRenderer, Ui.fit(this.textRenderer, sub, textW), left + 22, y + 11, 0xFFA0A0A0);
            y += ROW;
        }
        if (list.isEmpty()) {
            ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal("No waypoints in " + WorldKey.dimension().replace('_', ' ') + " yet. Press B in game or use the button above."),
                this.width / 2, listTop() + 20, 0xFFA0A0A0);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll = Math.max(0, scroll - (int) Math.signum(vertical));
        this.clearAndInit();
        return true;
    }

    @Override
    public void close() {
        Waypoints.save();
        this.client.setScreen(parent);
    }
}
