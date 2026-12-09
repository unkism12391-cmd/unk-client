package com.unkclient.ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.RecipeDisplayEntry;
import net.minecraft.recipe.display.FurnaceRecipeDisplay;
import net.minecraft.recipe.display.RecipeDisplay;
import net.minecraft.recipe.display.ShapedCraftingRecipeDisplay;
import net.minecraft.recipe.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.recipe.display.SlotDisplay;
import net.minecraft.recipe.display.SlotDisplayContexts;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.context.ContextParameterMap;

/**
 * Recipe finder: type what you want to make and see how. Uses the recipes your game knows
 * (your recipe book), shows the crafting grid, and cycles through ingredient choices.
 */
public class RecipeFinderScreen extends Screen {
    private static final int CELL = 18;

    private final Screen parent;
    private static String query = "";
    private final Map<Item, List<RecipeDisplayEntry>> byResult = new LinkedHashMap<>();
    private final List<Item> matches = new ArrayList<>();
    private Item selected;
    private int recipeIndex;
    private ContextParameterMap context;
    private int listX;
    private int listY;
    private int perRow;
    private int listRows;

    public RecipeFinderScreen(Screen parent) {
        super(Text.literal("Recipe Finder"));
        this.parent = parent;
    }

    private void index() {
        byResult.clear();
        var c = this.client;
        if (c == null || c.player == null || c.world == null) {
            return;
        }
        context = SlotDisplayContexts.createParameters(c.world);
        for (var collection : c.player.getRecipeBook().getOrderedResults()) {
            for (RecipeDisplayEntry entry : collection.getAllRecipes()) {
                ItemStack out = entry.display().result().getFirst(context);
                if (!out.isEmpty()) {
                    byResult.computeIfAbsent(out.getItem(), k -> new ArrayList<>()).add(entry);
                }
            }
        }
    }

    private void search() {
        matches.clear();
        String q = query.toLowerCase(Locale.ROOT).trim();
        for (Item item : byResult.keySet()) {
            if (q.isEmpty() || new ItemStack(item).getName().getString().toLowerCase(Locale.ROOT).contains(q)) {
                matches.add(item);
            }
        }
        matches.sort((a, b) -> new ItemStack(a).getName().getString().compareToIgnoreCase(new ItemStack(b).getName().getString()));
        if (selected == null || !matches.contains(selected)) {
            selected = matches.isEmpty() ? null : matches.get(0);
            recipeIndex = 0;
        }
    }

    @Override
    protected void init() {
        index();
        int w = Math.min(420, this.width - 20);
        int x = (this.width - w) / 2;
        TextFieldWidget field = new TextFieldWidget(this.textRenderer, x + 1, 28, w / 2 - 6, 18, Text.literal("Search"));
        field.setPlaceholder(Text.literal("What do you want to make?"));
        field.setText(query);
        field.setChangedListener(t -> {
            query = t;
            search();
        });
        this.addDrawableChild(field);
        this.setInitialFocus(field);
        listX = x;
        listY = 52;
        perRow = Math.max(1, (w / 2 - 6) / CELL);
        listRows = Math.max(1, (this.height - listY - 36) / CELL);
        int rx = x + w / 2 + 4;
        this.addDrawableChild(new UnkButton(rx, this.height - 54, 60, 18, "< Recipe", UnkButton.Style.PLAIN, () -> recipeIndex--));
        this.addDrawableChild(new UnkButton(rx + 64, this.height - 54, 60, 18, "Recipe >", UnkButton.Style.PLAIN, () -> recipeIndex++));
        this.addDrawableChild(new UnkButton(this.width / 2 - 100, this.height - 27, 200, 20, ScreenTexts.DONE.getString(), UnkButton.Style.PLAIN, this::close));
        search();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        var font = this.textRenderer;
        ctx.drawItem(new ItemStack(Items.CRAFTING_TABLE), this.width / 2 - 52, 6);
        ctx.drawCenteredTextWithShadow(font, this.title, this.width / 2, 10, 0xFFFFFFFF);
        if (byResult.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, "Join a world first: recipes come from your recipe book.", this.width / 2, this.height / 2, Ui.MUTED);
            return;
        }
        // Results grid.
        int shown = Math.min(matches.size(), perRow * listRows);
        for (int i = 0; i < shown; i++) {
            int ix = listX + (i % perRow) * CELL;
            int iy = listY + (i / perRow) * CELL;
            Item item = matches.get(i);
            if (item == selected) {
                ctx.fill(ix - 1, iy - 1, ix + 17, iy + 17, 0x80FFFFFF);
            } else if (Ui.inside(mouseX, mouseY, ix, iy, 16, 16)) {
                ctx.fill(ix - 1, iy - 1, ix + 17, iy + 17, 0x40FFFFFF);
            }
            ctx.drawItem(new ItemStack(item), ix, iy);
        }
        if (matches.size() > shown) {
            ctx.drawTextWithShadow(font, "+" + (matches.size() - shown) + " more, type to narrow it down", listX, listY + listRows * CELL + 2, Ui.DIM);
        }
        if (matches.isEmpty()) {
            ctx.drawTextWithShadow(font, "Nothing found. Unknown recipes aren't in your recipe book yet.", listX, listY + 4, Ui.MUTED);
        }

