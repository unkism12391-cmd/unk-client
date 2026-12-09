package com.unkclient.ui;

import com.unkclient.profile.Profile;
import com.unkclient.profile.ProfileManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** Link a resource pack to a preset. When you switch to the preset, you're asked whether to turn it on. */
public class PresetPackScreen extends Screen {
    private static final int ROW = 22;

    private final Screen parent;
    private final Profile profile;
    private final List<ResourcePackProfile> packs = new ArrayList<>();
    private int scroll;

    public PresetPackScreen(Screen parent, Profile profile) {
        super(Text.literal("Resource Pack for " + profile.name));
        this.parent = parent;
        this.profile = profile;
    }

    private int rows() {
        return Math.max(1, (this.height - 94) / ROW);
    }

    @Override
    protected void init() {
        var rpm = this.client.getResourcePackManager();
        rpm.scanPacks();
        packs.clear();
        for (ResourcePackProfile p : rpm.getProfiles()) {
            if (!p.isRequired() && !p.getId().equals("vanilla") && !p.getId().startsWith("fabric")) {
                packs.add(p);
            }
        }
        int y = 32;
        String none = profile.resourcePack == null || profile.resourcePack.isEmpty() ? "> None <" : "None";
        this.addDrawableChild(ButtonWidget.builder(Text.literal(none), b -> pick(null)).dimensions(this.width / 2 - 150, y, 300, 20).build());
        y += ROW;
        scroll = Math.max(0, Math.min(scroll, packs.size() - rows()));
        for (int i = scroll; i < Math.min(packs.size(), scroll + rows()); i++) {
            ResourcePackProfile p = packs.get(i);
            String name = p.getDisplayName().getString();
            boolean on = p.getId().equals(profile.resourcePack);
            this.addDrawableChild(ButtonWidget.builder(Text.literal(on ? "> " + name + " <" : name), b -> pick(p.getId()))
                .dimensions(this.width / 2 - 150, y, 300, 20).build());
            y += ROW;
        }
        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> this.close()).dimensions(this.width / 2 - 100, this.height - 27, 200, 20).build());
    }

    private void pick(String id) {
        profile.resourcePack = id;
        ProfileManager.save();
        this.clearAndInit();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFFFF);
        if (packs.isEmpty()) {
            ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal("No resource packs found. Put some in your resourcepacks folder."), this.width / 2, 70, 0xFFA0A0A0);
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
        this.client.setScreen(parent);
    }
}
