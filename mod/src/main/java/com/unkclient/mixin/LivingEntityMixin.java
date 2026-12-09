package com.unkclient.mixin;

import com.unkclient.mods.hud.TotemMod;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Totem Status: status 35 is the "used a totem" signal everyone nearby receives. */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {
    @Inject(method = "handleStatus", at = @At("HEAD"), require = 0)
    private void unkclient$totemPop(byte status, CallbackInfo ci) {
        if (status == 35 && TotemMod.INSTANCE != null) {
            TotemMod.INSTANCE.onPop((LivingEntity) (Object) this);
        }
    }
}
