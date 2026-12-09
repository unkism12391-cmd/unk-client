package com.unkclient.ui;

import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;

/** Joins the server a friend is playing on, leaving your current world first. */
public final class JoinServer {
    private JoinServer() {
    }

    /** True if you can join this address (a real server, and not the one you're already on). */
    public static boolean canJoin(String address) {
        if (address == null || address.isEmpty() || address.equals("Singleplayer") || !ServerAddress.isValid(address)) {
            return false;
        }
        var entry = MinecraftClient.getInstance().getCurrentServerEntry();
        return entry == null || !entry.address.toLowerCase(Locale.ROOT).equals(address.toLowerCase(Locale.ROOT));
    }

    public static void join(String address) {
        if (!canJoin(address)) {
            return;
        }
        MinecraftClient c = MinecraftClient.getInstance();
        MultiplayerScreen back = new MultiplayerScreen(new TitleScreen());
        if (c.world != null) {
            c.world.disconnect(Text.literal("Joining a friend"));
            c.disconnect(back, false);
        }
        ConnectScreen.connect(back, c, ServerAddress.parse(address), new ServerInfo(address, address, ServerInfo.ServerType.OTHER), false, null);
    }
}
