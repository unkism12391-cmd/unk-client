package com.unkclient.mods;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.unkclient.UnkClient;
import com.unkclient.mods.camera.FreelookMod;
import com.unkclient.mods.camera.HurtcamMod;
import com.unkclient.mods.camera.SnaplookMod;
import com.unkclient.mods.camera.ZoomMod;
import com.unkclient.mods.combat.ArmorDurabilityMod;
import com.unkclient.mods.combat.HitColorMod;
import com.unkclient.mods.combat.HitboxMod;
import com.unkclient.mods.combat.KillSoundsMod;
import com.unkclient.mods.hud.ArmorHudMod;
import com.unkclient.mods.hud.CooldownMod;
import com.unkclient.mods.visual.BlockOutlineMod;
import com.unkclient.mods.visual.CrosshairMod;
import com.unkclient.mods.visual.DamageTintMod;
import com.unkclient.mods.visual.FogMod;
import com.unkclient.mods.visual.ItemPhysicsMod;
import com.unkclient.mods.visual.MotionBlurMod;
import com.unkclient.mods.visual.NickHiderMod;
import com.unkclient.mods.visual.TntCountdownMod;
import com.unkclient.mods.visual.WeatherMod;
import com.unkclient.mods.world.MinimapMod;
import com.unkclient.mods.world.WaypointsMod;
import com.unkclient.mods.world.WorldMapMod;
import com.unkclient.world.MapData;
import com.unkclient.world.Waypoints;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import com.unkclient.mods.hud.ComboMod;
import com.unkclient.mods.hud.CoordsMod;
import com.unkclient.mods.hud.CpsMod;
import com.unkclient.mods.hud.FpsMod;
import com.unkclient.mods.hud.ItemCounterMod;
import com.unkclient.mods.hud.KeystrokesMod;
import com.unkclient.mods.hud.PingMod;
import com.unkclient.ui.HudEditorScreen;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

/** Every built-in mod, and their saved settings in config/unkclient/mods.json. */
public final class Mods {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("unkclient/mods.json");
    private static final List<Mod> ALL = new ArrayList<>();

    private Mods() {
    }

