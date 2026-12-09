package com.unkclient.mixin;

import com.unkclient.mods.camera.FreelookMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Speclook: while held, moving the mouse turns the camera, not your player. */
@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true, require = 0)
    private void unkclient$freelook(double dx, double dy, CallbackInfo ci) {
        FreelookMod f = FreelookMod.INSTANCE;
        if (f != null && f.active() && (Object) this == MinecraftClient.getInstance().player) {
            f.look(dx, dy);
            ci.cancel();
        }
    }
}
