package com.unkclient.mods.combat;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.debug.DebugHudEntries;
import net.minecraft.client.gui.hud.debug.DebugHudEntryVisibility;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Combat hitboxes: Minecraft's own hitbox boxes (the F3+B ones), with your colors, a different
 * color while the target is being hit, and filters for who gets one.
 */
public class HitboxMod extends Mod {
    public static HitboxMod INSTANCE;

    private final Option.Choice who = add(new Option.Choice("who", "Show On", 0, "Players", "Players and Mobs", "Everything"));
    private final Option.Color playerColor = add(new Option.Color("player_color", "Player Color", 0xFFFFFFFF, true));
    private final Option.Color mobColor = add(new Option.Color("mob_color", "Mob Color", 0xFFFFFF55, true));
    private final Option.Color otherColor = add(new Option.Color("other_color", "Other Color", 0xFFAAAAAA, true));
    private final Option.Color hurtColor = add(new Option.Color("hurt_color", "Color When Hit", 0xFFFF5555, true));
    private final Option.Bool eyeLine = add(new Option.Bool("eye_line", "Eye Height Line", true));
    private final Option.Bool lookLine = add(new Option.Bool("look_line", "Look Direction Arrow", true));

    private boolean turnedOn;

    public HitboxMod() {
        super("hitboxes", "Combat Hitboxes", Category.COMBAT, "Shows hitboxes with your own colors, turns them red while someone is being hit, and lets you pick who gets one.", false);
        INSTANCE = this;
    }

    /** Keeps vanilla's hitbox view on while this mod is on (and turns it back off after). */
    public void tick() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.debugHudEntryList == null) {
            return;
        }
        if (enabled && !turnedOn) {
            client.debugHudEntryList.setEntryVisibility(DebugHudEntries.ENTITY_HITBOXES, DebugHudEntryVisibility.ALWAYS_ON);
            turnedOn = true;
        } else if (!enabled && turnedOn) {
            client.debugHudEntryList.setEntryVisibility(DebugHudEntries.ENTITY_HITBOXES, DebugHudEntryVisibility.NEVER);
            turnedOn = false;
        }
    }

    /** False hides this entity's hitbox. */
    public boolean shows(Entity e) {
        if (!enabled) {
            return true;
        }
        return switch (who.value) {
            case 0 -> e instanceof PlayerEntity;
            case 1 -> e instanceof LivingEntity;
            default -> true;
        };
    }

    public int boxColor(Entity e, int vanilla) {
        if (!enabled) {
            return vanilla;
        }
        if (e instanceof LivingEntity l && l.hurtTime > 0) {
            return hurtColor.value;
        }
        if (e instanceof PlayerEntity) {
            return playerColor.value;
        }
        return e instanceof LivingEntity ? mobColor.value : otherColor.value;
    }

    public boolean eyeLine() {
        return !enabled || eyeLine.value;
    }

    public boolean lookLine() {
        return !enabled || lookLine.value;
    }
}
