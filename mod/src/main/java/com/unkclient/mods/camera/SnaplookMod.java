package com.unkclient.mods.camera;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;

/** Hold a key to look at yourself (or behind you) for a moment, then snap back. */
public class SnaplookMod extends Mod {
    public static SnaplookMod INSTANCE;
    public static KeyBinding key;

    private final Option.Choice view = add(new Option.Choice("view", "View", 0, "Front (see your face)", "Back"));
    private final Option.Choice mode = add(new Option.Choice("mode", "Key", 0, "Hold", "Toggle"));

    private Perspective saved;
    private boolean active;
    private boolean toggledOn;

    public SnaplookMod() {
        super("snaplook", "Snaplook", Category.UTILITY, "Hold the Snaplook key (V by default) to switch to third person for a moment.", true);
        INSTANCE = this;
    }

    public void tick() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!enabled || key == null || client.player == null) {
            if (active) {
                stop(client);
            }
            return;
        }
        boolean want;
        if (mode.value == 1) {
            while (key.wasPressed()) {
                toggledOn = !toggledOn;
            }
            want = toggledOn;
        } else {
            want = key.isPressed();
        }
        if (want && !active) {
            saved = client.options.getPerspective();
            client.options.setPerspective(view.value == 0 ? Perspective.THIRD_PERSON_FRONT : Perspective.THIRD_PERSON_BACK);
            active = true;
        } else if (!want && active) {
            stop(client);
        }
    }

    private void stop(MinecraftClient client) {
        if (saved != null) {
            client.options.setPerspective(saved);
        }
        active = false;
    }
}
