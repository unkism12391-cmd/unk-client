package com.unkclient.ui;

import com.unkclient.content.Content;
import com.unkclient.content.Emotes;
import com.unkclient.social.CosmeticSettings;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;

/** Hold the emote key, point at a slot, let go (or click) to play it. 5 slots, set in Esc > Cosmetics > Emotes. */
public class EmoteWheelScreen extends Screen {
    private final KeyBinding key;
    private int hovered = -1;

    public EmoteWheelScreen(KeyBinding key) {
        super(Text.literal("Emotes"));
        this.key = key;
    }

    private int radius() {
        return Math.min(90, this.height / 3);
    }

    /** Slot centers around a circle, starting at the top. */
    private int[] slotCenter(int i) {
        double a = Math.toRadians(-90 + i * 72);
        return new int[] {this.width / 2 + (int) (Math.cos(a) * radius()), this.height / 2 + (int) (Math.sin(a) * radius())};
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        int cx = this.width / 2;
        int cy = this.height / 2;
        double dx = mouseX - cx;
        double dy = mouseY - cy;
        hovered = -1;
        if (dx * dx + dy * dy > 20 * 20) {
            double ang = Math.toDegrees(Math.atan2(dy, dx)) + 90 + 36;
            hovered = (int) Math.floorMod((long) Math.floor(ang / 72), 5L);
        }
        for (int i = 0; i < 5; i++) {
            int[] c = slotCenter(i);
            String id = CosmeticSettings.wheel(i);
            boolean on = i == hovered;
            int s = on ? 32 : 28;
            ctx.fill(c[0] - s, c[1] - 14, c[0] + s, c[1] + 14, on ? 0xC0FFFFFF : 0xA0000000);
            ctx.drawStrokedRectangle(c[0] - s, c[1] - 14, s * 2, 28, on ? 0xFFFFFF55 : 0xFF555555);
            String name = id.isEmpty() ? "Empty" : Content.name(Content.emote(id));
            ctx.drawCenteredTextWithShadow(this.textRenderer, Ui.fit(this.textRenderer, name, s * 2 - 6), c[0], c[1] - 4, on ? 0xFF000000 : 0xFFFFFFFF);
            ctx.drawCenteredTextWithShadow(this.textRenderer, String.valueOf(i + 1), c[0], c[1] - 26, 0xFFA0A0A0);
        }
        ctx.fill(cx - 3, cy - 3, cx + 3, cy + 3, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Let go or click to emote. Move to stop."), cx, cy + radius() + 30, 0xFFA0A0A0);
        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, this.width, this.height, 0x50000000);
    }

    private void choose() {
        if (hovered >= 0) {
            String id = CosmeticSettings.wheel(hovered);
            this.close();
            if (!id.isEmpty()) {
                Emotes.thirdPerson = CosmeticSettings.emoteThirdPerson();
                Emotes.play(id);
            }
        } else {
            this.close();
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        choose();
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int n = input.key() - org.lwjgl.glfw.GLFW.GLFW_KEY_1;
        if (n >= 0 && n < 5) {
            hovered = n;
            choose();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean keyReleased(KeyInput input) {
        if (key != null && key.matchesKey(input)) {
            choose();
            return true;
        }
        return super.keyReleased(input);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
