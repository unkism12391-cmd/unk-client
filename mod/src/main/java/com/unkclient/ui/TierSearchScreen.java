package com.unkclient.ui;

import com.unkclient.social.Tiers;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Type a name, see that player's tiers on every tier list. */
public class TierSearchScreen extends Screen {
    private static String lastName = "";

    private final Screen parent;
    private TextFieldWidget field;
    private String status = "";
    private Map<Tiers.System, Tiers.Result> results;
    private String searched = "";

    public TierSearchScreen(Screen parent) {
        super(Text.literal("Search Player Tiers"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        field = new TextFieldWidget(this.textRenderer, this.width / 2 - 125, 30, 180, 20, Text.literal("Player name"));
        field.setMaxLength(16);
        field.setPlaceholder(Text.literal("Player name"));
        field.setText(lastName);
        field.setChangedListener(t -> lastName = t);
        this.addDrawableChild(field);
        this.setInitialFocus(field);
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Search"), b -> search()).dimensions(this.width / 2 + 60, 30, 65, 20).build());
        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> this.close()).dimensions(this.width / 2 - 100, this.height - 27, 200, 20).build());
    }

    private void search() {
        String name = lastName.trim();
        if (!name.matches("[A-Za-z0-9_]{2,16}")) {
            status = "That isn't a Minecraft name.";
            return;
        }
        status = "Looking up " + name + "...";
        results = null;
        CompletableFuture.supplyAsync(() -> Tiers.searchAll(name)).thenAccept(r -> this.client.execute(() -> {
            results = r;
            searched = name;
            status = "";
        }));
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if ((input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER) && field.isFocused()) {
            search();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFFFF);
        int y = 60;
        if (!status.isEmpty()) {
            ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal(status), this.width / 2, y, 0xFFA0A0A0);
            return;
        }
        if (results == null) {
            return;
        }
        int colW = Math.min(140, (this.width - 20) / 3);
        int x0 = this.width / 2 - colW * 3 / 2;
        int col = 0;
        for (var e : results.entrySet()) {
            int x = x0 + col * colW;
            int ly = y;
            ctx.drawTextWithShadow(this.textRenderer, e.getKey().label, x, ly, 0xFFFFFF55);
            ly += 12;
            Tiers.Result r = e.getValue();
            if (r == null) {
                ctx.drawTextWithShadow(this.textRenderer, "Couldn't reach it", x, ly, 0xFFFF5555);
            } else if (!r.found || r.ranks.isEmpty()) {
                ctx.drawTextWithShadow(this.textRenderer, "Not ranked", x, ly, 0xFFA0A0A0);
            } else {
                List<Tiers.Rank> ranks = new ArrayList<>(r.ranks.values());
                ranks.sort((a, b) -> Integer.compare(a.tier() * 2 + (a.high() ? 0 : 1), b.tier() * 2 + (b.high() ? 0 : 1)));
                for (Tiers.Rank rank : ranks) {
                    if (ly > this.height - 40) {
                        break;
                    }
                    ctx.drawTextWithShadow(this.textRenderer, Ui.fit(this.textRenderer, Tiers.modeName(rank.mode()), colW - 40), x, ly, 0xFFFFFFFF);
                    ctx.drawTextWithShadow(this.textRenderer, rank.label(), x + colW - 38, ly, rank.color());
                    ly += 10;
                }
            }
            col++;
        }
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal(searched), this.width / 2, 48, 0xFFFFFFFF);
    }

    @Override
    public void close() {
        this.client.setScreen(parent);
    }
}
