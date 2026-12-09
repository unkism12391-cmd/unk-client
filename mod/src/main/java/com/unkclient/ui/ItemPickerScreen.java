package com.unkclient.ui;

import com.unkclient.mods.Mods;
import com.unkclient.mods.Option;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** Pick items by searching and clicking them, like a creative inventory. Picked ones get a green border. */
public class ItemPickerScreen extends Screen {
    private static final int CELL = 18;

    private final Screen parent;
    private final Option.Items option;
    private TextFieldWidget search;
    private String query = "";
    private final List<Item> results = new ArrayList<>();
    private int scroll;

    public ItemPickerScreen(Screen parent, Option.Items option) {
        super(Text.literal(option.label));
        this.parent = parent;
        this.option = option;
    }

    private int cols() {
        return Math.max(4, Math.min(16, (this.width - 40) / CELL));
    }

    private int gridX() {
        return (this.width - cols() * CELL) / 2;
    }

    private int gridY() {
        return 64;
    }

    private int rows() {
        return Math.max(1, (this.height - gridY() - 40) / CELL);
    }

    @Override
    protected void init() {
        search = new TextFieldWidget(this.textRenderer, this.width / 2 - 100, 34, 200, 18, Text.literal("Search"));
        search.setPlaceholder(Text.literal("Search items..."));
        search.setText(query);
        search.setChangedListener(t -> {
            query = t;
            scroll = 0;
            filter();
        });
        this.addDrawableChild(search);
        this.setInitialFocus(search);
        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> this.close()).dimensions(this.width / 2 - 100, this.height - 27, 200, 20).build());
        filter();
    }

    private void filter() {
        results.clear();
        String q = query.toLowerCase(Locale.ROOT).trim();
        for (Item item : Registries.ITEM) {
            if (item == Items.AIR) {
                continue;
            }
            String name = item.getName().getString().toLowerCase(Locale.ROOT);
            String id = Registries.ITEM.getId(item).toString();
            if (q.isEmpty() || name.contains(q) || id.contains(q)) {
                results.add(item);
            }
        }
    }

    private boolean picked(Item item) {
        return option.value.contains(Registries.ITEM.getId(item).toString());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal(option.value.size() + " picked. Click an item to add or remove it."), this.width / 2, 22, 0xFFA0A0A0);
        int gx = gridX();
        int gy = gridY();
        int cols = cols();
        int rows = rows();
        ctx.fill(gx - 2, gy - 2, gx + cols * CELL + 2, gy + rows * CELL + 2, 0x80000000);
        Item hovered = null;
        for (int i = 0; i < cols * rows; i++) {
            int idx = scroll * cols + i;
            if (idx >= results.size()) {
                break;
            }
            Item item = results.get(idx);
            int x = gx + i % cols * CELL;
            int y = gy + i / cols * CELL;
            boolean over = Ui.inside(mouseX, mouseY, x, y, CELL, CELL);
            if (picked(item)) {
                ctx.fill(x, y, x + CELL, y + CELL, 0xFF55FF55);
                ctx.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, 0xFF1E3A1E);
            } else if (over) {
                ctx.fill(x, y, x + CELL, y + CELL, 0x50FFFFFF);
            }
            ctx.drawItem(new ItemStack(item), x + 1, y + 1);
            if (over) {
                hovered = item;
            }
        }
        if (hovered != null) {
            ctx.drawTooltip(this.textRenderer, hovered.getName(), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) {
            return true;
        }
        int cols = cols();
        int col = (int) Math.floor((click.x() - gridX()) / CELL);
        int row = (int) Math.floor((click.y() - gridY()) / CELL);
        if (col < 0 || col >= cols || row < 0 || row >= rows()) {
            return false;
        }
        int idx = (scroll + row) * cols + col;
        if (idx >= results.size()) {
            return false;
        }
        String id = Registries.ITEM.getId(results.get(idx)).toString();
        if (!option.value.remove(id)) {
            option.value.add(id);
        }
        Mods.save();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        int maxScroll = Math.max(0, (results.size() + cols() - 1) / cols() - rows());
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.signum(vertical)));
        return true;
    }

    @Override
    public void close() {
        Mods.save();
        this.client.setScreen(parent);
    }
}
