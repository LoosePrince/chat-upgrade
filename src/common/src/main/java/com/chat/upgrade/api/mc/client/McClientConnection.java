package com.chat.upgrade.api.mc.client;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

public final class McClientConnection {
    private final ClientPacketListener mc;

    private McClientConnection(ClientPacketListener mc) {
        this.mc = mc;
    }

    public static McClientConnection of(ClientPacketListener connection) {
        return connection == null ? null : new McClientConnection(connection);
    }

    public ClientPacketListener unwrap() {
        return mc;
    }

    public List<McPlayerInfo> onlinePlayers() {
        List<McPlayerInfo> result = new ArrayList<>();
        for (PlayerInfo info : mc.getOnlinePlayers()) {
            if (info != null) {
                result.add(McPlayerInfo.of(info));
            }
        }
        return result;
    }

    public McPlayerInfo playerInfo(UUID playerId) {
        return McPlayerInfo.of(mc.getPlayerInfo(playerId));
    }

    public void sendChat(String message) {
        mc.sendChat(message);
    }
}
