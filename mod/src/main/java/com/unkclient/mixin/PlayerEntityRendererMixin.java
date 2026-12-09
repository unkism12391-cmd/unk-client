package com.unkclient.mixin;

import com.unkclient.mods.social.TierTagsMod;
import com.unkclient.social.Cosmetics;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The name above a player's head: adds their PvP tier and, for UNK players, the UNK badge. */
@Mixin(PlayerEntityRenderer.class)
public class PlayerEntityRendererMixin {
    @Inject(
        method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V",
        at = @At("RETURN"),
        require = 0
    )
    private void unkclient$nametag(PlayerLikeEntity entity, PlayerEntityRenderState state, float tickProgress, CallbackInfo ci) {
        if (state.displayName == null) {
            return;
        }
        Text name = state.displayName;
        if (TierTagsMod.INSTANCE != null) {
            name = TierTagsMod.INSTANCE.decorate(entity.getName().getString(), name);
        }
        if (Cosmetics.badge(entity.getUuid())) {
            name = Text.empty().append(Text.literal("✦ ").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xFF55FF)))).append(name);
        }
        var totems = com.unkclient.mods.hud.TotemMod.INSTANCE;
        if (totems != null && totems.enabled && totems.nametags.value) {
            int pops = totems.pops(entity.getUuid());
            if (pops > 0) {
                name = Text.empty().append(name).append(Text.literal(" [" + pops + " pop" + (pops == 1 ? "" : "s") + "]").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xFFAA00))));
            }
        }
        state.displayName = name;
    }
}
