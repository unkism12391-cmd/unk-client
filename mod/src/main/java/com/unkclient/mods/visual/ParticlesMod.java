package com.unkclient.mods.visual;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.ActionResult;

/** More (or different) particles when you hit something: crits, sharpness sparks and colored dust. */
public class ParticlesMod extends Mod {
    public static ParticlesMod INSTANCE;

    private final Option.Choice crits = add(new Option.Choice("crits", "Crit Particles", 1, "Off", "On Crits (vanilla)", "Every Hit"));
    private final Option.Bool sharp = add(new Option.Bool("sharp", "Sharpness Sparks Every Hit", false));
    private final Option.Int multiplier = add(new Option.Int("multiplier", "Amount", 2, 1, 5, 1, "x"));
    private final Option.Bool dust = add(new Option.Bool("dust", "Colored Dust Burst", false));
    private final Option.Color dustColor = add(new Option.Color("dust_color", "Dust Color", 0xFFAA00FF, false));

    public ParticlesMod() {
        super("particles", "Custom Particles", Category.VISUAL, "More or different hit particles: crit stars, sharpness sparks and a colored dust burst. Only you see them.", false);
        INSTANCE = this;
    }

    public void init() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (enabled && world.isClient() && entity instanceof LivingEntity && player == MinecraftClient.getInstance().player) {
                spawn(entity);
            }
            return ActionResult.PASS;
        });
    }

    private void spawn(net.minecraft.entity.Entity target) {
        var pm = MinecraftClient.getInstance().particleManager;
        var me = MinecraftClient.getInstance().player;
        boolean crit = me != null && me.fallDistance > 0 && !me.isOnGround();
        int n = multiplier.value;
        for (int i = 0; i < n; i++) {
            if (crits.value == 2 || (crits.value == 1 && crit && i > 0)) {
                pm.addEmitter(target, ParticleTypes.CRIT);
            }
            if (sharp.value) {
                pm.addEmitter(target, ParticleTypes.ENCHANTED_HIT);
            }
        }
        if (dust.value) {
            var box = target.getBoundingBox();
            var rand = target.getRandom();
            DustParticleEffect effect = new DustParticleEffect(dustColor.value & 0xFFFFFF, 1.2f);
            for (int i = 0; i < 12 * n; i++) {
                double x = box.minX + rand.nextDouble() * (box.maxX - box.minX);
                double y = box.minY + rand.nextDouble() * (box.maxY - box.minY);
                double z = box.minZ + rand.nextDouble() * (box.maxZ - box.minZ);
                pm.addParticle(effect, x, y, z, 0, 0, 0);
            }
        }
    }
}
