package com.unkclient.mods.visual;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.unkclient.UnkClient;
import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Motion blur: each frame, the last frame is laid faintly over the new one, so movement leaves a
 * trail. At the end of every frame the picture is copied into a texture; the next frame draws
 * that texture see-through before the HUD. Off while a menu is open.
 */
public class MotionBlurMod extends Mod {
    public static MotionBlurMod INSTANCE;
    private static final Identifier LAST_FRAME = Identifier.of("unkclient", "motion_blur");

    private final Option.Int strength = add(new Option.Int("strength", "Strength", 50, 5, 90, 5, "%"));

    private NativeImageBackedTexture texture;
    private int texW;
    private int texH;
    private boolean hasFrame;
    private boolean broken;

    public MotionBlurMod() {
        super("motion_blur", "Motion Blur", Category.VISUAL, "Adds a blur trail when you move or turn. Higher strength = longer trail.", false);
        INSTANCE = this;
    }

    private boolean running() {
        MinecraftClient c = MinecraftClient.getInstance();
        return enabled && !broken && c.world != null && c.currentScreen == null;
    }

    /** Before the HUD: lay the last frame over this one. */
    public void drawLastFrame(DrawContext ctx) {
        if (!running() || !hasFrame || texture == null) {
            hasFrame = false;
            return;
        }
        int alpha = Math.round(strength.value / 100f * 255f);
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        // The copy is stored bottom row first (how the GPU keeps it), so it's drawn flipped.
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, LAST_FRAME, 0, 0, 0, texH, w, h, texW, -texH, texW, texH, alpha << 24 | 0xFFFFFF);
    }

    /** End of the frame: keep a copy of what's on screen for the next one. */
    public void endOfFrame() {
        if (!running()) {
            hasFrame = false;
            return;
        }
        try {
            MinecraftClient client = MinecraftClient.getInstance();
            Framebuffer fb = client.getFramebuffer();
            GpuTexture src = fb.getColorAttachment();
            if (src == null) {
                return;
            }
            int w = fb.textureWidth;
            int h = fb.textureHeight;
            if (texture == null || texW != w || texH != h) {
                if (texture != null) {
                    client.getTextureManager().destroyTexture(LAST_FRAME);
                }
                texture = new NativeImageBackedTexture(() -> "UNK motion blur", w, h, false);
                texW = w;
                texH = h;
                client.getTextureManager().registerTexture(LAST_FRAME, texture);
                hasFrame = false;
            }
            RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(src, texture.getGlTexture(), 0, 0, 0, 0, 0, w, h);
            hasFrame = true;
        } catch (Throwable t) {
            broken = true; // stop trying for this session; the game keeps running normally
            hasFrame = false;
            UnkClient.LOGGER.error("Motion Blur couldn't copy the frame, turning it off for now", t);
        }
    }
}
