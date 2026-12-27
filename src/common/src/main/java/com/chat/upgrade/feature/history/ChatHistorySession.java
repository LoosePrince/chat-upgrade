package com.chat.upgrade.feature.history;

import com.chat.upgrade.api.mc.client.McClient;

/** Resolves the active client session to a stable local-history namespace. */
public final class ChatHistorySession {
    private ChatHistorySession() {
    }

    public static String resolve(McClient minecraft) {
        if (minecraft == null) {
            return "unknown";
        }
        String worldPath = minecraft.singleplayerWorldPath();
        if (worldPath != null) {
            return "singleplayer:" + worldPath;
        }
        String serverIp = minecraft.currentServerIp();
        if (serverIp != null && !serverIp.isBlank()) {
            return "multiplayer:" + serverIp.trim().toLowerCase(java.util.Locale.ROOT);
        }
        return "unknown";
    }
}