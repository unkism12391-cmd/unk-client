package com.unkclient.mixin;

import com.unkclient.content.Emotes;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Emotes: after vanilla poses a player, the emote's pose goes on top. */
@Mixin(PlayerEntityModel.class)
public class PlayerEntityModelMixin {
    @Inject(
        method = "setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V",
        at = @At("TAIL"),
        require = 0
    )
    private void unkclient$emote(PlayerEntityRenderState state, CallbackInfo ci) {
        Emotes.pose((PlayerEntityModel) (Object) this, state.id);
    }
}
