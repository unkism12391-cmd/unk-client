package com.unkclient.mixin;

import com.unkclient.mods.visual.BlockOutlineMod;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Block Outline: the color and thickness of the outline on the block you're looking at. */
@Mixin(WorldRenderer.class)
public class WorldRendererMixin {
    @ModifyArgs(
        method = "renderTargetBlockOutline",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/WorldRenderer;drawBlockOutline(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;DDDLnet/minecraft/client/render/state/OutlineRenderState;IF)V"),
        require = 0
    )
    private void unkclient$outline(Args args) {
        BlockOutlineMod m = BlockOutlineMod.INSTANCE;
        if (m != null && m.enabled) {
            int color = args.get(6);
            float width = args.get(7);
            args.set(6, m.color(color));
            args.set(7, m.width(width));
        }
    }
}
