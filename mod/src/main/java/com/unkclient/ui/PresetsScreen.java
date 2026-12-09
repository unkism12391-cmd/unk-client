package com.unkclient.ui;

import com.unkclient.profile.Profile;
import com.unkclient.profile.ProfileManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

public class PresetsScreen extends Screen {
   private final Screen parent;

   public PresetsScreen(Screen var1) {
      super(Text.literal("Setting Presets"));
      this.parent = var1;
   }

   protected void init() {
      int var1 = this.width / 2 - 155;
      byte var2 = 36;
      int var3 = this.height - 34;
      String var4 = ProfileManager.activeName();

      for (Profile var6 : ProfileManager.profiles()) {
         if (var2 + 20 > var3) {
            break;
         }

         boolean var7 = var6.name.equalsIgnoreCase(var4);
         String var8 = var7 ? var6.name + " (active)" : var6.name;
         this.addDrawableChild(ButtonWidget.builder(Text.literal(var8), var2x -> {
            ProfileManager.apply(var6.name);
            this.client.setScreen(new PresetsScreen(this.parent));
         }).dimensions(var1, var2, 250, 20).build());
         this.addDrawableChild(
            ButtonWidget.builder(Text.literal("Edit"), var2x -> this.client.setScreen(new PresetEditScreen(this, var6)))
               .dimensions(var1 + 256, var2, 54, 20)
               .build()
         );
         var2 += 24;
      }

      this.addDrawableChild(
         ButtonWidget.builder(ScreenTexts.DONE, var1x -> this.close()).dimensions(this.width / 2 - 100, this.height - 27, 200, 20).build()
      );
   }

   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      super.render(context, mouseX, mouseY, deltaTicks);
      context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 15, -1);
   }

   public void close() {
      this.client.setScreen(this.parent);
   }
}
