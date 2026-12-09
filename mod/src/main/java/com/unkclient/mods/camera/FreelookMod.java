package com.unkclient.mods.camera;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.math.MathHelper;

/**
 * Speclook / freelook: hold a key and move the mouse to look around your player without turning
 * them, like a spectator camera on a string. Let go and the view goes back.
 */
public class FreelookMod extends Mod {
    public static FreelookMod INSTANCE;
    public static KeyBinding key;

    private final Option.Bool thirdPerson = add(new Option.Bool("third_person", "Switch to Third Person", true));
    private final Option.Bool invert = add(new Option.Bool("invert", "Invert Up/Down", false));

    private boolean active;
    private float yaw;
    private float pitch;
    private Perspective saved;

    public FreelookMod() {
        super("freelook", "Speclook (Freelook)", Category.UTILITY,
            "Hold the Speclook key (Left Alt by default) and move your mouse to look around without turning your player.", true);
        INSTANCE = this;
    }

    public boolean active() {
        return active;
    }

    public float yaw() {
        return yaw;
    }

    public float pitch() {
        return pitch;
    }

    public void tick() {
        MinecraftClient client = MinecraftClient.getInstance();
        boolean want = enabled && key != null && key.isPressed() && client.player != null && client.currentScreen == null;
        if (want && !active) {
            yaw = client.player.getYaw();
            pitch = client.player.getPitch();
            saved = client.options.getPerspective();
            if (thirdPerson.value && saved.isFirstPerson()) {
                client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            }
            active = true;
        } else if (!want && active) {
            active = false;
            if (saved != null) {
                client.options.setPerspective(saved);
            }
        }
    }

    /** Mouse movement while freelooking turns the camera instead of the player. Same math as vanilla. */
    public void look(double dx, double dy) {
        yaw += (float) dx * 0.15f;
        pitch = MathHelper.clamp(pitch + (float) (invert.value ? -dy : dy) * 0.15f, -90f, 90f);
    }
}
