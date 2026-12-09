package com.unkclient.ui;

import com.unkclient.UnkClient;
import com.unkclient.phone.PhoneBridge;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

/** UNK Phone in game: a phone held up on the right of the screen. The game keeps running behind it. */
public class PhoneScreen extends Screen implements FriendsPanel.Host {
    private final FriendsPanel panel = new FriendsPanel(this);
    private int px;
    private int py;
    private int pw;
    private int ph;
    private boolean videoLayout;

    public PhoneScreen() {
        super(Text.literal("UNK Phone"));
    }

    @Override
    protected void init() {
        // Wider while watching a friend's POV, phone-shaped otherwise.
        videoLayout = watchingPov();
        ph = Math.min(280, this.height - 20);
        pw = videoLayout ? Math.min(380, this.width - 20) : Math.min(190, this.width - 20);
        px = this.width - pw - 12;
        py = (this.height - ph) / 2;
        panel.setBounds(px + 10, py + 26, pw - 20, ph - 38);
        panel.init();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (watchingPov() != videoLayout) {
            this.clearAndInit();
        }
        // Phone body, with a speaker slot at the top.
        Ui.box(ctx, px - 2, py - 2, pw + 4, ph + 4, 0xFF000000);
        Ui.panel(ctx, px, py, pw, ph);
        Ui.box(ctx, px + pw / 2 - 14, py + 5, 28, 3, 0x40FFFFFF);
        boolean online = PhoneBridge.connected() && PhoneBridge.bool(PhoneBridge.state(), "online");
        Ui.dot(ctx, px + 12, py + 16, online ? Ui.GREEN : Ui.OFFLINE);
        ctx.drawText(this.textRenderer, "UNK Phone", px + 19, py + 12, Ui.TEXT, true);
        String close = UnkClient.phoneKey().getBoundKeyLocalizedText().getString();
        ctx.drawText(this.textRenderer, close, px + pw - 10 - this.textRenderer.getWidth(close), py + 12, Ui.MUTED, true);
        panel.render(ctx, mouseX, mouseY, delta);
        super.render(ctx, mouseX, mouseY, delta);
    }

    private static boolean watchingPov() {
        var call = PhoneBridge.obj(PhoneBridge.state(), "call");
        return call != null && PhoneBridge.bool(call, "theirPov");
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        // No blur or darkening: you can still see the game.
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) {
            return true;
        }
        if (panel.mouseClicked(click.x(), click.y())) {
            return true;
        }
        // Clicking off the phone puts it away.
        if (!Ui.inside(click.x(), click.y(), px, py, pw, ph)) {
            this.close();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        return panel.mouseScrolled(mouseX, mouseY, vertical) || super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (panel.keyPressed(input)) {
            return true;
        }
        if (UnkClient.phoneKey().matchesKey(input) && !panel.typing()) {
            this.close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    /* FriendsPanel.Host */

    @Override
    public void add(ClickableWidget widget) {
        this.addDrawableChild(widget);
    }

    @Override
    public void rebuild() {
        this.clearAndInit();
    }

    @Override
    public void focus(Element element) {
        this.setFocused(element);
    }

    @Override
    public TextRenderer font() {
        return this.textRenderer;
    }
}
