package com.unkclient.mods.hud;

import com.unkclient.mods.HudMod;
import com.unkclient.mods.Option;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Shows which keys and mouse buttons are held: just movement, or the whole keyboard. */
public class KeystrokesMod extends HudMod {
    private static volatile long scrollUpAt;
    private static volatile long scrollDownAt;

    private final Option.Choice layout = add(new Option.Choice("layout", "Layout", 0, "WASD + Mouse", "WASD", "Full Keyboard + Mouse", "Full Keyboard"));
    private final Option.Bool space = add(new Option.Bool("space", "Show Space Bar (WASD)", true));
    private final Option.Bool cps = add(new Option.Bool("cps", "Show CPS on Mouse", true));
    private final Option.Color keyColor = add(new Option.Color("key_color", "Key Color", 0x80000000, true));
    private final Option.Color pressedColor = add(new Option.Color("pressed_color", "Pressed Color", 0xC0FFFFFF, true));
    private final Option.Color pressedText = add(new Option.Color("pressed_text", "Pressed Text Color", 0xFF000000, false));

    // Full keyboard, ANSI layout: {label, GLFW key code, width in key units x100}.
    private static final Object[][][] KEYBOARD = {
        {{"Esc", GLFW.GLFW_KEY_ESCAPE, 100}, {"F1", GLFW.GLFW_KEY_F1, 100}, {"F2", GLFW.GLFW_KEY_F2, 100}, {"F3", GLFW.GLFW_KEY_F3, 100}, {"F4", GLFW.GLFW_KEY_F4, 100},
            {"F5", GLFW.GLFW_KEY_F5, 100}, {"F6", GLFW.GLFW_KEY_F6, 100}, {"F7", GLFW.GLFW_KEY_F7, 100}, {"F8", GLFW.GLFW_KEY_F8, 100}, {"F9", GLFW.GLFW_KEY_F9, 100},
            {"F10", GLFW.GLFW_KEY_F10, 100}, {"F11", GLFW.GLFW_KEY_F11, 100}, {"F12", GLFW.GLFW_KEY_F12, 100}, {"Del", GLFW.GLFW_KEY_DELETE, 200}},
        {{"`", GLFW.GLFW_KEY_GRAVE_ACCENT, 100}, {"1", GLFW.GLFW_KEY_1, 100}, {"2", GLFW.GLFW_KEY_2, 100}, {"3", GLFW.GLFW_KEY_3, 100}, {"4", GLFW.GLFW_KEY_4, 100},
            {"5", GLFW.GLFW_KEY_5, 100}, {"6", GLFW.GLFW_KEY_6, 100}, {"7", GLFW.GLFW_KEY_7, 100}, {"8", GLFW.GLFW_KEY_8, 100}, {"9", GLFW.GLFW_KEY_9, 100},
            {"0", GLFW.GLFW_KEY_0, 100}, {"-", GLFW.GLFW_KEY_MINUS, 100}, {"=", GLFW.GLFW_KEY_EQUAL, 100}, {"Back", GLFW.GLFW_KEY_BACKSPACE, 200}},
        {{"Tab", GLFW.GLFW_KEY_TAB, 150}, {"Q", GLFW.GLFW_KEY_Q, 100}, {"W", GLFW.GLFW_KEY_W, 100}, {"E", GLFW.GLFW_KEY_E, 100}, {"R", GLFW.GLFW_KEY_R, 100},
            {"T", GLFW.GLFW_KEY_T, 100}, {"Y", GLFW.GLFW_KEY_Y, 100}, {"U", GLFW.GLFW_KEY_U, 100}, {"I", GLFW.GLFW_KEY_I, 100}, {"O", GLFW.GLFW_KEY_O, 100},
            {"P", GLFW.GLFW_KEY_P, 100}, {"[", GLFW.GLFW_KEY_LEFT_BRACKET, 100}, {"]", GLFW.GLFW_KEY_RIGHT_BRACKET, 100}, {"\\", GLFW.GLFW_KEY_BACKSLASH, 150}},
        {{"Caps", GLFW.GLFW_KEY_CAPS_LOCK, 175}, {"A", GLFW.GLFW_KEY_A, 100}, {"S", GLFW.GLFW_KEY_S, 100}, {"D", GLFW.GLFW_KEY_D, 100}, {"F", GLFW.GLFW_KEY_F, 100},
            {"G", GLFW.GLFW_KEY_G, 100}, {"H", GLFW.GLFW_KEY_H, 100}, {"J", GLFW.GLFW_KEY_J, 100}, {"K", GLFW.GLFW_KEY_K, 100}, {"L", GLFW.GLFW_KEY_L, 100},
            {";", GLFW.GLFW_KEY_SEMICOLON, 100}, {"'", GLFW.GLFW_KEY_APOSTROPHE, 100}, {"Enter", GLFW.GLFW_KEY_ENTER, 225}},
        {{"Shift", GLFW.GLFW_KEY_LEFT_SHIFT, 225}, {"Z", GLFW.GLFW_KEY_Z, 100}, {"X", GLFW.GLFW_KEY_X, 100}, {"C", GLFW.GLFW_KEY_C, 100}, {"V", GLFW.GLFW_KEY_V, 100},
            {"B", GLFW.GLFW_KEY_B, 100}, {"N", GLFW.GLFW_KEY_N, 100}, {"M", GLFW.GLFW_KEY_M, 100}, {",", GLFW.GLFW_KEY_COMMA, 100}, {".", GLFW.GLFW_KEY_PERIOD, 100},
            {"/", GLFW.GLFW_KEY_SLASH, 100}, {"Shift", GLFW.GLFW_KEY_RIGHT_SHIFT, 275}},
        {{"Ctrl", GLFW.GLFW_KEY_LEFT_CONTROL, 125}, {"Win", GLFW.GLFW_KEY_LEFT_SUPER, 125}, {"Alt", GLFW.GLFW_KEY_LEFT_ALT, 125}, {"", GLFW.GLFW_KEY_SPACE, 625},
            {"Alt", GLFW.GLFW_KEY_RIGHT_ALT, 125}, {"Win", GLFW.GLFW_KEY_RIGHT_SUPER, 125}, {"Menu", GLFW.GLFW_KEY_MENU, 125}, {"Ctrl", GLFW.GLFW_KEY_RIGHT_CONTROL, 125}},
    };
    private static final int UNIT = 14;
    private static final int GAP = 1;
    private static final int KB_WIDTH = 15 * (UNIT + GAP) - GAP;
    private static final int KB_HEIGHT = 6 * (UNIT + GAP) - GAP;
    private static final int MOUSE_W = 46;

