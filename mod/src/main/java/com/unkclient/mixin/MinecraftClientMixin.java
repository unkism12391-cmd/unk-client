package com.unkclient.mixin;

import com.unkclient.combat.FightTracker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fight tracker: every left-click swing, so swings that miss can be counted. */
@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
    @Shadow
    public HitResult crosshairTarget;

    @Inject(method = "doAttack", at = @At("HEAD"), require = 0)
    private void unkclient$swing(CallbackInfoReturnable<Boolean> cir) {
        FightTracker.onSwing(this.crosshairTarget);
    }
}
