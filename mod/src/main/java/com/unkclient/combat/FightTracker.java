package com.unkclient.combat;

import com.unkclient.world.WorldKey;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.HitResult;

/**
 * Watches your fights with other players. A fight starts when you hit a player (or one hits
 * you), and ends when one of you dies or nobody lands a hit for a while. Everything is counted
 * and the fight is saved with a timeline for the report.
 */
public final class FightTracker {
    private static final long IDLE_END_MS = 15000;
    private static final double MAX_RANGE = 12;

    private static Fight current;
    private static PlayerEntity opponent;
    private static float lastMyHealth = -1;
    private static float lastTheirHealth = -1;
    private static int lastHurtTime;
    private static Fight lastFinished;
    private static long lastFinishedAt;
    public static boolean enabled = true;

    private FightTracker() {
    }

    public static Fight current() {
        return current;
    }

    /** The fight that just ended (for the pop-up), or null after a while. */
    public static Fight justFinished() {
        return System.currentTimeMillis() - lastFinishedAt < 8000 ? lastFinished : null;
    }

    public static void init() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (enabled && world.isClient() && entity instanceof PlayerEntity target && player == MinecraftClient.getInstance().player) {
                onHit((ClientPlayerEntity) player, target);
            }
            return ActionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> tick(client));
        DuelWatch.init();
        // Kill messages in chat ("Gnoompje was slain by UNKISM", "You won!") end the fight right away.
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((message, overlay) -> onChat(message.getString()));
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, at) -> onChat(message.getString()));
    }

    private static final String[] KILL_WORDS = {"slain", "killed", "eliminated", "died", "shot", "knocked", "fell", "finished", "destroyed", "murdered", "defeated"};
    private static final String[] WIN_WORDS = {"you won", "victory", "you win", "winner: "};
    private static final String[] LOSS_WORDS = {"you lost", "defeat!", "you lose"};

    /** Reads chat for the end of the current fight. Only acts while a fight is going on, and only on the game thread. */
    private static void onChat(String raw) {
        MinecraftClient client = MinecraftClient.getInstance();
        Fight f = current;
        if (f == null || client.player == null || raw == null) {
            return;
        }
        String text = raw.toLowerCase(java.util.Locale.ROOT);
        String me = client.player.getName().getString().toLowerCase(java.util.Locale.ROOT);
        String them = f.opponent == null ? "" : f.opponent.toLowerCase(java.util.Locale.ROOT);
        if (them.isEmpty()) {
            return;
        }
        for (String w : LOSS_WORDS) {
            if (text.contains(w)) {
                client.execute(() -> { if (current == f) { f.event("loss", 0); finish(Fight.Result.LOSS); } });
                return;
            }
        }
        boolean won = false;
        for (String w : WIN_WORDS) {
            won |= text.contains(w) && (!w.equals("winner: ") || text.contains("winner: " + me));
        }
        // "<them> ... killed/slain ... <me>": they died to you (if they had died to you, you'd still be alive).
        if (!won && text.contains(them) && text.contains(me) && text.indexOf(them) < text.indexOf(me)) {
            for (String w : KILL_WORDS) {
                won |= text.contains(w);
            }
        }
        if (won) {
            client.execute(() -> {
                if (current == f && client.player != null && !client.player.isDead()) {
                    f.event("win", 0);
                    finish(Fight.Result.WIN);
                }
            });
        }
    }

    private static float hp(PlayerEntity p) {
        return p.getHealth() + p.getAbsorptionAmount();
    }

    private static void start(ClientPlayerEntity me, PlayerEntity them, boolean iHitFirst) {
        if (current != null) {
            finish(Fight.Result.NONE);
        }
        current = new Fight();
        current.opponent = them.getName().getString();
        current.opponentUuid = them.getUuidAsString();
        current.server = WorldKey.world();
        current.start = System.currentTimeMillis();
        current.firstHitMine = iHitFirst;
        current.ranked = RankedSetting.on();
        current.lastActivity = current.start;
        opponent = them;
        lastTheirHealth = hp(them);
        lastMyHealth = hp(me);
    }

    /** You hit a player. */
    private static void onHit(ClientPlayerEntity me, PlayerEntity target) {
        if (current == null || opponent == null || !opponent.getUuid().equals(target.getUuid())) {
            start(me, target, true);
        }
        Fight f = current;
        f.swings++;
        f.hits++;
        f.lastActivity = System.currentTimeMillis();
        boolean crit = me.fallDistance > 0 && !me.isOnGround() && !me.isClimbing() && !me.isTouchingWater() && me.getAttackCooldownProgress(0.5f) > 0.9f;
        if (crit) {
            f.crits++;
        }
        if (me.getAttackCooldownProgress(0.5f) >= 0.95f) {
            f.fullCooldownHits++;
        }
        if (me.isSprinting()) {
            f.sprintHits++;
        }
        f.reachTotal += Math.sqrt(target.getBoundingBox().squaredMagnitude(me.getEyePos()));
        f.combo++;
        f.theirCombo = 0;
        f.maxCombo = Math.max(f.maxCombo, f.combo);
        f.event(crit ? "crit" : "hit", 0);
    }

    /** You swung (left click). Called from the attack hook; only misses count here, hits come from onHit. */
    public static void onSwing(HitResult target) {
        if (!enabled || current == null || target == null) {
            return;
        }
        if (target.getType() != HitResult.Type.ENTITY) {
            current.swings++;
            current.misses++;
            current.event("miss", 0);
        }
    }

    private static void tick(MinecraftClient client) {
        ClientPlayerEntity me = client.player;
        if (me == null || client.world == null) {
            if (current != null) {
                finish(Fight.Result.NONE);
            }
            return;
        }
        float myHp = hp(me);
        // Getting hit by a player starts a fight with them if you're not in one.
        if (enabled && current == null && me.hurtTime > lastHurtTime && me.getAttacker() instanceof PlayerEntity attacker) {
            start(me, attacker, false);
        }
        lastHurtTime = me.hurtTime;
        if (current == null) {
            lastMyHealth = myHp;
            return;
        }
        Fight f = current;
        long now = System.currentTimeMillis();
        if (lastMyHealth >= 0 && myHp < lastMyHealth - 0.01f) {
            float d = lastMyHealth - myHp;
            f.damageTaken += d;
            f.hitsTaken++;
            f.theirCombo++;
            f.combo = 0;
            f.theirMaxCombo = Math.max(f.theirMaxCombo, f.theirCombo);
            f.lastActivity = now;
            f.event("taken", d);
        }
        lastMyHealth = myHp;

        Entity live = client.world.getEntityById(opponent.getId());
        if (live instanceof PlayerEntity them) {
            opponent = them;
            float theirHp = hp(them);
            if (lastTheirHealth >= 0 && theirHp < lastTheirHealth - 0.01f) {
                f.damageDealt += lastTheirHealth - theirHp;
            }
            // Servers that respawn the loser instantly: health jumps from almost dead straight back to full.
            boolean respawned = lastTheirHealth > 0 && lastTheirHealth <= 6 && theirHp >= them.getMaxHealth() - 0.5f && now - f.lastActivity < 3000;
            lastTheirHealth = theirHp;
            if (them.isDead() || theirHp <= 0 || them.deathTime > 0 || respawned) {
                f.event("win", 0);
                finish(Fight.Result.WIN);
                return;
            }
        }
        if (me.isDead() || myHp <= 0) {
            f.event("loss", 0);
            finish(Fight.Result.LOSS);
            return;
        }
        boolean gone = live == null || live.squaredDistanceTo(me) > MAX_RANGE * MAX_RANGE;
        if (now - f.lastActivity > IDLE_END_MS || (gone && now - f.lastActivity > 4000)) {
            // If they vanished right after taking damage while low, they most likely died.
            boolean likelyKill = live == null && lastTheirHealth > 0 && lastTheirHealth <= 6 && now - f.lastActivity < 6000;
            finish(likelyKill ? Fight.Result.WIN : Fight.Result.NONE);
        }
    }

    private static void finish(Fight.Result result) {
        Fight f = current;
        current = null;
        opponent = null;
        if (f == null) {
            return;
        }
        f.end = System.currentTimeMillis();
        f.result = result;
        // Ignore brushes that weren't really fights.
        if (f.hits + f.hitsTaken >= 3) {
            FightHistory.add(f);
            lastFinished = f;
            lastFinishedAt = f.end;
            // Ranked: tell UNK ELO quietly. It only counts if the other player's UNK Client reports it too.
            if (f.ranked && (result == Fight.Result.WIN || result == Fight.Result.LOSS) && f.opponentUuid != null) {
                com.google.gson.JsonObject a = new com.google.gson.JsonObject();
                a.addProperty("type", "eloKill");
                a.addProperty("other", f.opponentUuid.replace("-", ""));
                a.addProperty("role", result == Fight.Result.WIN ? "killer" : "victim");
                var mc = MinecraftClient.getInstance();
                var entry = mc.getCurrentServerEntry();
                a.addProperty("server", mc.isInSingleplayer() || entry == null ? "" : entry.address);
                a.addProperty("queue", DuelWatch.wasQueueFight(f));
                com.unkclient.phone.PhoneBridge.action(a);
            }
        }
    }
}
