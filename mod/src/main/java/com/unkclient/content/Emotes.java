package com.unkclient.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.unkclient.phone.PhoneBridge;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.math.MathHelper;

/**
 * Plays emotes: poses the player model from the emote's keyframes every frame. Yours stops when
 * you move. Other UNK players' emotes arrive through UNK Phone's network and play on them too.
 */
public final class Emotes {
    private record Playing(String id, long startedAt) {
    }

    private static final long REMOTE_MAX_MS = 30000;
    private static final Map<Integer, Playing> PLAYING = new HashMap<>();
    private static Perspective savedPerspective;
    private static double startX;
    private static double startZ;
    public static boolean thirdPerson = true;

    private Emotes() {
    }

    /** Start one of your emotes (or stop if it's already playing). */
    public static void play(String id) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || Content.emote(id) == null) {
            return;
        }
        Playing cur = PLAYING.get(c.player.getId());
        if (cur != null && cur.id().equals(id)) {
            stopMine();
            return;
        }
        PLAYING.put(c.player.getId(), new Playing(id, System.currentTimeMillis()));
        startX = c.player.getX();
        startZ = c.player.getZ();
        if (thirdPerson && c.options.getPerspective().isFirstPerson()) {
            savedPerspective = c.options.getPerspective();
            c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
        }
        share(id);
    }

    public static void stopMine() {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null) {
            return;
        }
        if (PLAYING.remove(c.player.getId()) != null) {
            share("");
        }
        if (savedPerspective != null) {
            c.options.setPerspective(savedPerspective);
            savedPerspective = null;
        }
    }

    /** Tells nearby UNK players (through the launcher) which emote you're doing ("" = stopped). */
    private static void share(String id) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (!PhoneBridge.connected() || c.world == null) {
            return;
        }
        JsonObject a = new JsonObject();
        a.addProperty("type", "emote");
        a.addProperty("id", id);
        JsonArray to = new JsonArray();
        for (AbstractClientPlayerEntity p : c.world.getPlayers()) {
            if (p != c.player && p.squaredDistanceTo(c.player) < 96 * 96 && to.size() < 24) {
                to.add(p.getUuid().toString().replace("-", ""));
            }
        }
        a.add("uuids", to);
        PhoneBridge.action(a);
    }

    public static void tick() {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || c.world == null) {
            PLAYING.clear();
            return;
        }
        // Moving (or the world changing) ends your emote.
        if (PLAYING.containsKey(c.player.getId())) {
            double dx = c.player.getX() - startX;
            double dz = c.player.getZ() - startZ;
            if (dx * dx + dz * dz > 0.04 || c.player.isDead()) {
                stopMine();
            }
        }
        // Other UNK players' emotes, from the launcher.
        JsonObject remote = PhoneBridge.obj(PhoneBridge.state(), "emotes");
        long now = System.currentTimeMillis();
        PLAYING.entrySet().removeIf(e -> e.getKey() != c.player.getId() && now - e.getValue().startedAt() > REMOTE_MAX_MS);
        if (remote != null) {
            for (AbstractClientPlayerEntity p : c.world.getPlayers()) {
                if (p == c.player) {
                    continue;
                }
                JsonObject r = PhoneBridge.obj(remote, p.getUuid().toString().replace("-", ""));
                if (r == null) {
                    continue;
                }
                String id = PhoneBridge.str(r, "id");
                long at = PhoneBridge.num(r, "at");
                if (id.isEmpty() || now - at > REMOTE_MAX_MS) {
                    PLAYING.remove(p.getId());
                } else {
                    Playing cur = PLAYING.get(p.getId());
                    if (cur == null || !cur.id().equals(id) || cur.startedAt() != at) {
                        PLAYING.put(p.getId(), new Playing(id, at));
                    }
                }
            }
        }
    }

    public static String playingMine() {
        MinecraftClient c = MinecraftClient.getInstance();
        Playing p = c.player == null ? null : PLAYING.get(c.player.getId());
        return p == null ? null : p.id();
    }

    /** Called after vanilla poses the model: overrides the parts the emote moves. */
    public static void pose(PlayerEntityModel model, int entityId) {
        Playing p = PLAYING.get(entityId);
        if (p == null) {
            return;
        }
        JsonObject e = Content.emote(p.id());
        if (e == null || !e.has("frames")) {
            return;
        }
        float cycle = Math.max(1, Content.num(e, "cycle", 20)) * 50f; // ms per loop
        float t = ((System.currentTimeMillis() - p.startedAt()) % (long) cycle) / cycle;
        JsonObject frames = e.getAsJsonObject("frames");
        apply(model.head, frames, "head", t);
        apply(model.body, frames, "body", t);
        apply(model.rightArm, frames, "rightArm", t);
        apply(model.leftArm, frames, "leftArm", t);
        apply(model.rightLeg, frames, "rightLeg", t);
        apply(model.leftLeg, frames, "leftLeg", t);
        if (frames.has("bob")) {
            float y = sample(frames.getAsJsonArray("bob"), t, 1);
            for (ModelPart part : new ModelPart[] {model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg}) {
                part.originY += y;
            }
        }
    }

    private static void apply(ModelPart part, JsonObject frames, String key, float t) {
        if (!frames.has(key)) {
            return;
        }
        JsonArray f = frames.getAsJsonArray(key);
        part.pitch = (float) Math.toRadians(sample(f, t, 1));
        part.yaw = (float) Math.toRadians(sample(f, t, 2));
        part.roll = (float) Math.toRadians(sample(f, t, 3));
    }

    /** Smoothly blends between the two keyframes around time t. */
    private static float sample(JsonArray frames, float t, int index) {
        JsonArray prev = null;
        JsonArray next = null;
        for (JsonElement el : frames) {
            JsonArray k = el.getAsJsonArray();
            if (k.get(0).getAsFloat() <= t) {
                prev = k;
            }
            if (k.get(0).getAsFloat() >= t && next == null) {
                next = k;
            }
        }
        if (prev == null) {
            prev = frames.get(0).getAsJsonArray();
        }
        if (next == null) {
            next = frames.get(frames.size() - 1).getAsJsonArray();
        }
        if (index >= prev.size() || index >= next.size()) {
            return 0f;
        }
        float t0 = prev.get(0).getAsFloat();
        float t1 = next.get(0).getAsFloat();
        float a = prev.get(index).getAsFloat();
        float b = next.get(index).getAsFloat();
        if (t1 <= t0) {
            return a;
        }
        float x = (t - t0) / (t1 - t0);
        float smooth = (1f - MathHelper.cos(x * (float) Math.PI)) / 2f;
        return a + (b - a) * smooth;
    }
}
