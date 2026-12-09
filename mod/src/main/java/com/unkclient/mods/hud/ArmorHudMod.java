package com.unkclient.mods.hud;

import com.unkclient.mods.HudMod;
import com.unkclient.mods.Option;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.MathHelper;

/** Your armor and held items with their durability, laid out how you like. */
public class ArmorHudMod extends HudMod {
    private final Option.Choice orientation = add(new Option.Choice("orientation", "Layout", 0, "Vertical", "Horizontal"));
    private final Option.Choice durability = add(new Option.Choice("durability", "Durability As", 0, "Number", "Percent", "Number / Max", "Bar only", "Hidden"));
    private final Option.Bool colorByDurability = add(new Option.Bool("color_by_durability", "Color Text by Durability", true));
    private final Option.Bool bars = add(new Option.Bool("bars", "Durability Bars on Items", true));
    private final Option.Bool mainHand = add(new Option.Bool("main_hand", "Show Main Hand", true));
    private final Option.Bool offHand = add(new Option.Bool("off_hand", "Show Off Hand", true));
    private final Option.Bool counts = add(new Option.Bool("counts", "Show Stack Counts", true));
    private final Option.Bool reverse = add(new Option.Bool("reverse", "Boots First", false));
    private final Option.Choice textSide = add(new Option.Choice("text_side", "Text Side (Vertical)", 0, "Right", "Left"));

    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public ArmorHudMod() {
        super("armor_hud", "Armor HUD", "Shows your armor and held items with durability. Choose the layout, how durability is shown, and the colors.", 0.88, 0.55, false);
        background.value = false;
    }

    private List<ItemStack> stacks(boolean preview) {
        List<ItemStack> out = new ArrayList<>();
        PlayerEntity p = mc().player;
        if (p != null) {
            for (EquipmentSlot s : ARMOR) {
                ItemStack st = p.getEquippedStack(s);
                if (!st.isEmpty()) {
                    out.add(st);
                }
            }
            if (reverse.value) {
                java.util.Collections.reverse(out);
            }
            if (mainHand.value && !p.getMainHandStack().isEmpty()) {
                out.add(p.getMainHandStack());
            }
            if (offHand.value && !p.getOffHandStack().isEmpty()) {
                out.add(p.getOffHandStack());
            }
        }
        if (out.isEmpty() && preview) {
            ItemStack chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
            chest.setDamage(chest.getMaxDamage() / 3);
            out.add(new ItemStack(Items.DIAMOND_HELMET));
            out.add(chest);
            out.add(new ItemStack(Items.DIAMOND_LEGGINGS));
            out.add(new ItemStack(Items.DIAMOND_BOOTS));
        }
        return out;
    }

    @Override
    public boolean visible() {
        return !stacks(false).isEmpty();
    }

    private String label(ItemStack st) {
        if (st.isDamageable()) {
            int left = st.getMaxDamage() - st.getDamage();
            return switch (durability.value) {
                case 0 -> String.valueOf(left);
                case 1 -> Math.round(100f * left / st.getMaxDamage()) + "%";
                case 2 -> left + "/" + st.getMaxDamage();
                default -> "";
            };
        }
        return counts.value && st.getCount() > 1 ? String.valueOf(st.getCount()) : "";
    }

    private int labelWidth() {
        int w = 0;
        for (ItemStack st : stacks(true)) {
            w = Math.max(w, font().getWidth(label(st)));
        }
        return w;
    }

    @Override
    public int width() {
        int n = Math.max(1, stacks(true).size());
        if (orientation.value == 1) {
            return n * 20 - 2;
        }
        int lw = labelWidth();
        return 16 + (lw > 0 ? lw + 4 : 0);
    }

    @Override
    public int height() {
        int n = Math.max(1, stacks(true).size());
        return orientation.value == 1 ? 28 : n * 18 - 2;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview) {
        List<ItemStack> list = stacks(preview);
        if (background.value) {
            ctx.fill(-2, -2, width() + 2, height() + 2, backgroundColor.value);
        }
        int lw = labelWidth();
        boolean textLeft = textSide.value == 1;
        for (int i = 0; i < list.size(); i++) {
            ItemStack st = list.get(i);
            int ix;
            int iy;
            if (orientation.value == 1) {
                ix = i * 20;
                iy = 0;
            } else {
                ix = textLeft && lw > 0 ? lw + 4 : 0;
                iy = i * 18;
            }
            ctx.drawItem(st, ix, iy);
            if (bars.value && st.isDamageable()) {
                ctx.drawStackOverlay(font(), st, ix, iy, "");
            }
            String text = label(st);
            if (text.isEmpty()) {
                continue;
            }
            int color = colorByDurability.value && st.isDamageable() ? durabilityColor(st) : textColor.value;
            if (orientation.value == 1) {
                ctx.drawText(font(), text, ix + 8 - font().getWidth(text) / 2, iy + 18, color, shadow.value);
            } else if (textLeft) {
                ctx.drawText(font(), text, lw - font().getWidth(text), iy + 4, color, shadow.value);
            } else {
                ctx.drawText(font(), text, ix + 20, iy + 4, color, shadow.value);
            }
        }
    }

    /** Green when fresh, through yellow and orange, to red when nearly broken. */
    public static int durabilityColor(ItemStack st) {
        float f = st.getMaxDamage() <= 0 ? 1f : 1f - (float) st.getDamage() / st.getMaxDamage();
        return 0xFF000000 | MathHelper.hsvToRgb(MathHelper.clamp(f, 0f, 1f) / 3f, 1f, 1f);
    }
}
