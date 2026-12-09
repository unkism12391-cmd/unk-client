package com.unkclient.ui;

import java.util.Map;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/** Little vanilla pictures (items and player heads) that make UNK's menus feel less flat. */
public final class Icons {
    private static final Map<String, Item> MODS = Map.ofEntries(
        Map.entry("fps", Items.CLOCK),
        Map.entry("cps", Items.STONE_BUTTON),
        Map.entry("ping", Items.ENDER_PEARL),
        Map.entry("coords", Items.COMPASS),
        Map.entry("keystrokes", Items.OAK_SIGN),
        Map.entry("armor_hud", Items.DIAMOND_CHESTPLATE),
        Map.entry("item_counter", Items.CHEST),
        Map.entry("combo", Items.BLAZE_POWDER),
        Map.entry("cooldown", Items.SHIELD),
        Map.entry("crosshair", Items.TARGET),
        Map.entry("hit_color", Items.RED_DYE),
        Map.entry("damage_tint", Items.REDSTONE),
        Map.entry("armor_durability", Items.ANVIL),
        Map.entry("hitboxes", Items.GLASS),
        Map.entry("hurtcam", Items.CARVED_PUMPKIN),
        Map.entry("kill_sounds", Items.NOTE_BLOCK),
        Map.entry("block_outline", Items.WHITE_STAINED_GLASS),
        Map.entry("fog", Items.GRAY_DYE),
        Map.entry("weather", Items.WATER_BUCKET),
        Map.entry("item_physics", Items.APPLE),
        Map.entry("tnt_countdown", Items.TNT),
        Map.entry("motion_blur", Items.FEATHER),
        Map.entry("nick_hider", Items.NAME_TAG),
        Map.entry("zoom", Items.SPYGLASS),
        Map.entry("snaplook", Items.ENDER_EYE),
        Map.entry("freelook", Items.ENDER_EYE),
        Map.entry("waypoints", Items.LODESTONE),
        Map.entry("minimap", Items.FILLED_MAP),
        Map.entry("world_map", Items.MAP),
        Map.entry("tier_tags", Items.GOLD_INGOT),
        Map.entry("sticky_notes", Items.PAPER),
        Map.entry("momentum", Items.SUGAR),
        Map.entry("fight_tracker", Items.DIAMOND_SWORD),
        Map.entry("totem_status", Items.TOTEM_OF_UNDYING),
        Map.entry("potion_timer", Items.POTION),
        Map.entry("inventory_hud", Items.BUNDLE),
        Map.entry("compass", Items.RECOVERY_COMPASS),
        Map.entry("particles", Items.FIREWORK_STAR),
        Map.entry("highlights", Items.END_CRYSTAL),
        Map.entry("phone", Items.BELL),
        Map.entry("party_hud", Items.CAKE));

    private Icons() {
    }

    public static ItemStack mod(String id) {
        return new ItemStack(MODS.getOrDefault(id, Items.COMPARATOR));
    }

    /** An item, gently bobbing when hovered so the menu reacts to you. */
    public static void item(DrawContext ctx, ItemStack stack, int x, int y, boolean hover) {
        int bob = hover ? (int) Math.round(Math.sin(System.currentTimeMillis() / 120.0) * 1.5) : 0;
        ctx.drawItem(stack, x, y + bob);
    }

    /** The player's face, if they're in your world (so their skin is loaded). Returns false if not. */
    public static boolean head(DrawContext ctx, String uuid, int x, int y, int size) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.getNetworkHandler() == null || uuid == null || uuid.length() != 32) {
            return false;
        }
        try {
            UUID id = UUID.fromString(uuid.replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5"));
            var entry = c.getNetworkHandler().getPlayerListEntry(id);
            if (entry == null) {
                return false;
            }
            PlayerSkinDrawer.draw(ctx, entry.getSkinTextures(), x, y, size);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
