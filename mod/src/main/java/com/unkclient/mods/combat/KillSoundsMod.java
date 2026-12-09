package com.unkclient.mods.combat;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;

/** Plays a sound when something you hit recently dies. Only you hear it. */
public class KillSoundsMod extends Mod {
    public static KillSoundsMod INSTANCE;
    private static final long CREDIT_MS = 5000;

    private static final String[] NAMES = {"Ding (XP)", "Level Up", "Bell", "Anvil", "Arrow Hit", "Pling", "Totem", "Blaze Death"};
    private final Option.Choice sound = add(new Option.Choice("sound", "Sound", 0, NAMES));
    private final Option.Int volume = add(new Option.Int("volume", "Volume", 100, 10, 200, 10, "%"));
    private final Option.Int pitch = add(new Option.Int("pitch", "Pitch", 100, 50, 200, 5, "%"));
    private final Option.Bool playersOnly = add(new Option.Bool("players_only", "Players Only", true));

    /** Entity id -> when you last hit it. */
    private final Map<Integer, Long> recent = new HashMap<>();

    public KillSoundsMod() {
        super("kill_sounds", "Kill Sounds", Category.COMBAT, "Plays a sound when a player (or mob) you hit dies. Pick the sound, volume and pitch.", false);
        INSTANCE = this;
    }

    public void init() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (enabled && world.isClient() && entity instanceof LivingEntity && (!playersOnly.value || entity instanceof PlayerEntity)) {
                recent.put(entity.getId(), System.currentTimeMillis());
            }
            return ActionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.world == null || recent.isEmpty()) {
                recent.clear();
                return;
            }
            long now = System.currentTimeMillis();
            Iterator<Map.Entry<Integer, Long>> it = recent.entrySet().iterator();
            while (it.hasNext()) {
                var e = it.next();
                if (now - e.getValue() > CREDIT_MS) {
                    it.remove();
                    continue;
                }
                Entity ent = client.world.getEntityById(e.getKey());
                if (ent instanceof LivingEntity living && (living.isDead() || living.getHealth() <= 0f)) {
                    play(client);
                    it.remove();
                }
            }
        });
    }

    private SoundEvent event() {
        return switch (sound.value) {
            case 1 -> SoundEvents.ENTITY_PLAYER_LEVELUP;
            case 2 -> SoundEvents.BLOCK_NOTE_BLOCK_BELL.value();
            case 3 -> SoundEvents.BLOCK_ANVIL_LAND;
            case 4 -> SoundEvents.ENTITY_ARROW_HIT_PLAYER;
            case 5 -> SoundEvents.BLOCK_NOTE_BLOCK_PLING.value();
            case 6 -> SoundEvents.ITEM_TOTEM_USE;
            case 7 -> SoundEvents.ENTITY_BLAZE_DEATH;
            default -> SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
        };
    }

    private void play(MinecraftClient client) {
        client.getSoundManager().play(PositionedSoundInstance.ui(event(), pitch.value / 100f, volume.value / 100f));
    }
}
