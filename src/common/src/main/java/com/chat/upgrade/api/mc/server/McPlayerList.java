package com.chat.upgrade.api.mc.server;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

public final class McPlayerList {
    private final PlayerList mc;

    private McPlayerList(PlayerList mc) {
        this.mc = mc;
    }

    public static McPlayerList of(PlayerList list) {
        return list == null ? null : new McPlayerList(list);
    }

    public PlayerList unwrap() {
        return mc;
    }

    public List<McServerPlayer> players() {
        List<ServerPlayer> players = mc.getPlayers();
        List<McServerPlayer> result = new ArrayList<>(players.size());
        for (ServerPlayer player : players) {
            result.add(McServerPlayer.of(player));
        }
        return result;
    }
}
