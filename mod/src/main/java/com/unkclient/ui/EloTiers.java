package com.unkclient.ui;

import net.minecraft.item.Item;
import net.minecraft.item.Items;

/** UNK ELO tiers, from Wood to Netherite, each with a color and an item picture. */
public final class EloTiers {
    public record Tier(String name, int min, int color, Item icon) {
    }

    public static final Tier[] TIERS = {
        new Tier("Netherite", 1900, 0xFF8E6D6D, Items.NETHERITE_INGOT),
        new Tier("Diamond", 1700, 0xFF4FD8E0, Items.DIAMOND),
        new Tier("Emerald", 1500, 0xFF3FD16B, Items.EMERALD),
        new Tier("Gold", 1300, 0xFFF4C430, Items.GOLD_INGOT),
        new Tier("Iron", 1100, 0xFFD8D8D8, Items.IRON_INGOT),
        new Tier("Stone", 900, 0xFF9A9A9A, Items.COBBLESTONE),
        new Tier("Wood", Integer.MIN_VALUE, 0xFFB08850, Items.OAK_PLANKS),
    };

    private EloTiers() {
    }

    public static Tier of(int elo) {
        for (Tier t : TIERS) {
            if (elo >= t.min()) {
                return t;
            }
        }
        return TIERS[TIERS.length - 1];
    }
}
