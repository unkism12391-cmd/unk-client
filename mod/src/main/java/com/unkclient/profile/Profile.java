package com.unkclient.profile;

import com.unkclient.module.Setting;
import java.util.List;

public class Profile {
   private static final String[] GRAPHICS = new String[]{"FAST", "FANCY", "FABULOUS"};
   private static final String[] PARTICLES = new String[]{"MINIMAL", "DECREASED", "ALL"};
   private static final String[] CLOUDS = new String[]{"OFF", "FAST", "FANCY"};
   public String name;
   public Integer renderDistance;
   public Integer simulationDistance;
   public String graphics;
   public String particles;
   public String clouds;
   public Integer biomeBlend;
   public Boolean entityShadows;
   public Boolean smoothLighting;
   public Double entityDistance;
   public Integer maxFps;
   public Boolean vsync;
   public Boolean viewBobbing;
   public Double screenEffects;
   public Double fovEffects;
   public Boolean vignette;
   public Integer weatherRadius;
   public Double chunkFade;
   public Integer key;
   /** UNK mods this preset turns on (true) or off (false). Mods not listed are left alone. */
   public java.util.Map<String, Boolean> mods;
   /** Resource pack linked to this preset (its id, e.g. "file/MyPack.zip"). You're asked before it's turned on. */
   public String resourcePack;

   public static Profile vanilla() {
      Profile p = new Profile();
      p.name = "Vanilla";
      p.renderDistance = 12;
      p.simulationDistance = 12;
      p.graphics = "FANCY";
      p.particles = "ALL";
      p.clouds = "FANCY";
      p.biomeBlend = 2;
      p.entityShadows = true;
      p.smoothLighting = true;
      p.entityDistance = 1.0;
      p.maxFps = 120;
      p.vsync = true;
      p.viewBobbing = true;
      p.screenEffects = 1.0;
      p.fovEffects = 1.0;
      return p;
   }

   public static Profile optimized() {
      Profile p = new Profile();
      p.name = "Optimized";
      p.renderDistance = 8;
      p.simulationDistance = 6;
      p.graphics = "FAST";
      p.particles = "MINIMAL";
      p.clouds = "OFF";
      p.biomeBlend = 0;
      p.entityShadows = false;
      p.smoothLighting = false;
      p.entityDistance = 0.75;
      p.maxFps = 260;
      p.vsync = false;
      p.viewBobbing = true;
      p.screenEffects = 1.0;
      p.fovEffects = 1.0;
      return p;
   }

   public static Profile maxFps() {
      Profile p = optimized();
      p.name = "Max FPS";
      // Anything that costs frames goes off.
      p.mods = new java.util.LinkedHashMap<>(java.util.Map.of("motion_blur", false, "minimap", false, "item_physics", false, "hitboxes", false, "fps", true));
      p.applyLeanExtras();
      p.renderDistance = 4;
      p.simulationDistance = 5;
      p.entityDistance = 0.5;
      p.viewBobbing = false;
      p.screenEffects = 0.0;
      p.fovEffects = 0.0;
      return p;
   }

   public void applyLeanExtras() {
      this.vignette = false;
      this.weatherRadius = 3;
      this.chunkFade = 0.0;
   }

   public static Profile pvp() {
      Profile p = optimized();
      p.name = "PvP";
      // No key by default: it used to be 5, which is also hotbar slot 5.
      p.mods = new java.util.LinkedHashMap<>(java.util.Map.of("keystrokes", true, "cps", true, "armor_hud", true, "combo", true,
         "hurtcam", true, "motion_blur", false, "item_physics", false));
      p.renderDistance = 6;
      p.simulationDistance = 5;
      p.viewBobbing = false;
      p.screenEffects = 0.0;
      p.fovEffects = 0.0;
      return p;
   }

   public static Profile recording() {
      Profile p = vanilla();
      p.name = "Recording";
      p.renderDistance = 16;
      p.simulationDistance = 10;
      p.biomeBlend = 3;
      p.maxFps = 60;
      return p;
   }

   private static int index(String[] values, String value) {
      for (int i = 0; i < values.length; i++) {
         if (values[i].equals(value)) {
            return i;
         }
      }

      return 0;
   }

   private static boolean orFalse(Boolean value) {
      return Boolean.TRUE.equals(value);
   }

   private static int percent(Double value) {
      return (int)Math.round((value == null ? 1.0 : value) * 100.0);
   }

   public List<Setting> toSettings() {
      return List.of(
         Setting.slider("Render Distance", 2, 32, this.renderDistance == null ? 12 : this.renderDistance, ""),
         Setting.slider("Simulation Distance", 5, 32, this.simulationDistance == null ? 12 : this.simulationDistance, ""),
         Setting.choice("Graphics", index(GRAPHICS, this.graphics), "Fast", "Fancy", "Fabulous"),
         Setting.choice("Particles", index(PARTICLES, this.particles), "Minimal", "Decreased", "All"),
         Setting.choice("Clouds", index(CLOUDS, this.clouds), "Off", "Fast", "Fancy"),
         Setting.slider("Biome Blend", 0, 7, this.biomeBlend == null ? 2 : this.biomeBlend, ""),
         // Minecraft's Max FPS slider goes 10 to 260 in steps of 10, and 260 means Unlimited.
         Setting.slider("Max FPS", 10, 260, this.maxFps == null ? 120 : this.maxFps, " fps").step(10).maxLabel("Unlimited"),
         Setting.slider("Entity Distance", 50, 500, percent(this.entityDistance), "%"),
         Setting.toggle("VSync", orFalse(this.vsync)),
         Setting.toggle("Entity Shadows", orFalse(this.entityShadows)),
         Setting.toggle("Smooth Lighting", orFalse(this.smoothLighting)),
         Setting.toggle("View Bobbing", orFalse(this.viewBobbing)),
         Setting.slider("Screen Effects", 0, 100, percent(this.screenEffects), "%"),
         Setting.slider("FOV Effects", 0, 100, percent(this.fovEffects), "%"),
         Setting.key("Keybind", this.key == null ? -1 : this.key)
      );
   }

   public void fromSettings(List<Setting> s) {
      this.renderDistance = s.get(0).value;
      this.simulationDistance = s.get(1).value;
      this.graphics = GRAPHICS[s.get(2).value];
      this.particles = PARTICLES[s.get(3).value];
      this.clouds = CLOUDS[s.get(4).value];
      this.biomeBlend = s.get(5).value;
      this.maxFps = s.get(6).value;
      this.entityDistance = s.get(7).value / 100.0;
      this.vsync = s.get(8).on();
      this.entityShadows = s.get(9).on();
      this.smoothLighting = s.get(10).on();
      this.viewBobbing = s.get(11).on();
      this.screenEffects = s.get(12).value / 100.0;
      this.fovEffects = s.get(13).value / 100.0;
      this.key = s.get(14).value;
   }
}
