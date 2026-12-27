package com.chat.upgrade.feature.chat.state;

import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.client.McClientConnection;
import com.chat.upgrade.api.mc.client.McClientPlayer;
import com.chat.upgrade.api.mc.client.McPlayerInfo;
import com.chat.upgrade.api.mc.client.McResourceId;
import com.chat.upgrade.api.mc.server.McTeam;
import com.chat.upgrade.api.mc.text.McText;

public final class ChatIdentityResolver {
    private ChatIdentityResolver() {
    }

    public static ChatAuthor resolve(
            @Nullable ChatAuthor supplied,
            @Nullable McText message,
            @Nullable ChatMessageKind kind) {
        ChatMessageKind safeKind = kind == null ? ChatMessageKind.SYSTEM : kind;
        if (!safeKind.playerAuthored()) {
            return supplied == null ? ChatAuthor.system() : supplied;
        }
        ChatAuthor candidate = supplied == null ? ChatAuthor.legacy("") : supplied;
        String inferredName = candidate.searchableName();
        if (inferredName.isBlank() || "?".equals(inferredName)) {
            inferredName = ChatLegacyMessageNormalizer.inferAuthorName(message);
            candidate = ChatAuthor.legacy(inferredName);
        }
        McClientPlayer player = candidate.playerId() == null
                ? findLoadedPlayerByName(inferredName)
                : findLoadedPlayerById(candidate.playerId());
        return player == null ? candidate : enrichVisualIdentity(player);
    }

    public static @Nullable McResourceId skinTexture(@Nullable ChatAuthor author) {
        if (author == null || author.playerId() == null) {
            return null;
        }
        McClient client = McClient.getInstance();
        if (client == null) {
            return null;
        }
        McClientConnection connection = client.connection();
        McPlayerInfo playerInfo = connection == null ? null : connection.playerInfo(author.playerId());
        if (playerInfo != null && playerInfo.skinTexture() != null) {
            return playerInfo.skinTexture();
        }
        McClientPlayer player = findLoadedPlayerById(author.playerId());
        return player == null ? null : player.skinTexture();
    }

    private static @Nullable McClientPlayer findLoadedPlayerById(java.util.UUID playerId) {
        McClient client = McClient.getInstance();
        if (client == null || client.level() == null) {
            return null;
        }
        for (McClientPlayer player : client.level().players()) {
            if (playerId.equals(player.uuid())) {
                return player;
            }
        }
        return null;
    }

    private static @Nullable McClientPlayer findLoadedPlayerByName(String playerName) {
        McClient client = McClient.getInstance();
        if (client == null || client.level() == null || playerName.isBlank()) {
            return null;
        }
        for (McClientPlayer player : client.level().players()) {
            if (playerName.equalsIgnoreCase(player.scoreboardName())
                    || playerName.equalsIgnoreCase(player.displayName().getString())) {
                return player;
            }
        }
        return null;
    }

    private static ChatAuthor enrichVisualIdentity(McClientPlayer player) {
        McText displayName = player.displayName();
        String fallbackName = player.scoreboardName();
        java.util.UUID playerId = player.uuid();
        McClient client = McClient.getInstance();
        boolean localPlayer = client != null
                && client.player() != null
                && playerId.equals(client.player().uuid());
        return new ChatAuthor(
                playerId,
                displayName,
                fallbackName,
                teamSnapshot(player.team()),
                localPlayer);
    }

    private static ChatTeamSnapshot teamSnapshot(@Nullable McTeam team) {
        if (team == null) {
            return new ChatTeamSnapshot("", "", "", ChatTeamSnapshot.NO_COLOR);
        }
        int color = team.colorRgb();
        return new ChatTeamSnapshot(
                team.name(),
                team.prefix().getString(),
                team.suffix().getString(),
                color < 0 ? ChatTeamSnapshot.NO_COLOR : color);
    }
}
