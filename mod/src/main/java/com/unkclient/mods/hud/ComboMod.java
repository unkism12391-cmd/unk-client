package com.unkclient.mods.hud;

import com.unkclient.mods.HudMod;
import com.unkclient.mods.Mods;
import com.unkclient.mods.Option;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ActionResult;

/** Counts hits in a row. It resets when you get hit or stop hitting for a while. */
public class ComboMod extends HudMod {
    private static int combo;
    private static long lastHitAt;
    private static int lastHurtTime;

    private final Option.Int timeout = add(new Option.Int("timeout", "Combo Ends After", 3, 1, 10, 1, " s"));
    private final Option.Bool hideAtZero = add(new Option.Bool("hide_zero", "Hide When No Combo", true));

    public ComboMod() {
        super("combo", "Combo Counter", "Counts how many hits you land in a row. Getting hit or waiting too long resets it.", 0.47, 0.62, false);
    }

    public static void init() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient() && entity instanceof LivingEntity) {
                ComboMod mod = instance();
                long gap = mod == null ? 3000 : mod.timeout.value * 1000L;
                long now = System.currentTimeMillis();
                combo = now - lastHitAt > gap ? 1 : combo + 1;
                lastHitAt = now;
            }
            return ActionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) {
                combo = 0;
                return;
            }
            int hurt = client.player.hurtTime;
            if (hurt > lastHurtTime) {
                combo = 0; // you got hit
            }
            lastHurtTime = hurt;
            ComboMod mod = instance();
            if (mod != null && System.currentTimeMillis() - lastHitAt > mod.timeout.value * 1000L) {
                combo = 0;
            }
        });
    }

    private static ComboMod instance() {
        for (var m : Mods.all()) {
            if (m instanceof ComboMod c) {
                return c;
            }
        }
        return null;
    }

    private String text(boolean preview) {
        int c = preview && combo == 0 ? 5 : combo;
        return c + " Combo";
    }

    @Override
    public boolean visible() {
        return !(hideAtZero.value && combo == 0);
    }

    @Override
    public int width() {
        return textBoxWidth(text(true));
    }

    @Override
    public int height() {
        return 16;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview) {
        textBox(ctx, text(preview));
    }
}
