package com.unkclient.combat;

import java.util.ArrayList;
import java.util.List;

/** Reads a fight and says what went well and what to work on, with a tip for each. */
public final class Coach {
    public record Report(List<String> good, List<String> better) {
    }

    private Coach() {
    }

    public static Report review(Fight f) {
        List<String> good = new ArrayList<>();
        List<String> better = new ArrayList<>();
        int acc = f.accuracy();
        int swings = f.hits + f.misses;

        if (swings >= 6) {
            if (acc >= 75) {
                good.add("Great aim: " + acc + "% of your swings hit.");
            } else if (acc < 55) {
                better.add("Only " + acc + "% of swings hit (" + f.misses + " misses). Track their hitbox and swing when your crosshair is on them, not before.");
            }
        }
        if (f.hits >= 5) {
            int full = f.pct(f.fullCooldownHits);
            if (full >= 80) {
                good.add("Well-timed hits: " + full + "% were fully charged.");
            } else if (full < 50) {
                better.add("Only " + full + "% of hits were fully charged. Wait for the cooldown (sword about 0.6s) for full damage. Ignore this on 1.8-style servers.");
            }
            int crit = f.pct(f.crits);
            if (crit >= 35) {
                good.add("Lots of crits: " + crit + "% of hits.");
            } else if (crit < 15) {
                better.add("Only " + crit + "% crits. Jump and hit while falling for 50% more damage.");
            }
            int sprint = f.pct(f.sprintHits);
            if (sprint >= 60) {
                good.add(sprint + "% of hits were while sprinting (good knockback).");
            } else if (sprint < 35) {
                better.add("Only " + sprint + "% of hits while sprinting. Sprint-reset (W-tap) between hits for more knockback.");
            }
            double reach = f.avgReach();
            if (reach >= 2.8) {
                good.add(String.format("Good spacing: you hit from %.1f blocks on average.", reach));
            } else if (reach < 2.2) {
                better.add(String.format("You hit from only %.1f blocks on average. Too close; keep distance so they can't reach you first.", reach));
            }
        }
        if (f.maxCombo >= 5) {
            good.add("Best combo: " + f.maxCombo + " hits in a row.");
        }
        if (f.theirMaxCombo >= 4) {
            better.add("They comboed you " + f.theirMaxCombo + " times in a row. Strafe sideways, jump-reset, or back off to break combos.");
        }
        if (f.damageTaken > 0 || f.damageDealt > 0) {
            float ratio = f.damageTaken <= 0 ? 9f : f.damageDealt / f.damageTaken;
            if (f.damageDealt > 0 && ratio >= 1.3f) {
                good.add(String.format("You won the trades: %.0f damage dealt vs %.0f taken.", f.damageDealt, f.damageTaken));
            } else if (f.damageDealt > 0 && ratio < 0.8f) {
                better.add(String.format("You lost the trades: %.0f dealt vs %.0f taken. Stop trading hits evenly; get first hit, then move.", f.damageDealt, f.damageTaken));
            }
        }
        if (f.firstHitMine) {
            good.add("You landed the first hit.");
        } else {
            better.add("They got the first hit. Approach at an angle and swing at the edge of your reach.");
        }
        if (f.damageDealt == 0 && f.hits > 0) {
            better.add("This server hides other players' health, so damage dealt couldn't be measured.");
        }
        if (good.isEmpty()) {
            good.add("Keep fighting; more data gives better tips.");
        }
        return new Report(good, better);
    }
}
