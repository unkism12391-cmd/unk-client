package com.unkclient.mixin;

import com.unkclient.mods.visual.NickHiderMod;
import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.Style;
import net.minecraft.text.TextVisitFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Nick Hider: nearly all text Minecraft draws passes through these two methods one piece at a
 * time, so swapping names here hides them in chat, the tab list, nametags and scoreboards.
 */
@Mixin(TextVisitFactory.class)
public class TextVisitFactoryMixin {
    @Unique
    private static boolean unkclient$inside;

    @Inject(method = "visitFormatted(Ljava/lang/String;ILnet/minecraft/text/Style;Lnet/minecraft/text/Style;Lnet/minecraft/text/CharacterVisitor;)Z",
        at = @At("HEAD"), cancellable = true, require = 0)
    private static void unkclient$formatted(String text, int startIndex, Style startingStyle, Style resetStyle, CharacterVisitor visitor, CallbackInfoReturnable<Boolean> cir) {
        NickHiderMod m = NickHiderMod.INSTANCE;
        if (unkclient$inside || startIndex != 0 || m == null || !m.enabled) {
            return;
        }
        String swapped = m.apply(text);
        if (swapped.equals(text)) {
            return;
        }
        unkclient$inside = true;
        try {
            cir.setReturnValue(TextVisitFactory.visitFormatted(swapped, 0, startingStyle, resetStyle, visitor));
        } finally {
            unkclient$inside = false;
        }
    }

    @Inject(method = "visitForwards", at = @At("HEAD"), cancellable = true, require = 0)
    private static void unkclient$forwards(String text, Style style, CharacterVisitor visitor, CallbackInfoReturnable<Boolean> cir) {
        NickHiderMod m = NickHiderMod.INSTANCE;
        if (unkclient$inside || m == null || !m.enabled) {
            return;
        }
        String swapped = m.apply(text);
        if (swapped.equals(text)) {
            return;
        }
        unkclient$inside = true;
        try {
            cir.setReturnValue(TextVisitFactory.visitForwards(swapped, style, visitor));
        } finally {
            unkclient$inside = false;
        }
    }
}
