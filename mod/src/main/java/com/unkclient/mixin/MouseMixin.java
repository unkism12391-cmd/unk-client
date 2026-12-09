package com.unkclient.mixin;

import com.unkclient.mods.camera.ZoomMod;
import com.unkclient.mods.hud.CpsMod;
import com.unkclient.mods.hud.KeystrokesMod;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Real mouse presses and scrolls: for the CPS counter, keystrokes, and scroll-to-zoom. */
@Mixin(Mouse.class)
public class MouseMixin {
    @Inject(method = "onMouseButton", at = @At("HEAD"), require = 0)
    private void unkclient$countClick(long window, MouseInput input, int action, CallbackInfo ci) {
        if (action == 1) {
            CpsMod.onClick(input.button());
        }
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true, require = 0)
    private void unkclient$scroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        KeystrokesMod.onScroll(vertical);
        if (ZoomMod.INSTANCE != null && ZoomMod.INSTANCE.onScroll(vertical)) {
            ci.cancel(); // used for zoom, so the hotbar doesn't change
        }
    }
}
