package com.unkclient.ui;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Mods;
import com.unkclient.profile.Profile;
import com.unkclient.profile.ProfileManager;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** For each UNK mod: does this preset turn it On, Off, or leave it as it is? */
public class PresetModsScreen extends Screen {
    private static final int ROW = 22;

    private final Screen parent;
    private final Profile profile;
    private int scroll;

    public PresetModsScreen(Screen parent, Profile profile) {
        super(Text.literal("Mods in " + profile.name));
        this.parent = parent;
        this.profile = profile;
        if (profile.mods == null) {
            profile.mods = new LinkedHashMap<>();
        }
    }

    private int rows() {
        return Math.max(1, (this.height - 70) / ROW);
    }

    private static String state(Boolean b) {
        return b == null ? "Leave As Is" : b ? "On" : "Off";
    }

    @Override
    protected void init() {
        List<Mod> all = Mods.all();
        scroll = Math.max(0, Math.min(scroll, all.size() - rows()));
        int y = 32;
        for (int i = scroll; i < Math.min(all.size(), scroll + rows()); i++) {
            Mod m = all.get(i);
            Boolean cur = profile.mods.get(m.id);
            this.addDrawableChild(ButtonWidget.builder(Text.literal(state(cur)), b -> {
                // Cycle: leave as is -> on -> off -> leave as is.
                Boolean now = profile.mods.get(m.id);
                if (now == null) {
                    profile.mods.put(m.id, true);
                } else if (now) {
                    profile.mods.put(m.id, false);
                } else {
                    profile.mods.remove(m.id);
                }
                b.setMessage(Text.literal(state(profile.mods.get(m.id))));
            }).dimensions(this.width / 2 + 40, y, 110, 20).build());
            y += ROW;
        }
        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> this.close()).dimensions(this.width / 2 - 100, this.height - 27, 200, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFFFF);
        List<Mod> all = Mods.all();
        int y = 32;
        for (int i = scroll; i < Math.min(all.size(), scroll + rows()); i++) {
            ctx.drawTextWithShadow(this.textRenderer, all.get(i).name, this.width / 2 - 150, y + 6, 0xFFFFFFFF);
            y += ROW;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll = Math.max(0, scroll - (int) Math.signum(vertical));
        this.clearAndInit();
        return true;
    }

    @Override
    public void close() {
        ProfileManager.save();
        this.client.setScreen(parent);
    }
}
