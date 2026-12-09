package com.unkclient.module;

import net.minecraft.client.util.InputUtil.Type;

public class Setting {
   public static final int NO_KEY = -1;
   public final String id;
   public final String label;
   public final Setting.Kind kind;
   public final int min;
   public final int max;
   public final int fallback;
   public final String suffix;
   public final String[] choices;
   public int value;
   /** Sliders snap to this step (Max FPS moves in 10s, like Minecraft's own slider). */
   public int step = 1;
   /** Shown instead of the number at the top of the slider, e.g. Max FPS 260 is "Unlimited". */
   public String maxLabel;

   private Setting(String label, Setting.Kind kind, int min, int max, int value, String suffix, String... choices) {
      this.id = label.toLowerCase().replace(' ', '_');
      this.label = label;
      this.kind = kind;
      this.min = min;
      this.max = max;
      this.fallback = value;
      this.value = value;
      this.suffix = suffix;
      this.choices = choices;
   }

   public static Setting slider(String label, int min, int max, int value, String suffix) {
      return new Setting(label, Setting.Kind.SLIDER, min, max, value, suffix);
   }

   public Setting step(int step) {
      this.step = Math.max(1, step);
      return this;
   }

   public Setting maxLabel(String text) {
      this.maxLabel = text;
      return this;
   }

   public static Setting choice(String label, int value, String... choices) {
      return new Setting(label, Setting.Kind.CHOICE, 0, choices.length - 1, value, "", choices);
   }

   public static Setting key(String label, int value) {
      return new Setting(label, Setting.Kind.KEY, -1, Integer.MAX_VALUE, value, "");
   }

   public static Setting toggle(String label, boolean value) {
      return new Setting(label, Setting.Kind.TOGGLE, 0, 1, value ? 1 : 0, "");
   }

   public boolean on() {
      return this.value != 0;
   }

   public void next() {
      this.value = this.value >= this.max ? this.min : this.value + 1;
   }

   public void set(int next) {
      this.value = Math.max(this.min, Math.min(this.max, next));
   }

   /** The value as text, without the label (the editor adds "Label: " itself). */
   public String display() {
      return switch (this.kind) {
         case TOGGLE -> this.on() ? "ON" : "OFF";
         case CHOICE -> this.choices[this.value];
         case SLIDER -> this.maxLabel != null && this.value >= this.max ? this.maxLabel : this.value + this.suffix;
         case KEY -> this.value == -1 ? "None" : Type.KEYSYM.createFromCode(this.value).getLocalizedText().getString();
      };
   }

   public enum Kind {
      TOGGLE,
      CHOICE,
      SLIDER,
      KEY;
   }
}
