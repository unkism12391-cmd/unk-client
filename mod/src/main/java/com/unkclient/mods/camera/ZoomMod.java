package com.unkclient.mods.camera;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import com.unkclient.mods.ZoomStateAccess;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;

/** Hold a key to zoom in. Scroll while zooming to zoom further. */
public class ZoomMod extends Mod {
    public static ZoomMod INSTANCE;
    public static KeyBinding key;

    private final Option.Int amount = add(new Option.Int("amount", "Zoom", 4, 2, 15, 1, "x"));
    private final Option.Bool smooth = add(new Option.Bool("smooth", "Smooth Zoom", true));
    private final Option.Bool scroll = add(new Option.Bool("scroll", "Scroll to Change Zoom", true));
    private final Option.Bool cinematic = add(new Option.Bool("cinematic", "Smooth Camera While Zoomed", false));

    private float extra = 1f;
    private float current = 1f;
    private boolean wasZooming;
    private boolean savedCinematic;

    public ZoomMod() {
        super("zoom", "Zoom", Category.UTILITY, "Hold the Zoom key (C by default, change it in Controls) to zoom in. Scroll to zoom more or less.", true);
        INSTANCE = this;
    }

    public boolean zooming() {
        return enabled && key != null && key.isPressed() && MinecraftClient.getInstance().currentScreen == null;
    }

    /** Called every frame. Moves the zoom toward where it should be. */
    public void frame() {
        MinecraftClient client = MinecraftClient.getInstance();
        boolean on = zooming();
        if (on && !wasZooming) {
            extra = 1f;
            if (cinematic.value) {
                savedCinematic = client.options.smoothCameraEnabled;
                client.options.smoothCameraEnabled = true;
            }
        } else if (!on && wasZooming && cinematic.value) {
            client.options.smoothCameraEnabled = savedCinematic;
        }
        wasZooming = on;
        float target = on ? 1f / (amount.value * extra) : 1f;
        current = smooth.value ? current + (target - current) * 0.35f : target;
        if (Math.abs(current - target) < 0.001f) {
            current = target;
        }
        ZoomStateAccess.set(current);
    }

    /** Returns true if the scroll was used for zoom (so the hotbar doesn't change). */
    public boolean onScroll(double amountScrolled) {
        if (!zooming() || !scroll.value || amountScrolled == 0) {
            return false;
        }
        extra = Math.max(0.5f, Math.min(4f, extra * (amountScrolled > 0 ? 1.15f : 1f / 1.15f)));
        return true;
    }
}
