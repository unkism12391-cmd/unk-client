package com.unkclient.combat;

import java.util.Locale;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;

/**
 * Tells queue fights from duels, for ranked Elo. A fight is a duel (no Elo) if, shortly before or
 * during it, you typed a duel command (/duel, /1v1, /challenge, /fight, or accepting one) or chat
 * mentioned a duel ("... sent you a duel request", "Duel accepted", ...). Anything else is a queue fight.
 */
public final class DuelWatch {
    private static final long WINDOW_MS = 3 * 60_000;
    private static final String[] COMMANDS = {"duel", "1v1", "challenge", "fight", "accept", "party duel", "pduel"};
    private static volatile long lastDuelSignal;

    private DuelWatch() {
    }

    public static void init() {
        ClientSendMessageEvents.COMMAND.register(command -> {
            String c = command.toLowerCase(Locale.ROOT).trim();
            for (String d : COMMANDS) {
                if (c.startsWith(d)) {
                    lastDuelSignal = System.currentTimeMillis();
                    return;
                }
            }
        });
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> check(message.getString()));
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, receivedAt) -> check(message.getString()));
    }

    private static void check(String text) {
        if (text.toLowerCase(Locale.ROOT).contains("duel")) {
            lastDuelSignal = System.currentTimeMillis();
        }
    }

    /** True if nothing duel-like happened from 3 minutes before the fight started until now. */
    public static boolean wasQueueFight(Fight f) {
        return lastDuelSignal < f.start - WINDOW_MS;
    }
}
