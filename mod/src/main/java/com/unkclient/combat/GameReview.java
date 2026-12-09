package com.unkclient.combat;

import java.util.ArrayList;
import java.util.List;

/**
 * A chess.com-style review of one fight. The fight is cut into exchanges (bursts of hits and
 * misses with a pause between them), each exchange gets a grade from Brilliant to Blunder, and
 * the whole fight gets an accuracy score and a rough rating.
 */
public final class GameReview {
    private static final long GAP_MS = 1200;

    public enum Grade {
        BRILLIANT("Brilliant", "!!", 0xFF26C2A3, 100),
        GREAT("Great", "!", 0xFF5C8BB0, 92),
        GOOD("Good", "+", 0xFF81B64C, 78),
        INACCURACY("Inaccuracy", "?!", 0xFFF7C631, 55),
        MISTAKE("Mistake", "?", 0xFFFFA459, 30),
        BLUNDER("Blunder", "??", 0xFFFA412D, 5);

        public final String label;
        public final String symbol;
        public final int color;
        final int score;

        Grade(String label, String symbol, int color, int score) {
            this.label = label;
            this.symbol = symbol;
            this.color = color;
            this.score = score;
        }
    }

    /** One burst of the fight. */
    public record Exchange(long start, long end, int hits, int crits, int misses, int taken, float damageTaken, Grade grade, String why) {
    }

    public record Review(List<Exchange> exchanges, int accuracy, int rating, int[] counts, List<String> fixes) {
    }

    private GameReview() {
    }

    public static Review review(Fight f) {
        List<Exchange> out = new ArrayList<>();
        List<Fight.Event> burst = new ArrayList<>();
        long last = -1;
        for (Fight.Event e : f.events) {
            if (!isAction(e.type)) {
                continue;
            }
            if (last >= 0 && e.t - last > GAP_MS && !burst.isEmpty()) {
                out.add(grade(burst));
                burst = new ArrayList<>();
            }
            burst.add(e);
            last = e.t;
        }
        if (!burst.isEmpty()) {
            out.add(grade(burst));
        }

        // Accuracy: the grades' scores, weighted by how much happened in each exchange.
        double sum = 0;
        double weight = 0;
        int[] counts = new int[Grade.values().length];
        for (Exchange x : out) {
            double w = Math.max(1, x.hits() + x.misses() + x.taken());
            sum += x.grade().score * w;
            weight += w;
            counts[x.grade().ordinal()]++;
        }
        int accuracy = weight == 0 ? 0 : (int) Math.round(sum / weight);
        if (f.result == Fight.Result.WIN) {
            accuracy = Math.min(100, accuracy + 3);
        }
        int rating = 400 + accuracy * 20;

        List<String> fixes = new ArrayList<>(Coach.review(f).better());
        if (fixes.size() > 3) {
            fixes = fixes.subList(0, 3);
        }
        return new Review(out, accuracy, rating, counts, fixes);
    }

    private static boolean isAction(String type) {
        return "hit".equals(type) || "crit".equals(type) || "miss".equals(type) || "taken".equals(type);
    }

    private static Exchange grade(List<Fight.Event> burst) {
        int hits = 0;
        int crits = 0;
        int misses = 0;
        int taken = 0;
        float dmg = 0;
        int longestTheirs = 0;
        int run = 0;
        for (Fight.Event e : burst) {
            switch (e.type) {
                case "hit" -> {
                    hits++;
                    run = 0;
                }
                case "crit" -> {
                    hits++;
                    crits++;
                    run = 0;
                }
                case "miss" -> misses++;
                case "taken" -> {
                    taken++;
                    dmg += e.value;
                    run++;
                    longestTheirs = Math.max(longestTheirs, run);
                }
                default -> {
                }
            }
        }
        Grade g;
        String why;
        if (longestTheirs >= 4 || (taken >= 4 && hits <= 1)) {
            g = Grade.BLUNDER;
            why = "They comboed you " + Math.max(longestTheirs, taken) + " hits in a row. Strafe, jump-reset or back off to break it.";
        } else if (taken >= 3 && taken > hits) {
            g = Grade.MISTAKE;
            why = "You lost this trade " + hits + "-" + taken + ". Don't stand and trade; get first hit, then move.";
        } else if (hits == 0 && misses >= 3) {
            g = Grade.INACCURACY;
            why = "Whiffed " + misses + " swings in a row. Swing when your crosshair is on them, not before.";
        } else if (taken > hits) {
            g = Grade.INACCURACY;
            why = "Slightly lost this exchange (" + hits + "-" + taken + ").";
        } else if (hits >= 4 && taken == 0 && crits >= 1) {
            g = Grade.BRILLIANT;
            why = hits + "-hit combo with " + crits + (crits == 1 ? " crit" : " crits") + " and nothing taken back.";
        } else if (hits >= 3 && taken == 0) {
            g = Grade.GREAT;
            why = "Clean " + hits + "-hit combo without getting hit.";
        } else if (misses > hits + 2) {
            g = Grade.INACCURACY;
            why = "Won it, but missed " + misses + " of " + (hits + misses) + " swings.";
        } else {
            g = Grade.GOOD;
            why = hits > taken ? "Won the trade " + hits + "-" + taken + "." : "Even trade (" + hits + "-" + taken + ").";
        }
        return new Exchange(burst.get(0).t, burst.get(burst.size() - 1).t, hits, crits, misses, taken, dmg, g, why);
    }

    /** Patterns across your recent fights, for the review's Trends line. */
    public static List<String> trends(List<Fight> fights) {
        List<String> out = new ArrayList<>();
        List<Fight> recent = fights.subList(0, Math.min(20, fights.size()));
        if (recent.size() < 3) {
            return out;
        }
        int wins = 0;
        int firstHitWins = 0;
        int firstHit = 0;
        int accWin = 0;
        int accLoss = 0;
        int nWin = 0;
        int nLoss = 0;
        int comboed = 0;
        for (Fight f : recent) {
            if (f.result == Fight.Result.WIN) {
                wins++;
                accWin += f.accuracy();
                nWin++;
            } else if (f.result == Fight.Result.LOSS) {
                accLoss += f.accuracy();
                nLoss++;
            }
            if (f.firstHitMine) {
                firstHit++;
                if (f.result == Fight.Result.WIN) {
                    firstHitWins++;
                }
            }
            if (f.theirMaxCombo >= 4) {
                comboed++;
            }
        }
        if (nWin > 0 && nLoss > 0 && accWin / nWin - accLoss / nLoss >= 10) {
            out.add("Your aim drops in fights you lose (" + accLoss / nLoss + "% vs " + accWin / nWin + "%). Stay calm when behind.");
        }
        if (firstHit > 0 && firstHitWins * 100 / firstHit >= 65) {
            out.add("You win " + firstHitWins * 100 / firstHit + "% of fights where you hit first. Focus on winning the opening.");
        }
        if (comboed * 100 / recent.size() >= 40) {
            out.add("You got comboed (4+) in " + comboed + " of your last " + recent.size() + " fights. Practice breaking combos.");
        }
        out.add("Last " + recent.size() + " fights: " + wins + " wins.");
        return out;
    }
}
