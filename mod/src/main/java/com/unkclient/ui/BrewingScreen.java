package com.unkclient.ui;

import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.Potions;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** The brewing tree: pick a potion to see every step from a water bottle, plus how to make it longer, stronger, splash or lingering. */
public class BrewingScreen extends Screen {
    private record Step(Item add, RegistryEntry<Potion> makes, String name) {
    }

    private record Brew(String name, String effect, List<Step> steps, RegistryEntry<Potion> longer, RegistryEntry<Potion> stronger) {
    }

    private static final Step AWKWARD = new Step(Items.NETHER_WART, Potions.AWKWARD, "Awkward Potion");

    private static final List<Brew> BREWS = List.of(
        new Brew("Swiftness", "Speed: walk and sprint faster", List.of(AWKWARD, new Step(Items.SUGAR, Potions.SWIFTNESS, "Swiftness")), Potions.LONG_SWIFTNESS, Potions.STRONG_SWIFTNESS),
        new Brew("Strength", "+3 melee damage (II: +6)", List.of(AWKWARD, new Step(Items.BLAZE_POWDER, Potions.STRENGTH, "Strength")), Potions.LONG_STRENGTH, Potions.STRONG_STRENGTH),
        new Brew("Healing", "Instant health", List.of(AWKWARD, new Step(Items.GLISTERING_MELON_SLICE, Potions.HEALING, "Healing")), null, Potions.STRONG_HEALING),
        new Brew("Regeneration", "Heals over time", List.of(AWKWARD, new Step(Items.GHAST_TEAR, Potions.REGENERATION, "Regeneration")), Potions.LONG_REGENERATION, Potions.STRONG_REGENERATION),
        new Brew("Fire Resistance", "Immune to fire and lava", List.of(AWKWARD, new Step(Items.MAGMA_CREAM, Potions.FIRE_RESISTANCE, "Fire Resistance")), Potions.LONG_FIRE_RESISTANCE, null),
        new Brew("Leaping", "Jump higher", List.of(AWKWARD, new Step(Items.RABBIT_FOOT, Potions.LEAPING, "Leaping")), Potions.LONG_LEAPING, Potions.STRONG_LEAPING),
        new Brew("Night Vision", "See in the dark", List.of(AWKWARD, new Step(Items.GOLDEN_CARROT, Potions.NIGHT_VISION, "Night Vision")), Potions.LONG_NIGHT_VISION, null),
        new Brew("Invisibility", "Mobs can't see you (armor still shows)",
            List.of(AWKWARD, new Step(Items.GOLDEN_CARROT, Potions.NIGHT_VISION, "Night Vision"), new Step(Items.FERMENTED_SPIDER_EYE, Potions.INVISIBILITY, "Invisibility")), Potions.LONG_INVISIBILITY, null),
        new Brew("Water Breathing", "Breathe underwater", List.of(AWKWARD, new Step(Items.PUFFERFISH, Potions.WATER_BREATHING, "Water Breathing")), Potions.LONG_WATER_BREATHING, null),
        new Brew("Slow Falling", "Fall slowly, no fall damage", List.of(AWKWARD, new Step(Items.PHANTOM_MEMBRANE, Potions.SLOW_FALLING, "Slow Falling")), Potions.LONG_SLOW_FALLING, null),
        new Brew("Turtle Master", "Huge resistance, but very slow", List.of(AWKWARD, new Step(Items.TURTLE_HELMET, Potions.TURTLE_MASTER, "Turtle Master")), Potions.LONG_TURTLE_MASTER, Potions.STRONG_TURTLE_MASTER),
        new Brew("Poison", "Damage over time (throw it as splash)", List.of(AWKWARD, new Step(Items.SPIDER_EYE, Potions.POISON, "Poison")), Potions.LONG_POISON, Potions.STRONG_POISON),
        new Brew("Harming", "Instant damage (throw it as splash)",
            List.of(AWKWARD, new Step(Items.SPIDER_EYE, Potions.POISON, "Poison"), new Step(Items.FERMENTED_SPIDER_EYE, Potions.HARMING, "Harming")), null, Potions.STRONG_HARMING),
        new Brew("Slowness", "Slows (throw it at enemies)",
            List.of(AWKWARD, new Step(Items.SUGAR, Potions.SWIFTNESS, "Swiftness"), new Step(Items.FERMENTED_SPIDER_EYE, Potions.SLOWNESS, "Slowness")), Potions.LONG_SLOWNESS, Potions.STRONG_SLOWNESS),
        new Brew("Weakness", "-4 melee damage (cures zombie villagers)", List.of(new Step(Items.FERMENTED_SPIDER_EYE, Potions.WEAKNESS, "Weakness")), Potions.LONG_WEAKNESS, null),
        new Brew("Wind Charged", "Burst of wind when hurt", List.of(AWKWARD, new Step(Items.BREEZE_ROD, Potions.WIND_CHARGED, "Wind Charged")), null, null),
        new Brew("Weaving", "Leaves cobwebs when you die", List.of(AWKWARD, new Step(Items.COBWEB, Potions.WEAVING, "Weaving")), null, null),
        new Brew("Oozing", "Drops slimes when you die", List.of(AWKWARD, new Step(Items.SLIME_BLOCK, Potions.OOZING, "Oozing")), null, null),
        new Brew("Infested", "Spawns silverfish when hurt", List.of(AWKWARD, new Step(Items.STONE, Potions.INFESTED, "Infested")), null, null));

