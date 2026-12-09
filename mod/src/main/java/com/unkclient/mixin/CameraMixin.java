package com.unkclient.mixin;

import com.unkclient.mods.camera.FreelookMod;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Speclook: the camera uses its own rotation instead of the player's. */
@Mixin(Camera.class)
public class CameraMixin {
    @ModifyArgs(
        method = "update",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V"),
        require = 0
    )
    private void unkclient$freelook(Args args) {
        FreelookMod f = FreelookMod.INSTANCE;
        if (f != null && f.active()) {
            args.set(0, f.yaw());
            args.set(1, f.pitch());
        }
    }
}
