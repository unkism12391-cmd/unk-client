package com.unkclient.mixin;

import com.unkclient.mods.combat.ArmorDurabilityMod;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.equipment.EquipmentModel;
import net.minecraft.client.render.entity.equipment.EquipmentRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.equipment.EquipmentAsset;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Armor Durability Colors: while a piece of armor is drawn, its tint comes from how much
 * durability it has left. Remember which item is being drawn, then swap the layer color.
 */
@Mixin(EquipmentRenderer.class)
public class EquipmentRendererMixin {
    @Unique
    private static ItemStack unkclient$drawing;

    @Inject(method = "render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;II)V", at = @At("HEAD"), require = 0)
    private void unkclient$start(EquipmentModel.LayerType layerType, RegistryKey<EquipmentAsset> assetKey, Model<?> model, Object state,
                                 ItemStack stack, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, Identifier textureId,
                                 int outlineColor, int initialOrder, CallbackInfo ci) {
        unkclient$drawing = stack;
    }

    @Inject(method = "render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;II)V", at = @At("RETURN"), require = 0)
    private void unkclient$end(EquipmentModel.LayerType layerType, RegistryKey<EquipmentAsset> assetKey, Model<?> model, Object state,
                               ItemStack stack, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, Identifier textureId,
                               int outlineColor, int initialOrder, CallbackInfo ci) {
        unkclient$drawing = null;
    }

    @Inject(method = "getDyeColor", at = @At("RETURN"), cancellable = true, require = 0)
    private static void unkclient$tint(EquipmentModel.Layer layer, int dyeColor, CallbackInfoReturnable<Integer> cir) {
        ArmorDurabilityMod m = ArmorDurabilityMod.INSTANCE;
        if (m == null || !m.enabled || unkclient$drawing == null || cir.getReturnValue() == 0) {
            return;
        }
        int tint = m.tint(unkclient$drawing);
        if (tint != 0) {
            cir.setReturnValue(tint);
        }
    }
}
