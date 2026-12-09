package com.unkclient.mixin;

import com.unkclient.mods.visual.FogMod;
import net.minecraft.client.render.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Fog Customizer: changes the fog distances and color just before they're sent to the GPU. */
@Mixin(FogRenderer.class)
public class FogRendererMixin {
    @ModifyArgs(
        method = "applyFog(Lnet/minecraft/client/render/Camera;ILnet/minecraft/client/render/RenderTickCounter;FLnet/minecraft/client/world/ClientWorld;)Lorg/joml/Vector4f;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/fog/FogRenderer;applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V"),
        require = 0
    )
    private void unkclient$fog(Args args) {
        FogMod m = FogMod.INSTANCE;
        if (m == null || !m.enabled) {
            return;
        }
        float[] f = new float[6];
        for (int i = 0; i < 6; i++) {
            f[i] = args.get(3 + i);
        }
        Vector4f color = args.get(2);
        m.adjust(f, color);
        for (int i = 0; i < 6; i++) {
            args.set(3 + i, f[i]);
        }
    }
}
