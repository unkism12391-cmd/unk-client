package com.unkclient.mods.camera;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** Changes how much your screen shakes when you get hit (0% = no shake at all). */
public class HurtcamMod extends Mod {
    public static HurtcamMod INSTANCE;

    private final Option.Int strength = add(new Option.Int("strength", "Shake Strength", 0, 0, 200, 5, "%"));
    private final Option.Bool deathTilt = add(new Option.Bool("death_tilt", "Tilt When Dead", true));

    public HurtcamMod() {
        super("hurtcam", "Hurtcam", Category.COMBAT, "Changes how much your screen shakes when you get hit. 0% removes it, 100% is normal.", false);
        INSTANCE = this;
    }

    /** Replaces vanilla's hurt tilt. Same math, scaled by the strength setting. */
    public void tilt(MatrixStack matrices, float tickProgress) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!(client.getCameraEntity() instanceof LivingEntity living)) {
            return;
        }
        float f = living.hurtTime - tickProgress;
        if (living.isDead() && deathTilt.value) {
            float g = Math.min(living.deathTime + tickProgress, 20.0F);
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(40.0F - 8000.0F / (g + 200.0F)));
        }
        if (f < 0.0F || strength.value == 0) {
            return;
        }
        f /= living.maxHurtTime;
        f = MathHelper.sin(f * f * f * f * (float) Math.PI);
        float yaw = living.getDamageTiltYaw();
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yaw));
        float h = (float) (-f * 14.0 * client.options.getDamageTiltStrength().getValue() * (strength.value / 100.0));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(h));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
    }
}