    private final Screen parent;
    private static int selected;

    public BrewingScreen(Screen parent) {
        super(Text.literal("Brewing Tree"));
        this.parent = parent;
    }

    static ItemStack potion(Item kind, RegistryEntry<Potion> p) {
        ItemStack s = new ItemStack(kind);
        s.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(p));
        return s;
    }

    @Override
    protected void init() {
        int listW = 120;
        int x = Math.max(6, this.width / 2 - 200);
        int y = 30;
        int rows = Math.max(1, (this.height - 30 - 36) / 20);
        int cols = (BREWS.size() + rows - 1) / rows;
        int colW = cols > 1 ? listW / cols : listW;
        for (int i = 0; i < BREWS.size(); i++) {
            int idx = i;
            Brew b = BREWS.get(i);
            int col = i / rows;
            int row = i % rows;
            this.addDrawableChild(new UnkButton(x + col * (colW + 2), y + row * 20, colW, 18, b.name(), i == selected ? UnkButton.Style.ACCENT : UnkButton.Style.PLAIN, () -> {
                selected = idx;
                this.clearAndInit();
            }).icon(potion(Items.POTION, b.steps().get(b.steps().size() - 1).makes())));
        }
        this.addDrawableChild(new UnkButton(this.width / 2 - 100, this.height - 27, 200, 20, ScreenTexts.DONE.getString(), UnkButton.Style.PLAIN, this::close));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        var font = this.textRenderer;
        ctx.drawItem(new ItemStack(Items.BREWING_STAND), this.width / 2 - 50, 6);
        ctx.drawCenteredTextWithShadow(font, this.title, this.width / 2, 10, 0xFFFFFFFF);
        Brew b = BREWS.get(selected);
        int x = Math.max(6, this.width / 2 - 200) + 128;
        int y = 32;
        ctx.drawTextWithShadow(font, b.name(), x, y, 0xFFFFFF55);
        ctx.drawTextWithShadow(font, b.effect(), x, y + 11, Ui.MUTED);
        y += 30;

        // The chain: Water Bottle + ingredient -> potion + ingredient -> ...
        ctx.drawTextWithShadow(font, "HOW TO BREW", x, y, Ui.MUTED);
        y += 12;
        int cx = x;
        ctx.drawItem(potion(Items.POTION, Potions.WATER), cx, y);
        cx += 18;
        for (Step s : b.steps()) {
            ctx.drawTextWithShadow(font, "+", cx + 2, y + 4, Ui.TEXT);
            ctx.drawItem(new ItemStack(s.add()), cx + 10, y);
            ctx.drawTextWithShadow(font, ">", cx + 30, y + 4, Ui.TEXT);
            ctx.drawItem(potion(Items.POTION, s.makes()), cx + 38, y);
            cx += 58;
        }
        y += 20;
        int n = 1;
        String prev = "Water Bottle";
        for (Step s : b.steps()) {
            String line = n++ + ". " + prev + " + " + new ItemStack(s.add()).getName().getString() + " = " + s.name();
            ctx.drawTextWithShadow(font, Ui.fit(font, line, this.width - x - 6), x, y, Ui.TEXT);
            prev = s.name();
            y += 11;
        }
        y += 8;

        // Upgrades.
        ctx.drawTextWithShadow(font, "UPGRADES", x, y, Ui.MUTED);
        y += 12;
        y = upgrade(ctx, x, y, Items.REDSTONE, b.longer() == null ? null : potion(Items.POTION, b.longer()), "Redstone: lasts longer", b.longer() != null);
        y = upgrade(ctx, x, y, Items.GLOWSTONE_DUST, b.stronger() == null ? null : potion(Items.POTION, b.stronger()), "Glowstone: level II (shorter)", b.stronger() != null);
        RegistryEntry<Potion> base = b.steps().get(b.steps().size() - 1).makes();
        y = upgrade(ctx, x, y, Items.GUNPOWDER, potion(Items.SPLASH_POTION, base), "Gunpowder: splash (throwable)", true);
        upgrade(ctx, x, y, Items.DRAGON_BREATH, potion(Items.LINGERING_POTION, base), "Dragon's Breath on a splash: lingering cloud", true);
        ctx.drawTextWithShadow(font, "Fuel the stand with Blaze Powder. Each brew does 3 bottles.", x, this.height - 44, Ui.DIM);
    }

    private int upgrade(DrawContext ctx, int x, int y, Item add, ItemStack result, String text, boolean possible) {
        ctx.drawItem(new ItemStack(add), x, y);
        if (possible && result != null) {
            ctx.drawTextWithShadow(this.textRenderer, ">", x + 20, y + 4, Ui.TEXT);
            ctx.drawItem(result, x + 28, y);
            ctx.drawTextWithShadow(this.textRenderer, text, x + 48, y + 4, Ui.TEXT);
        } else {
            ctx.drawTextWithShadow(this.textRenderer, Ui.fit(this.textRenderer, text.split(":")[0] + ": not for this potion", 220), x + 28, y + 4, Ui.DIM);
        }
        return y + 19;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        this.client.setScreen(parent);
    }
}
