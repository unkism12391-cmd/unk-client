package com.unkclient.mixin;

import com.unkclient.mods.combat.HitboxMod;
import net.minecraft.client.render.debug.EntityHitboxDebugRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Combat Hitboxes: who gets a hitbox, and what color each part is. */
@Mixin(EntityHitboxDebugRenderer.class)
public class HitboxRendererMixin {
    @Unique
    private Entity unkclient$entity;

    @Inject(method = "drawHitbox", at = @At("HEAD"), cancellable = true, require = 0)
    private void unkclient$filter(Entity entity, float tickProgress, boolean inLocalServer, CallbackInfo ci) {
        unkclient$entity = entity;
        HitboxMod m = HitboxMod.INSTANCE;
        if (m != null && !m.shows(entity)) {
            ci.cancel();
        }
    }

    /** The box itself. */
    @ModifyArg(method = "drawHitbox", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/DrawStyle;stroked(I)Lnet/minecraft/client/render/DrawStyle;", ordinal = 0), require = 0)
    private int unkclient$boxColor(int color) {
        HitboxMod m = HitboxMod.INSTANCE;
        return m == null || unkclient$entity == null ? color : m.boxColor(unkclient$entity, color);
    }

    /** The red line at eye height (fully see-through when turned off). */
    @ModifyArg(method = "drawHitbox", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/DrawStyle;stroked(I)Lnet/minecraft/client/render/DrawStyle;", ordinal = 2), require = 0)
    private int unkclient$eyeColor(int color) {
        HitboxMod m = HitboxMod.INSTANCE;
        return m == null || m.eyeLine() ? color : 0;
    }

    /** The blue look-direction arrow. */
    @ModifyArg(method = "drawHitbox", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/debug/gizmo/GizmoDrawing;arrow(Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;I)Lnet/minecraft/world/debug/gizmo/VisibilityConfigurable;", ordinal = 0), index = 2, require = 0)
    private int unkclient$arrowColor(int color) {
        HitboxMod m = HitboxMod.INSTANCE;
        return m == null || m.lookLine() ? color : 0;
    }
}
