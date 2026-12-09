package com.unkclient;

import com.unkclient.mods.Mods;
import com.unkclient.music.Music;
import com.unkclient.music.MusicHud;
import com.unkclient.music.MusicSettings;
import com.unkclient.phone.PhoneBridge;
import com.unkclient.profile.ProfileManager;
import com.unkclient.ui.PhoneHud;
import com.unkclient.ui.PhoneScreen;
import com.unkclient.ui.UnkMenuScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.KeyBinding.Category;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.InputUtil.Type;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * UNK Client in game. Every key here can be changed in Options > Controls > Key Binds,
 * under "UNK Client".
 */
public class UnkClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("unkclient");

    private static KeyBinding toggleKey;
    private static KeyBinding cycleKey;
    private static KeyBinding menuKey;
    private static KeyBinding phoneKey;
    private static KeyBinding musicToggleKey;
    private static KeyBinding musicNextKey;
    private static KeyBinding musicPrevKey;
    private static KeyBinding lyricsKey;
    private static KeyBinding emoteKey;

    @Override
    public void onInitializeClient() {
        ProfileManager.load();
        MusicSettings.load();
        com.unkclient.content.Content.load();
        net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AFTER_ENTITIES.register(com.unkclient.content.CosmeticRenderer::render);
        Mods.init();
        PhoneBridge.start();
        Music.start();

        Category category = Category.create(Identifier.of("unkclient", "main"));
        menuKey = register("menu", GLFW.GLFW_KEY_RIGHT_SHIFT, category);
        phoneKey = register("phone", GLFW.GLFW_KEY_O, category);
        toggleKey = register("toggle", GLFW.GLFW_KEY_K, category);
        cycleKey = register("cycle", GLFW.GLFW_KEY_J, category);
        // Music keys start unset so they never clash with your other keys. Set them in Controls.
        int unset = InputUtil.UNKNOWN_KEY.getCode();
        musicToggleKey = register("music_toggle", unset, category);
        musicNextKey = register("music_next", unset, category);
        musicPrevKey = register("music_prev", unset, category);
        lyricsKey = register("lyrics_style", unset, category);
        emoteKey = register("emote_wheel", GLFW.GLFW_KEY_G, category);

        Mods.registerKeys(category);
        Mods.registerHud();
        HudElementRegistry.addLast(Identifier.of("unkclient", "mods"), Mods::renderHud);
        HudElementRegistry.addLast(Identifier.of("unkclient", "music"), MusicHud::render);
        HudElementRegistry.addLast(Identifier.of("unkclient", "phone"), PhoneHud::render);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.wasPressed()) {
                ProfileManager.toggle();
            }
            while (cycleKey.wasPressed()) {
                ProfileManager.cycle();
            }
            while (menuKey.wasPressed()) {
                client.setScreen(new UnkMenuScreen(client.currentScreen));
            }
            while (phoneKey.wasPressed()) {
                client.setScreen(new PhoneScreen());
            }
            while (musicToggleKey.wasPressed()) {
                Music.command("toggle");
            }
            while (musicNextKey.wasPressed()) {
                Music.command("next");
            }
            while (musicPrevKey.wasPressed()) {
                Music.command("prev");
            }
            while (emoteKey.wasPressed()) {
                if (client.currentScreen == null && client.player != null) {
                    client.setScreen(new com.unkclient.ui.EmoteWheelScreen(emoteKey));
                }
            }
            com.unkclient.content.Emotes.tick();
            com.unkclient.content.CosmeticRenderer.tick();
            while (lyricsKey.wasPressed()) {
                MusicSettings.LyricsMode next = MusicSettings.lyrics().next();
                MusicSettings.setLyrics(next);
                client.inGameHud.setOverlayMessage(Text.literal("Lyrics: " + next.label), false);
            }
        });
    }

    public static KeyBinding musicToggleKey() {
        return musicToggleKey;
    }

    public static KeyBinding musicNextKey() {
        return musicNextKey;
    }

    public static KeyBinding musicPrevKey() {
        return musicPrevKey;
    }

    public static KeyBinding emoteKey() {
        return emoteKey;
    }

    public static KeyBinding lyricsKey() {
        return lyricsKey;
    }

    public static KeyBinding toggleKey() {
        return toggleKey;
    }

    public static KeyBinding cycleKey() {
        return cycleKey;
    }

    public static KeyBinding menuKey() {
        return menuKey;
    }

    public static KeyBinding phoneKey() {
        return phoneKey;
    }

    private static KeyBinding register(String name, int key, Category category) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding("key.unkclient." + name, Type.KEYSYM, key, category));
    }
}
