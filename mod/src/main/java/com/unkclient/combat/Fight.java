package com.unkclient.combat;

import java.util.ArrayList;
import java.util.List;

/** One fight against one player, with everything counted and a timeline of what happened. */
public class Fight {
    public enum Result { WIN, LOSS, NONE }

    /** One moment in the fight. t = milliseconds since it started. */
    public static class Event {
        public long t;
        public String type; // hit, crit, miss, taken, win, loss
        public float value;

        public Event() {
        }

        Event(long t, String type, float value) {
            this.t = t;
            this.type = type;
            this.value = value;
        }
    }

    public String opponent;
    public String opponentUuid;
    public String server;
    public long start;
    public long end;
    public Result result = Result.NONE;

    public int swings;
    public int hits;
    public int misses;
    public int crits;
    public int fullCooldownHits;
    public int sprintHits;
    public int hitsTaken;
    public float damageDealt;
    public float damageTaken;
    public int maxCombo;
    public int theirMaxCombo;
    public double reachTotal;
    public boolean firstHitMine;
    /** Ranked was on when this fight started (locked in, so switching it off mid-fight changes nothing). */
    public transient boolean ranked;
    public List<Event> events = new ArrayList<>();

    transient int combo;
    transient int theirCombo;
    transient long lastActivity;

    void event(String type, float value) {
        if (events.size() < 2000) {
            events.add(new Event(System.currentTimeMillis() - start, type, value));
        }
    }

    public long durationMs() {
        return Math.max(0, (end == 0 ? System.currentTimeMillis() : end) - start);
    }

    /** Hits out of all swings, in percent. */
    public int accuracy() {
        int total = hits + misses;
        return total == 0 ? 0 : Math.round(100f * hits / total);
    }

    public int pct(int part) {
        return hits == 0 ? 0 : Math.round(100f * part / hits);
    }

    public double avgReach() {
        return hits == 0 ? 0 : reachTotal / hits;
    }
}