    public KeystrokesMod() {
        super("keystrokes", "Keystrokes", "Shows the keys and mouse buttons you're pressing. Pick just WASD or the whole keyboard.", 0.005, 0.55, false);
        background.value = false;
    }

    public static void onScroll(double amount) {
        if (amount > 0) {
            scrollUpAt = System.currentTimeMillis();
        } else if (amount < 0) {
            scrollDownAt = System.currentTimeMillis();
        }
    }

    private boolean fullKeyboard() {
        return layout.value >= 2;
    }

    private boolean mouse() {
        return layout.value == 0 || layout.value == 2;
    }

    @Override
    public int width() {
        if (fullKeyboard()) {
            return KB_WIDTH + (mouse() ? MOUSE_W + 4 : 0);
        }
        return 3 * 22 - 2;
    }

    @Override
    public int height() {
        if (fullKeyboard()) {
            return Math.max(KB_HEIGHT, mouse() ? 60 : 0);
        }
        int h = 2 * 22 - 2;
        if (mouse()) {
            h += 22;
        }
        if (space.value) {
            h += 14;
        }
        return h;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview) {
        if (background.value) {
            ctx.fill(-2, -2, width() + 2, height() + 2, backgroundColor.value);
        }
        if (fullKeyboard()) {
            drawKeyboard(ctx);
            if (mouse()) {
                drawMouse(ctx, KB_WIDTH + 4, 0, MOUSE_W, true);
            }
            return;
        }
        var o = mc().options;
        key(ctx, 22, 0, 20, 20, label(o.forwardKey), o.forwardKey.isPressed());
        key(ctx, 0, 22, 20, 20, label(o.leftKey), o.leftKey.isPressed());
        key(ctx, 22, 22, 20, 20, label(o.backKey), o.backKey.isPressed());
        key(ctx, 44, 22, 20, 20, label(o.rightKey), o.rightKey.isPressed());
        int y = 44;
        if (mouse()) {
            drawMouse(ctx, 0, y, 64, false);
            y += 22;
        }
        if (space.value) {
            key(ctx, 0, y, 64, 12, "———", o.jumpKey.isPressed());
        }
    }

    private void drawKeyboard(DrawContext ctx) {
        int y = 0;
        for (Object[][] row : KEYBOARD) {
            int x = 0;
            for (Object[] k : row) {
                int w = (int) Math.round((int) k[2] / 100.0 * (UNIT + GAP)) - GAP;
                boolean down = InputUtil.isKeyPressed(mc().getWindow(), (int) k[1]);
                key(ctx, x, y, w, UNIT, (String) k[0], down);
                x += w + GAP;
            }
            y += UNIT + GAP;
        }
    }

    /** LMB / RMB side by side (with CPS), and for the full keyboard also middle click and scroll. */
    private void drawMouse(DrawContext ctx, int x, int y, int w, boolean tall) {
        long window = mc().getWindow().getHandle();
        boolean left = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean right = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        boolean middle = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_MIDDLE) == GLFW.GLFW_PRESS;
        int half = (w - 2) / 2;
        int bh = tall ? 28 : 20;
        key(ctx, x, y, half, bh, cps.value ? CpsMod.cps(true) + "" : "LMB", left);
        key(ctx, x + half + 2, y, w - half - 2, bh, cps.value ? CpsMod.cps(false) + "" : "RMB", right);
        if (tall) {
            long now = System.currentTimeMillis();
            key(ctx, x, y + bh + 2, w, 9, "▲", now - scrollUpAt < 150);
            key(ctx, x, y + bh + 12, w, 9, "MMB", middle);
            key(ctx, x, y + bh + 22, w, 9, "▼", now - scrollDownAt < 150);
        }
    }

    private void key(DrawContext ctx, int x, int y, int w, int h, String label, boolean down) {
        ctx.fill(x, y, x + w, y + h, down ? pressedColor.value : keyColor.value);
        if (label.isEmpty()) {
            return;
        }
        var font = font();
        float s = h < 12 || font.getWidth(label) > w - 2 ? 0.5f : 1f;
        int tw = Math.round(font.getWidth(label) * s);
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x + (w - tw) / 2f, y + (h - 8 * s) / 2f + (s < 1 ? 0 : 0.5f));
        m.scale(s, s);
        ctx.drawText(font, label, 0, 0, down ? pressedText.value : textColor.value, shadow.value && !down);
        m.popMatrix();
    }

    private static String label(KeyBinding key) {
        String s = key.getBoundKeyLocalizedText().getString();
        return s.length() > 3 ? s.substring(0, 3) : s;
    }
}
