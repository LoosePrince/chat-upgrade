package com.chat.upgrade.api.mc.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;

public final class McClientLevel {
    private final ClientLevel mc;

    private McClientLevel(ClientLevel mc) {
        this.mc = mc;
    }

    public static McClientLevel of(ClientLevel level) {
        return level == null ? null : new McClientLevel(level);
    }

    public ClientLevel unwrap() {
        return mc;
    }

    public List<McClientPlayer> players() {
        List<AbstractClientPlayer> players = mc.players();
        List<McClientPlayer> result = new ArrayList<>(players.size());
        for (AbstractClientPlayer player : players) {
            result.add(McClientPlayer.of(player));
        }
        return result;
    }
}
