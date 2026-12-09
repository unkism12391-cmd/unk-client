package com.unkclient.mixin;

import com.unkclient.mods.visual.ItemPhysicsMod;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Item Physics: dropped items lie flat (or just stop bobbing) instead of floating and spinning. */
@Mixin(ItemEntityRenderer.class)
public class ItemEntityRendererMixin {
    @Shadow
    @Final
    private Random random;

    @Inject(
        method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
        at = @At("HEAD"),
        cancellable = true,
        require = 0
    )
    private void unkclient$physics(ItemEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera, CallbackInfo ci) {
        ItemPhysicsMod m = ItemPhysicsMod.INSTANCE;
        if (m == null || !m.enabled || state.itemRenderState.isEmpty()) {
            return;
        }
        Box box = state.itemRenderState.getModelBoundingBox();
        float spin = m.spin.value ? ItemEntity.getRotation(state.age, state.uniqueOffset) : 0f;
        float turn = m.randomTurn.value ? state.uniqueOffset : 0f;
        matrices.push();
        if (m.style.value == 0) {
            // Lie flat: tip it onto its back, lifted so its lowest point touches the ground.
            matrices.translate(0.0F, (float) box.maxZ + 0.01F, 0.0F);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotation(turn + spin));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0F));
        } else {
            // Upright, resting on the ground, no bobbing.
            matrices.translate(0.0F, -(float) box.minY + 0.0625F, 0.0F);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotation(turn + spin));
        }
        ItemEntityRenderer.render(matrices, queue, state.light, state, this.random, box);
        matrices.pop();
        ci.cancel();
    }
}
