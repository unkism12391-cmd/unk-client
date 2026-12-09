package com.unkclient.ui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** A button drawn with vanilla Minecraft's own button and tab textures. */
public class UnkButton extends ClickableWidget {
    /**
     * ACCENT: a chosen option (drawn with the highlighted border). GREEN / RED: call buttons, with
     * colored text. TAB / TAB_ACTIVE: vanilla's tab look.
     */
    public enum Style { ACCENT, PLAIN, GREEN, RED, TAB, TAB_ACTIVE }

    private static final Identifier BUTTON = Identifier.ofVanilla("widget/button");
    private static final Identifier BUTTON_HOVER = Identifier.ofVanilla("widget/button_highlighted");
    private static final Identifier BUTTON_OFF = Identifier.ofVanilla("widget/button_disabled");
    private static final Identifier TAB = Identifier.ofVanilla("widget/tab");
    private static final Identifier TAB_HOVER = Identifier.ofVanilla("widget/tab_highlighted");
    private static final Identifier TAB_ON = Identifier.ofVanilla("widget/tab_selected");
    private static final Identifier TAB_ON_HOVER = Identifier.ofVanilla("widget/tab_selected_highlighted");

    private final Runnable onPress;
    private final Style style;
    private net.minecraft.item.ItemStack icon;

    /** Adds a little item picture before the label (it bobs while hovered). */
    public UnkButton icon(net.minecraft.item.ItemStack stack) {
        this.icon = stack;
        return this;
    }

    public UnkButton(int x, int y, int w, int h, String label, Style style, Runnable onPress) {
        super(x, y, w, h, Text.literal(label));
        this.style = style;
        this.onPress = onPress;
    }

    @Override
    public void onClick(Click click, boolean doubled) {
        onPress.run();
    }

    @Override
    protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
        boolean hover = this.isHovered() && this.active;
        Identifier sprite;
        if (style == Style.TAB || style == Style.TAB_ACTIVE) {
            boolean on = style == Style.TAB_ACTIVE;
            sprite = on ? (hover ? TAB_ON_HOVER : TAB_ON) : (hover ? TAB_HOVER : TAB);
        } else if (!this.active) {
            sprite = BUTTON_OFF;
        } else {
            sprite = hover || style == Style.ACCENT ? BUTTON_HOVER : BUTTON;
        }
        ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, sprite, getX(), getY(), getWidth(), getHeight());

        int color;
        if (!this.active) {
            color = Ui.MUTED;
        } else if (style == Style.GREEN) {
            color = Ui.GREEN;
        } else if (style == Style.RED) {
            color = Ui.RED;
        } else if (style == Style.ACCENT) {
            color = Ui.ACCENT_SOFT;
        } else {
            color = Ui.TEXT;
        }
        var font = MinecraftClient.getInstance().textRenderer;
        int iconW = icon == null ? 0 : 18;
        String label = Ui.fit(font, getMessage().getString(), getWidth() - 8 - iconW);
        int ty = getY() + (getHeight() - 8) / 2 + (style == Style.TAB_ACTIVE ? 1 : 0);
        int lx = getX() + (getWidth() - font.getWidth(label) - iconW) / 2;
        if (icon != null) {
            Icons.item(ctx, icon, lx, getY() + (getHeight() - 16) / 2 + (style == Style.TAB_ACTIVE ? 1 : 0), hover);
        }
        ctx.drawTextWithShadow(font, label, lx + iconW, ty, color);
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder builder) {
        this.appendDefaultNarrations(builder);
    }
}
