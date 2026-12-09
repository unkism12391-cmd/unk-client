package com.unkclient.mods.visual;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import com.unkclient.mods.WorldToScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.TntEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Shows how long until lit TNT explodes, floating above it. */
public class TntCountdownMod extends Mod {
    public static TntCountdownMod INSTANCE;

    private final Option.Int range = add(new Option.Int("range", "Range", 32, 8, 64, 4, " blocks"));
    private final Option.Bool colored = add(new Option.Bool("colored", "Green to Red", true));
    private final Option.Bool background = add(new Option.Bool("background", "Background", true));

    public TntCountdownMod() {
        super("tnt_countdown", "TNT Countdown", Category.VISUAL, "Shows a timer above lit TNT counting down to the explosion.", false);
        INSTANCE = this;
    }

    public void draw(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!enabled || client.world == null || client.player == null || client.options.hudHidden) {
            return;
        }
        float tick = client.getRenderTickCounter().getTickProgress(true);
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        double max = range.value * (double) range.value;
        for (Entity e : client.world.getEntities()) {
            if (!(e instanceof TntEntity tnt) || e.squaredDistanceTo(client.player) > max) {
                continue;
            }
            Vec3d pos = e.getLerpedPos(tick).add(0, e.getHeight() + 0.5, 0);
            WorldToScreen.Point p = WorldToScreen.project(pos, w, h);
            if (p == null) {
                continue;
            }
            float seconds = Math.max(0, tnt.getFuse() - tick) / 20f;
            String text = String.format("%.1fs", seconds);
            int color = 0xFFFFFFFF;
            if (colored.value) {
                float f = MathHelper.clamp(seconds / 4f, 0f, 1f);
                color = 0xFF000000 | MathHelper.hsvToRgb(f / 3f, 1f, 1f);
            }
            float scale = MathHelper.clamp(p.pxPerBlock() / 40f, 0.5f, 2f);
            var m = ctx.getMatrices();
            m.pushMatrix();
            m.translate(p.x(), p.y());
            m.scale(scale, scale);
            int tw = client.textRenderer.getWidth(text);
            if (background.value) {
                ctx.fill(-tw / 2 - 2, -2, tw / 2 + 2, 9, 0x80000000);
            }
            ctx.drawTextWithShadow(client.textRenderer, text, -tw / 2, 0, color);
            m.popMatrix();
        }
    }
}
