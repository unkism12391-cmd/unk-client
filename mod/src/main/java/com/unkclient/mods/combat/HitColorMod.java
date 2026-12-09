package com.unkclient.mods.combat;

import com.unkclient.UnkClient;
import com.unkclient.mixin.OverlayTextureAccessor;
import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;

/**
 * The color players and mobs flash when they get hit. Minecraft keeps that red in a tiny
 * "overlay" texture; this repaints it in your color (and puts the red back when you turn it off).
 */
public class HitColorMod extends Mod {
    public static HitColorMod INSTANCE;
    private static final int VANILLA = 0xB2FF0000;

    private final Option.Color color = add(new Option.Color("color", "Hit Color", 0xB200AAFF, true));

    private int applied = VANILLA;

    public HitColorMod() {
        super("hit_color", "Hit Color", Category.COMBAT, "Changes the color players and mobs flash when they get hit. See-through amount works too.", false);
        INSTANCE = this;
    }

    /** Called every tick: repaints the overlay if the wanted color changed. */
    public void tick() {
        int want = enabled ? color.value : VANILLA;
        if (want == applied) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.gameRenderer == null) {
            return;
        }
        try {
            var texture = ((OverlayTextureAccessor) client.gameRenderer.getOverlayTexture()).unkclient$texture();
            NativeImage img = texture.getImage();
            if (img == null) {
                return;
            }
            for (int y = 0; y < 8; y++) {
                for (int x = 0; x < 16; x++) {
                    img.setColorArgb(x, y, want);
                }
            }
            texture.upload();
            applied = want;
        } catch (RuntimeException e) {
            UnkClient.LOGGER.warn("Hit Color: couldn't repaint the hit overlay", e);
            applied = want; // don't retry every tick
        }
    }
}
