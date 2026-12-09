package com.unkclient.content;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.unkclient.social.CosmeticSettings;
import com.unkclient.social.Cosmetics;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Draws cosmetics on players: blocky shapes made of colored boxes (from cosmetics.json), placed on
 * the head, the back or at the feet, turning with the player and moving (spin, bob, flap, orbit).
 */
public final class CosmeticRenderer {
    private static final String[] SLOTS = {"head", "back", "aura"};

    private CosmeticRenderer() {
    }

    /** Which cosmetic a player wears in a slot: yours from settings, others' from UNK's network. */
    static String worn(AbstractClientPlayerEntity p, String slot) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (p == c.player) {
            return CosmeticSettings.slot(slot);
        }
        JsonObject o = Cosmetics.of(p.getUuid());
        return o != null && o.has(slot) ? o.get(slot).getAsString() : "";
    }

    public static void render(WorldRenderContext context) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.world == null || c.player == null) {
            return;
        }
        float tick = c.getRenderTickCounter().getTickProgress(true);
        Vec3d cam = c.gameRenderer.getCamera().getCameraPos();
        VertexConsumer vc = context.consumers().getBuffer(RenderLayers.debugQuads());
        MatrixStack m = context.matrices();
        float time = (System.currentTimeMillis() % 3_600_000L) / 1000f;
        for (AbstractClientPlayerEntity p : c.world.getPlayers()) {
            if (p.isInvisible() || p.squaredDistanceTo(c.player) > 64 * 64) {
                continue;
            }
            if (p == c.player && c.options.getPerspective().isFirstPerson()) {
                continue;
            }
            for (String slot : SLOTS) {
                JsonObject cos = Content.cosmetic(worn(p, slot));
                if (cos == null) {
                    continue;
                }
                drawOne(vc, m, p, cos, cam, tick, time);
            }
        }
    }

    private static void drawOne(VertexConsumer vc, MatrixStack m, AbstractClientPlayerEntity p, JsonObject cos, Vec3d cam, float tick, float time) {
        Vec3d pos = p.getLerpedPos(tick);
        float bodyYaw = MathHelper.lerpAngleDegrees(tick, p.lastBodyYaw, p.bodyYaw);
        String anchor = Content.str(cos, "anchor");
        m.push();
        m.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
        switch (anchor) {
            case "head" -> {
                m.translate(0, p.getEyeHeight(p.getPose()) - 0.12, 0);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-p.getHeadYaw()));
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(p.getPitch(tick)));
            }
            case "back" -> {
                m.translate(0, p.isInSneakingPose() ? 1.1 : 1.4, 0);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));
            }
            default -> m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));
        }
        m.scale(1 / 16f, 1 / 16f, 1 / 16f);
        float spin = Content.num(cos, "spin", 0);
        if (spin != 0) {
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(time * spin));
        }
        float bob = Content.num(cos, "bob", 0);
        if (bob != 0) {
            m.translate(0, MathHelper.sin(time * 2f) * bob, 0);
        }
        boolean rainbow = cos.has("rainbow") && cos.get("rainbow").getAsBoolean();
        if (cos.has("boxes")) {
            int i = 0;
            for (JsonElement el : cos.getAsJsonArray("boxes")) {
                drawBox(vc, m, el.getAsJsonObject(), time, rainbow ? i : -1);
                i++;
            }
        }
        m.pop();
    }

    private static void drawBox(VertexConsumer vc, MatrixStack m, JsonObject b, float time, int rainbowIndex) {
        float[] f = Content.floats(b.getAsJsonArray("from"));
        float[] t = Content.floats(b.getAsJsonArray("to"));
        int rgb = parseColor(Content.str(b, "color"));
        if (rainbowIndex >= 0) {
            rgb = MathHelper.hsvToRgb(((time * 0.3f) + rainbowIndex / 8f) % 1f, 0.9f, 1f);
        }
        int alpha = Math.round(255 * Content.num(b, "alpha", 1f));
        int color = alpha << 24 | (rgb & 0xFFFFFF);
        m.push();
        if (b.has("orbit")) {
            JsonObject o = b.getAsJsonObject("orbit");
            float angle = time * Content.num(o, "speed", 90) + Content.num(o, "phase", 0);
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(angle));
            m.translate(Content.num(o, "radius", 10), 0, 0);
        }
        if (b.has("flap")) {
            JsonObject fl = b.getAsJsonObject("flap");
            float px = Content.num(fl, "pivotX", 0);
            float py = f[1];
            float angle = MathHelper.sin(time * Content.num(fl, "speed", 2) * (float) Math.PI) * Content.num(fl, "amplitude", 15) * Content.num(fl, "side", 1);
            m.translate(px, py, 0);
            if ("z".equals(Content.str(fl, "axis"))) {
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(angle));
            } else {
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(angle));
            }
            m.translate(-px, -py, 0);
        }
        Matrix4f mat = m.peek().getPositionMatrix();
        box(vc, mat, f[0], f[1], f[2], t[0], t[1], t[2], color);
        m.pop();
    }

    private static int parseColor(String s) {
        try {
            return Integer.parseInt(s.replace("#", ""), 16);
        } catch (RuntimeException e) {
            return 0xFFFFFF;
        }
    }

    private static void box(VertexConsumer vc, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, int c) {
        // Slightly darker sides and bottom, so the blocks read as 3D.
        int side = shade(c, 0.8f);
        int bottom = shade(c, 0.6f);
        quad(vc, m, c, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1);
        quad(vc, m, bottom, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2);
        quad(vc, m, side, x1, y1, z1, x1, y2, z1, x2, y2, z1, x2, y1, z1);
        quad(vc, m, side, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2);
        quad(vc, m, side, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1);
        quad(vc, m, side, x2, y1, z1, x2, y2, z1, x2, y2, z2, x2, y1, z2);
    }

    private static int shade(int argb, float k) {
        int r = (int) (((argb >> 16) & 0xFF) * k);
        int g = (int) (((argb >> 8) & 0xFF) * k);
        int b = (int) ((argb & 0xFF) * k);
        return (argb & 0xFF000000) | r << 16 | g << 8 | b;
    }

    private static void quad(VertexConsumer vc, Matrix4f m, int c, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz) {
        vc.vertex(m, ax, ay, az).color(c);
        vc.vertex(m, bx, by, bz).color(c);
        vc.vertex(m, cx, cy, cz).color(c);
        vc.vertex(m, dx, dy, dz).color(c);
        vc.vertex(m, dx, dy, dz).color(c);
        vc.vertex(m, cx, cy, cz).color(c);
        vc.vertex(m, bx, by, bz).color(c);
        vc.vertex(m, ax, ay, az).color(c);
    }

    /** Flame trail and the like: particles behind moving players. */
    public static void tick() {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.world == null || c.player == null) {
            return;
        }
        for (AbstractClientPlayerEntity p : c.world.getPlayers()) {
            JsonObject cos = Content.cosmetic(worn(p, "aura"));
            if (cos == null || !cos.has("trail") || p.isInvisible()) {
                continue;
            }
            double dx = p.getX() - p.lastX;
            double dz = p.getZ() - p.lastZ;
            if (dx * dx + dz * dz < 0.002) {
                continue;
            }
            var particle = "soul".equals(Content.str(cos, "trail")) ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME;
            for (int i = 0; i < 2; i++) {
                c.particleManager.addParticle(particle, p.getX() - dx * i, p.getY() + 0.05, p.getZ() - dz * i, 0, 0.01, 0);
            }
        }
    }
}
