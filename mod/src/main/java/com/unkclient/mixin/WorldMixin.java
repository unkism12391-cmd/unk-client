package com.unkclient.mixin;

import com.unkclient.mods.visual.WeatherMod;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Weather Changer: what rain and thunder look like on your screen (the server's weather is untouched). */
@Mixin(World.class)
public class WorldMixin {
    @Inject(method = "getRainGradient", at = @At("RETURN"), cancellable = true, require = 0)
    private void unkclient$rain(float delta, CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof ClientWorld && WeatherMod.INSTANCE != null) {
            float r = WeatherMod.INSTANCE.rain();
            if (r >= 0f) {
                cir.setReturnValue(r);
            }
        }
    }

    @Inject(method = "getThunderGradient", at = @At("RETURN"), cancellable = true, require = 0)
    private void unkclient$thunder(float delta, CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof ClientWorld && WeatherMod.INSTANCE != null) {
            float t = WeatherMod.INSTANCE.thunder();
            if (t >= 0f) {
                cir.setReturnValue(t);
            }
        }
    }
}
