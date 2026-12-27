package com.chat.upgrade.api.mc.server;

import com.chat.upgrade.api.mc.text.McText;

import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;

public final class McServerPlayer {
    private final ServerPlayer mc;

    private McServerPlayer(ServerPlayer mc) {
        this.mc = mc;
    }

    public static McServerPlayer of(ServerPlayer player) {
        return player == null ? null : new McServerPlayer(player);
    }

    public ServerPlayer unwrap() {
        return mc;
    }

    public UUID uuid() {
        return mc.getUUID();
    }

    public String name() {
        return mc.getScoreboardName();
    }

    public McText displayName() {
        return McText.fromNullable(mc.getDisplayName());
    }

    public McTeam team() {
        return McTeam.of(mc.getTeam());
    }

    public McServer server() {
        return McServer.of(mc.level().getServer());
    }

    public void sendSystemMessage(McText text, boolean overlay) {
        if (text != null) {
            mc.sendSystemMessage(text.unwrap(), overlay);
        }
    }
}
