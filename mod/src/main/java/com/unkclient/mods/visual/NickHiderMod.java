package com.unkclient.mods.visual;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;

/** Hides your name (and optionally everyone's) everywhere it's drawn: chat, tab list, nametags, scoreboard. */
public class NickHiderMod extends Mod {
    public static NickHiderMod INSTANCE;

    private final Option.Str nick = add(new Option.Str("nick", "Your Fake Name", "You", 32));
    private final Option.Bool others = add(new Option.Bool("others", "Hide Other Players Too", false));
    private final Option.Str othersName = add(new Option.Str("others_name", "Name for Others", "Player", 32));

    private String myName;
    private List<String> otherNames = List.of();
    private long refreshedAt;

    public NickHiderMod() {
        super("nick_hider", "Nick Hider", Category.VISUAL, "Replaces your name everywhere on your screen with a fake one, for recording or streaming. Can hide other players' names too.", false);
        INSTANCE = this;
    }

    private void refresh() {
        long now = System.currentTimeMillis();
        if (now - refreshedAt < 1000) {
            return;
        }
        refreshedAt = now;
        MinecraftClient client = MinecraftClient.getInstance();
        myName = client.getSession() == null ? null : client.getSession().getUsername();
        if (others.value && client.getNetworkHandler() != null) {
            List<String> names = new ArrayList<>();
            for (PlayerListEntry e : client.getNetworkHandler().getPlayerList()) {
                String n = e.getProfile().name();
                if (n != null && n.length() >= 3 && !n.equals(myName)) {
                    names.add(n);
                }
            }
            // Longest first, so "Steve123" is replaced before "Steve".
            names.sort((a, b) -> b.length() - a.length());
            otherNames = names;
        } else {
            otherNames = List.of();
        }
    }

    /** The text with names swapped. Called for every piece of text drawn, so it stays cheap. */
    public String apply(String text) {
        if (!enabled || text == null || text.isEmpty()) {
            return text;
        }
        refresh();
        String out = text;
        if (myName != null && !myName.isEmpty() && out.contains(myName)) {
            out = out.replace(myName, nick.value);
        }
        if (others.value) {
            for (String n : otherNames) {
                if (out.contains(n)) {
                    out = out.replace(n, othersName.value);
                }
            }
        }
        return out;
    }
}
