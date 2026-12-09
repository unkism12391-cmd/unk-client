package com.unkclient.mixin;

import com.unkclient.profile.ProfileManager;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Keyboard.class)
public class KeyboardMixin {
   @Inject(method = "onKey", at = @At("HEAD"))
   private void unkclient$profileKeys(long window, int action, KeyInput input, CallbackInfo ci) {
      if (action == 1) {
         ProfileManager.onKey(MinecraftClient.getInstance(), input.key());
      }
   }
}
