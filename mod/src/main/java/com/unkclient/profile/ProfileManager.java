package com.unkclient.profile;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.unkclient.UnkClient;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.particle.ParticlesMode;
import net.minecraft.text.Text;

public final class ProfileManager {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("unkclient/profiles.json");
   private static ProfileManager.Config config = new ProfileManager.Config();

   private ProfileManager() {
   }

   public static void load() {
      if (Files.exists(FILE)) {
         try {
            ProfileManager.Config loaded = (ProfileManager.Config)GSON.fromJson(Files.readString(FILE), ProfileManager.Config.class);
            if (loaded != null && loaded.profiles != null && !loaded.profiles.isEmpty()) {
               config = loaded;
               config.profiles.stream().filter(p -> p.name.equals("Max FPS") && p.vignette == null).forEach(Profile::applyLeanExtras);
               if (config.version < 2) {
                  // Older versions put PvP on the 5 key, which is also hotbar slot 5. Take it off once.
                  config.profiles.stream().filter(p -> p.name.equals("PvP") && Integer.valueOf(53).equals(p.key)).forEach(p -> p.key = null);
                  config.version = 2;
                  save();
               }
               return;
            }

            UnkClient.LOGGER.warn("profiles.json has no profiles, using the defaults");
         } catch (Exception e) {
            UnkClient.LOGGER.error("Could not read profiles.json, using the defaults", e);
            return;
         }
      }

      save();
   }

   public static void save() {
      try {
         Files.createDirectories(FILE.getParent());
         Files.writeString(FILE, GSON.toJson(config));
      } catch (IOException e) {
         UnkClient.LOGGER.error("Could not save profiles.json", e);
      }
   }

   public static String activeName() {
      return config.active;
   }

   public static List<Profile> profiles() {
      return List.copyOf(config.profiles);
   }

   public static String exportActive() {
      return config.profiles.stream().filter(p -> p.name.equalsIgnoreCase(config.active)).findFirst().<String>map(GSON::toJson).orElse("");
   }

   public static String importProfile(String json) {
      try {
         Profile profile = (Profile)GSON.fromJson(json, Profile.class);
         if (profile != null && profile.name != null) {
            config.profiles.removeIf(p -> p.name.equalsIgnoreCase(profile.name));
            config.profiles.add(profile);
            save();
            return profile.name;
         } else {
            return null;
         }
      } catch (RuntimeException e) {
         return null;
      }
   }

   public static void onKey(MinecraftClient client, int key) {
      if (client.currentScreen == null && client.player != null) {
         for (Profile profile : config.profiles) {
            if (profile.key != null && profile.key == key) {
               apply(profile.name);
               return;
            }
         }
      }
   }

   public static void toggle() {
      apply(config.active.equalsIgnoreCase(config.toggleB) ? config.toggleA : config.toggleB);
   }

   public static void cycle() {
      List<Profile> profiles = config.profiles;
      int current = 0;

      for (int i = 0; i < profiles.size(); i++) {
         if (profiles.get(i).name.equalsIgnoreCase(config.active)) {
            current = i;
         }
      }

      apply(profiles.get((current + 1) % profiles.size()).name);
   }

   public static void apply(String name) {
      Profile profile = config.profiles.stream().filter(p -> p.name.equalsIgnoreCase(name)).findFirst().orElse(null);
      if (profile == null) {
         UnkClient.LOGGER.warn("No profile named {}", name);
      } else {
         MinecraftClient client = MinecraftClient.getInstance();
         GameOptions options = client.options;
         if (profile.graphics != null) {
            GraphicsMode mode = GraphicsMode.valueOf(profile.graphics);
            options.getPreset().setValue(mode);
            options.applyGraphicsMode(mode);
         }

         set(options.getViewDistance(), profile.renderDistance);
         set(options.getSimulationDistance(), profile.simulationDistance);
         set(options.getBiomeBlendRadius(), profile.biomeBlend);
         set(options.getEntityShadows(), profile.entityShadows);
         set(options.getAo(), profile.smoothLighting);
         set(options.getEntityDistanceScaling(), profile.entityDistance);
         set(options.getMaxFps(), profile.maxFps);
         set(options.getEnableVsync(), profile.vsync);
         set(options.getBobView(), profile.viewBobbing);
         set(options.getDistortionEffectScale(), profile.screenEffects);
         set(options.getFovEffectScale(), profile.fovEffects);
         set(options.getVignette(), profile.vignette);
         set(options.getWeatherRadius(), profile.weatherRadius);
         set(options.getChunkFade(), profile.chunkFade);
         if (profile.particles != null) {
            options.getParticles().setValue(ParticlesMode.valueOf(profile.particles));
         }

         if (profile.clouds != null) {
            options.getCloudRenderMode().setValue(CloudRenderMode.valueOf(profile.clouds));
         }

         options.write();
         client.worldRenderer.reload();
         config.active = profile.name;
         save();
         client.inGameHud.setOverlayMessage(Text.literal("Profile: " + profile.name), false);
         UnkClient.LOGGER.info("Applied profile {}", profile.name);
         applyMods(profile);
         offerPack(client, profile);
      }
   }

   /** Turns the preset's mods on or off. */
   private static void applyMods(Profile profile) {
      if (profile.mods == null || profile.mods.isEmpty()) {
         return;
      }
      for (com.unkclient.mods.Mod m : com.unkclient.mods.Mods.all()) {
         Boolean want = profile.mods.get(m.id);
         if (want != null && m.enabled != want) {
            m.enabled = want;
            m.onToggle();
         }
      }
      com.unkclient.mods.Mods.save();
   }

   /** If a resource pack is linked and not on yet, ask before turning it on. */
   private static void offerPack(MinecraftClient client, Profile profile) {
      String id = profile.resourcePack;
      if (id == null || id.isEmpty()) {
         return;
      }
      var rpm = client.getResourcePackManager();
      if (!rpm.hasProfile(id) || rpm.getEnabledIds().contains(id)) {
         return;
      }
      var back = client.currentScreen;
      String packName = rpm.getProfile(id).getDisplayName().getString();
      client.setScreen(new net.minecraft.client.gui.screen.ConfirmScreen(yes -> {
         if (yes) {
            rpm.enable(id);
            client.options.refreshResourcePacks(rpm);
            client.options.write();
            client.reloadResources();
         }
         client.setScreen(back);
      }, Text.literal("Use \"" + packName + "\"?"), Text.literal("The " + profile.name + " preset has this resource pack linked. Turn it on now?")));
   }

   private static <T> void set(SimpleOption<T> option, T value) {
      if (value != null) {
         option.setValue(value);
      }
   }

   private static class Config {
      int version; // 0 in files from before this field existed, so they get migrated
      String active = "Vanilla";
      String toggleA = "Vanilla";
      String toggleB = "Optimized";
      List<Profile> profiles = new ArrayList<>(List.of(Profile.vanilla(), Profile.optimized(), Profile.maxFps(), Profile.pvp(), Profile.recording()));
   }
}