        // The selected recipe.
        int w = Math.min(420, this.width - 20);
        int rx = listX + w / 2 + 4;
        if (selected == null) {
            return;
        }
        List<RecipeDisplayEntry> recipes = byResult.get(selected);
        recipeIndex = Math.floorMod(recipeIndex, recipes.size());
        RecipeDisplay d = recipes.get(recipeIndex).display();
        ItemStack out = d.result().getFirst(context);
        ctx.drawItem(out, rx, 30);
        ctx.drawStackOverlay(font, out, rx, 30);
        ctx.drawTextWithShadow(font, Ui.fit(font, out.getName().getString(), w / 2 - 30), rx + 20, 30, 0xFFFFFF55);
        ctx.drawTextWithShadow(font, "Recipe " + (recipeIndex + 1) + " of " + recipes.size(), rx + 20, 40, Ui.MUTED);
        int gy = 58;
        long tick = System.currentTimeMillis() / 1000;
        switch (d) {
            case ShapedCraftingRecipeDisplay s -> {
                grid(ctx, rx, gy, s.width(), s.height(), s.ingredients(), tick);
                arrowAndResult(ctx, rx + 3 * CELL + 6, gy + CELL, out, "Crafting Table");
            }
            case ShapelessCraftingRecipeDisplay s -> {
                grid(ctx, rx, gy, 3, (s.ingredients().size() + 2) / 3, s.ingredients(), tick);
                arrowAndResult(ctx, rx + 3 * CELL + 6, gy + CELL, out, "Crafting (any order)");
            }
            case FurnaceRecipeDisplay s -> {
                slot(ctx, rx, gy, s.ingredient(), tick);
                ctx.drawItem(new ItemStack(Items.COAL), rx, gy + CELL + 4);
                arrowAndResult(ctx, rx + CELL + 6, gy + 8, out, d.craftingStation().getFirst(context).getName().getString());
            }
            default -> {
                ItemStack station = d.craftingStation().getFirst(context);
                ctx.drawTextWithShadow(font, "Made in: " + station.getName().getString(), rx, gy, Ui.TEXT);
                ctx.drawItem(station, rx, gy + 12);
            }
        }
    }

    private void grid(DrawContext ctx, int x, int y, int w, int h, List<SlotDisplay> slots, long tick) {
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                ctx.fill(x + c * CELL, y + r * CELL, x + c * CELL + 17, y + r * CELL + 17, 0x60000000);
            }
        }
        for (int i = 0; i < slots.size(); i++) {
            int c = i % w;
            int r = i / w;
            if (r < 3 && c < 3) {
                slot(ctx, x + c * CELL, y + r * CELL, slots.get(i), tick);
            }
        }
    }

    /** One ingredient slot; if several items fit, cycles through them every second. */
    private void slot(DrawContext ctx, int x, int y, SlotDisplay s, long tick) {
        List<ItemStack> options = s.getStacks(context);
        if (!options.isEmpty()) {
            ctx.drawItem(options.get((int) (tick % options.size())), x, y);
        }
    }

    private void arrowAndResult(DrawContext ctx, int x, int y, ItemStack out, String where) {
        ctx.drawTextWithShadow(this.textRenderer, "->", x, y + 4, Ui.TEXT);
        ctx.drawItem(out, x + 16, y);
        ctx.drawStackOverlay(this.textRenderer, out, x + 16, y);
        ctx.drawTextWithShadow(this.textRenderer, Ui.fit(this.textRenderer, where, 140), x - 6 * 0, y + 40, Ui.MUTED);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int shown = Math.min(matches.size(), perRow * listRows);
        for (int i = 0; i < shown; i++) {
            int ix = listX + (i % perRow) * CELL;
            int iy = listY + (i / perRow) * CELL;
            if (Ui.inside((int) click.x(), (int) click.y(), ix, iy, 16, 16)) {
                selected = matches.get(i);
                recipeIndex = 0;
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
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
