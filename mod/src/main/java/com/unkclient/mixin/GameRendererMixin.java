package com.unkclient.mixin;

import com.unkclient.mods.ZoomState;
import com.unkclient.mods.camera.HurtcamMod;
import com.unkclient.mods.camera.ZoomMod;
import com.unkclient.mods.visual.MotionBlurMod;
import com.unkclient.phone.PovCapture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hooks in the game renderer. Every one has require = 0: if a game update moves something, the
 * game still starts and only that one feature stops working.
 */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Shadow
    @Final
    private MinecraftClient client;

    /** Zoom moves toward its target once per frame. */
    @Inject(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V", at = @At("HEAD"), require = 0)
    private void unkclient$frameStart(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        if (ZoomMod.INSTANCE != null) {
            ZoomMod.INSTANCE.frame();
        }
    }

    /** POV for calls: grabbed after the world is drawn and before the GUI (see PovCapture). */
    @Inject(
        method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/state/GuiRenderState;clear()V"),
        require = 0
    )
    private void unkclient$capturePov(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        PovCapture.afterWorld(this.client);
    }

    /** Motion blur keeps a copy of the finished frame. */
    @Inject(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V", at = @At("TAIL"), require = 0)
    private void unkclient$frameEnd(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        if (MotionBlurMod.INSTANCE != null) {
            MotionBlurMod.INSTANCE.endOfFrame();
        }
    }

    /** Zoom narrows the field of view. */
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true, require = 0)
    private void unkclient$zoom(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        float f = ZoomState.fovFactor();
        if (f != 1f) {
            cir.setReturnValue(cir.getReturnValue() * f);
        }
    }

    /** Hurtcam replaces the screen shake when hit. */
    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true, require = 0)
    private void unkclient$hurtcam(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
        if (HurtcamMod.INSTANCE != null && HurtcamMod.INSTANCE.enabled) {
            HurtcamMod.INSTANCE.tilt(matrices, tickProgress);
            ci.cancel();
        }
    }
}
