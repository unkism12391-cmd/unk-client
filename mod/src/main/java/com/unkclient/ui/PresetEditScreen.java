package com.unkclient.ui;

import com.unkclient.module.Setting;
import com.unkclient.profile.Profile;
import com.unkclient.profile.ProfileManager;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

public class PresetEditScreen extends Screen {
   private static final int KEY_ESCAPE = 256;
   private static final int ROW = 24;
   private static final int TOP = 32;
   private final Screen parent;
   private final Profile profile;
   private final List<Setting> settings;
   private final Map<Setting, ButtonWidget> keyButtons = new HashMap<>();
   private Setting listening;
   private int page;

   public PresetEditScreen(Screen var1, Profile var2) {
      super(Text.literal("Edit Preset: " + var2.name));
      this.parent = var1;
      this.profile = var2;
      this.settings = var2.toSettings();
   }

   private int perPage() {
      int var1 = Math.max(1, (this.height - 32 - 108) / 24);
      return var1 * 2;
   }

   protected void init() {
      this.keyButtons.clear();
      int var1 = this.perPage();
      int var2 = Math.max(1, (this.settings.size() + var1 - 1) / var1);
      this.page = Math.min(this.page, var2 - 1);
      int var3 = this.page * var1;
      int var4 = Math.min(this.settings.size(), var3 + var1);

      for (int var5 = var3; var5 < var4; var5++) {
         int var6 = var5 - var3;
         int var7 = this.width / 2 - 155 + var6 % 2 * 160;
         int var8 = 32 + var6 / 2 * 24;
         this.addSetting(this.settings.get(var5), var7, var8);
      }

      int var9 = this.height - 27;
      if (var2 > 1) {
         int var10 = var9 - 24;
         ButtonWidget var11 = ButtonWidget.builder(Text.literal("< Previous"), var1x -> this.turn(-1))
            .dimensions(this.width / 2 - 155, var10, 150, 20)
            .build();
         ButtonWidget var12 = ButtonWidget.builder(Text.literal("Next >"), var1x -> this.turn(1)).dimensions(this.width / 2 + 5, var10, 150, 20).build();
         var11.active = this.page > 0;
         var12.active = this.page < var2 - 1;
         this.addDrawableChild(var11);
         this.addDrawableChild(var12);
      }

      // Which UNK mods this preset switches, and a resource pack to go with it.
      int extraY = var9 - (var2 > 1 ? 48 : 24);
      int modCount = this.profile.mods == null ? 0 : this.profile.mods.size();
      this.addDrawableChild(ButtonWidget.builder(Text.literal("Mods in Preset (" + modCount + ")..."), b -> this.client.setScreen(new PresetModsScreen(this, this.profile)))
         .dimensions(this.width / 2 - 155, extraY, 150, 20).build());
      String pack = this.profile.resourcePack == null || this.profile.resourcePack.isEmpty() ? "None" : packName(this.profile.resourcePack);
      this.addDrawableChild(ButtonWidget.builder(Text.literal("Pack: " + pack), b -> this.client.setScreen(new PresetPackScreen(this, this.profile)))
         .dimensions(this.width / 2 + 5, extraY, 150, 20).build());

      this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, var1x -> this.save()).dimensions(this.width / 2 - 155, var9, 150, 20).build());
      this.addDrawableChild(ButtonWidget.builder(ScreenTexts.CANCEL, var1x -> this.close()).dimensions(this.width / 2 + 5, var9, 150, 20).build());
   }

   private String packName(String id) {
      var p = this.client.getResourcePackManager().getProfile(id);
      return p == null ? id.replace("file/", "") : p.getDisplayName().getString();
   }

   private void turn(int var1) {
      this.page += var1;
      this.listening = null;
      this.client.setScreen(this);
   }

   private void addSetting(Setting var1, int var2, int var3) {
      switch (var1.kind) {
         case SLIDER:
            this.addDrawableChild(new PresetEditScreen.SettingSlider(var2, var3, var1));
            break;
         case KEY:
            ButtonWidget var4 = ButtonWidget.builder(label(var1), var2x -> {
               this.listening = var1;
               var2x.setMessage(Text.literal(var1.label + ": > press a key <"));
            }).dimensions(var2, var3, 150, 20).build();
            this.keyButtons.put(var1, var4);
            this.addDrawableChild(var4);
            break;
         default:
            this.addDrawableChild(ButtonWidget.builder(label(var1), var1x -> {
               var1.next();
               var1x.setMessage(label(var1));
            }).dimensions(var2, var3, 150, 20).build());
      }
   }

   private static Text label(Setting var0) {
      return Text.literal(var0.label + ": " + var0.display());
   }

   private void save() {
      this.profile.fromSettings(this.settings);
      ProfileManager.save();
      if (this.profile.name.equalsIgnoreCase(ProfileManager.activeName())) {
         ProfileManager.apply(this.profile.name);
      }

      this.client.setScreen(this.parent);
   }

   public boolean keyPressed(KeyInput input) {
      if (this.listening != null) {
         int var2 = input.key();
         this.listening.set(var2 == 256 ? -1 : var2);
         ButtonWidget var3 = this.keyButtons.get(this.listening);
         if (var3 != null) {
            var3.setMessage(label(this.listening));
         }

         this.listening = null;
         return true;
      } else {
         return super.keyPressed(input);
      }
   }

   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      super.render(context, mouseX, mouseY, deltaTicks);
      context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 15, -1);
   }

   public void close() {
      this.client.setScreen(this.parent);
   }

   private static final class SettingSlider extends SliderWidget {
      private final Setting setting;

      SettingSlider(int var1, int var2, Setting var3) {
         super(var1, var2, 150, 20, Text.empty(), fraction(var3));
         this.setting = var3;
         this.updateMessage();
      }

      private static double fraction(Setting var0) {
         int var1 = var0.max - var0.min;
         return var1 <= 0 ? 0.0 : (double)(var0.value - var0.min) / var1;
      }

      /** The slider moved: store the new value, snapped to the setting's step. */
      protected void applyValue() {
         int range = this.setting.max - this.setting.min;
         int raw = this.setting.min + (int)Math.round(this.value * range);
         int step = this.setting.step;
         this.setting.set(this.setting.min + Math.round((raw - this.setting.min) / (float)step) * step);
         this.updateMessage();
      }

      /** Show the stored value (after applyValue, so the label is never one step behind). */
      protected void updateMessage() {
         this.setMessage(PresetEditScreen.label(this.setting));
      }
   }
}