    public static void init() {
        ALL.add(new FpsMod());
        ALL.add(new CpsMod());
        ALL.add(new PingMod());
        ALL.add(new CoordsMod());
        ALL.add(new KeystrokesMod());
        ALL.add(new ArmorHudMod());
        ALL.add(new ItemCounterMod());
        ALL.add(new ComboMod());
        ALL.add(new CooldownMod());
        // Phase 2: visual, combat and camera.
        ALL.add(new CrosshairMod());
        ALL.add(new HitColorMod());
        ALL.add(new DamageTintMod());
        ALL.add(new ArmorDurabilityMod());
        ALL.add(new HitboxMod());
        ALL.add(new HurtcamMod());
        ALL.add(new KillSoundsMod());
        ALL.add(new BlockOutlineMod());
        ALL.add(new FogMod());
        ALL.add(new WeatherMod());
        ALL.add(new ItemPhysicsMod());
        ALL.add(new TntCountdownMod());
        ALL.add(new MotionBlurMod());
        ALL.add(new NickHiderMod());
        ALL.add(new ZoomMod());
        ALL.add(new SnaplookMod());
        ALL.add(new FreelookMod());
        // Phase 3: world.
        ALL.add(new WaypointsMod());
        ALL.add(new MinimapMod());
        ALL.add(new WorldMapMod());
        // Phase 4: social.
        ALL.add(new com.unkclient.mods.social.TierTagsMod());
        ALL.add(new com.unkclient.mods.hud.StickyNotesMod());
        ALL.add(new com.unkclient.mods.hud.MomentumMod());
        // Phase 5: fights.
        ALL.add(new com.unkclient.mods.combat.FightTrackerMod());
        // Phase 6.
        ALL.add(new com.unkclient.mods.hud.TotemMod());
        ALL.add(new com.unkclient.mods.hud.PotionTimerMod());
        ALL.add(new com.unkclient.mods.hud.InventoryHudMod());
        ALL.add(new com.unkclient.mods.visual.CompassMod());
        ALL.add(new com.unkclient.mods.visual.ParticlesMod());
        ALL.add(new com.unkclient.mods.visual.HighlightsMod());
        ALL.add(new com.unkclient.mods.social.PhoneMod());
        ALL.add(new com.unkclient.mods.hud.PartyHudMod());
        load();
        com.unkclient.social.CosmeticSettings.load();
        com.unkclient.ui.EscPanel.register();
        WorldRenderEvents.AFTER_ENTITIES.register(context -> WaypointsMod.INSTANCE.drawBeams(context));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            Waypoints.save();
            MapData.shutdown();
        });
        CpsMod.init();
        ComboMod.init();
        KillSoundsMod.INSTANCE.init();
        com.unkclient.combat.FightTracker.init();
        com.unkclient.mods.visual.ParticlesMod.INSTANCE.init();
        WorldRenderEvents.AFTER_ENTITIES.register(context -> com.unkclient.mods.visual.HighlightsMod.INSTANCE.draw(context));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            HitColorMod.INSTANCE.tick();
            HitboxMod.INSTANCE.tick();
            SnaplookMod.INSTANCE.tick();
            FreelookMod.INSTANCE.tick();
            WaypointsMod.INSTANCE.tick();
            WorldMapMod.INSTANCE.tick();
            com.unkclient.social.Cosmetics.tick();
            com.unkclient.mods.combat.FightTrackerMod.INSTANCE.tick();
            com.unkclient.mods.hud.PartyHudMod.INSTANCE.tick();
            com.unkclient.combat.StatsHistory.tick(client);
        });
    }

    /** Extra HUD layers: motion blur first (under everything), damage tint, the crosshair, and TNT timers. */
    public static void registerHud() {
        HudElementRegistry.addFirst(Identifier.of("unkclient", "damage_tint"), (ctx, tick) -> DamageTintMod.INSTANCE.draw(ctx));
        HudElementRegistry.addFirst(Identifier.of("unkclient", "motion_blur"), (ctx, tick) -> MotionBlurMod.INSTANCE.drawLastFrame(ctx));
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (ctx, tick) -> {
            if (!CrosshairMod.INSTANCE.draw(ctx)) {
                vanilla.render(ctx, tick);
            }
        });
        HudElementRegistry.addLast(Identifier.of("unkclient", "tnt"), (ctx, tick) -> TntCountdownMod.INSTANCE.draw(ctx));
        HudElementRegistry.addLast(Identifier.of("unkclient", "waypoints"), (ctx, tick) -> WaypointsMod.INSTANCE.drawLabels(ctx));
        HudElementRegistry.addLast(Identifier.of("unkclient", "fights"), (ctx, tick) -> com.unkclient.mods.combat.FightTrackerMod.INSTANCE.draw(ctx));
        HudElementRegistry.addLast(Identifier.of("unkclient", "compass"), (ctx, tick) -> com.unkclient.mods.visual.CompassMod.INSTANCE.draw(ctx));
    }

    /** Keys for zoom, snaplook and speclook, editable in Controls with the other UNK keys. */
    public static void registerKeys(KeyBinding.Category category) {
        ZoomMod.key = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.unkclient.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, category));
        SnaplookMod.key = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.unkclient.snaplook", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, category));
        FreelookMod.key = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.unkclient.freelook", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, category));
        WaypointsMod.addKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.unkclient.waypoint_add", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, category));
        WaypointsMod.toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.unkclient.waypoint_toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_N, category));
        com.unkclient.mods.combat.FightTrackerMod.reportKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.unkclient.fight_report", InputUtil.Type.KEYSYM, InputUtil.UNKNOWN_KEY.getCode(), category));
        com.unkclient.mods.visual.CompassMod.key = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.unkclient.compass", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_Z, category));
        WorldMapMod.key = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.unkclient.world_map", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_M, category));
    }

    public static List<Mod> all() {
        return ALL;
    }

    public static List<HudMod> huds() {
        List<HudMod> out = new ArrayList<>();
        for (Mod m : ALL) {
            if (m instanceof HudMod h) {
                out.add(h);
            }
        }
        return out;
    }

    /* ---------- Saving ---------- */

    private static void load() {
        if (!Files.exists(FILE)) {
            return;
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            for (Mod m : ALL) {
                JsonElement e = root.get(m.id);
                if (e == null || !e.isJsonObject()) {
                    continue;
                }
                JsonObject o = e.getAsJsonObject();
                if (o.has("enabled")) {
                    m.enabled = o.get("enabled").getAsBoolean();
                }
                if (m instanceof HudMod h) {
                    if (o.has("x")) {
                        h.x = o.get("x").getAsDouble();
                    }
                    if (o.has("y")) {
                        h.y = o.get("y").getAsDouble();
                    }
                    if (o.has("scale")) {
                        h.scale = o.get("scale").getAsFloat();
                    }
                }
                JsonObject opts = o.has("options") && o.get("options").isJsonObject() ? o.getAsJsonObject("options") : new JsonObject();
                for (Option opt : m.options) {
                    if (opts.has(opt.key)) {
                        try {
                            opt.load(opts.get(opt.key));
                        } catch (RuntimeException ignored) {
                            // a bad value keeps the default
                        }
                    }
                }
            }
        } catch (Exception e) {
            UnkClient.LOGGER.warn("Could not read mods.json, using defaults", e);
        }
    }

    public static void save() {
        JsonObject root = new JsonObject();
        for (Mod m : ALL) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.enabled);
            if (m instanceof HudMod h) {
                o.addProperty("x", h.x);
                o.addProperty("y", h.y);
                o.addProperty("scale", h.scale);
            }
            JsonObject opts = new JsonObject();
            for (Option opt : m.options) {
                if (!(opt instanceof Option.Action)) {
                    opts.add(opt.key, opt.save());
                }
            }
            o.add("options", opts);
            root.add(m.id, o);
        }
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(root));
        } catch (Exception e) {
            UnkClient.LOGGER.warn("Could not save mods.json", e);
        }
    }

    /* ---------- Drawing the HUD mods ---------- */

    public static void renderHud(DrawContext ctx, RenderTickCounter tick) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.options.hudHidden || client.player == null || client.currentScreen instanceof HudEditorScreen) {
            return;
        }
        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();
        for (HudMod h : huds()) {
            if (!h.enabled || !h.visible()) {
                continue;
            }
            drawAt(ctx, h, sw, sh, false);
        }
    }

    public static void drawAt(DrawContext ctx, HudMod h, int sw, int sh, boolean preview) {
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(h.screenX(sw), h.screenY(sh));
        m.scale(h.scale, h.scale);
        try {
            h.draw(ctx, preview);
        } catch (RuntimeException e) {
            UnkClient.LOGGER.debug("HUD mod {} failed to draw", h.id, e);
        }
        m.popMatrix();
    }
}
