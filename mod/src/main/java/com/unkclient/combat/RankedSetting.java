package com.unkclient.combat;

import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Ranked on/off. When off, your UNK Client doesn't report your kills or deaths to UNK ELO, so
 * nothing you do counts (and since a kill needs both players' reports, your deaths don't count
 * for the other player either). Saved in config/unkclient/ranked.txt.
 */
public final class RankedSetting {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("unkclient/ranked.txt");
    private static Boolean on;

    private RankedSetting() {
    }

    public static boolean on() {
        if (on == null) {
            try {
                on = !Files.exists(FILE) || !Files.readString(FILE).trim().equals("off");
            } catch (Exception e) {
                on = true;
            }
        }
        return on;
    }

    /** Can't be switched in the middle of a fight (so it can't be used to dodge a loss). */
    public static boolean canChange() {
        return FightTracker.current() == null;
    }

    public static void set(boolean value) {
        if (!canChange()) {
            return;
        }
        on = value;
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, value ? "on" : "off");
        } catch (Exception ignored) {
            // keeps working this session
        }
    }
}
