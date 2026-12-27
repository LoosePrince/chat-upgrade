package com.chat.upgrade.feature.chat.state;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.client.McClientConnection;
import com.chat.upgrade.api.mc.client.McClientPlayer;
import com.chat.upgrade.api.mc.client.McPlayerInfo;
import com.chat.upgrade.api.mc.text.McText;

/** Resolves private-message ownership once, before the message enters the state store. */
public final class ChatPrivateMessageResolver {
    private static final long PENDING_TTL_MS = 10_000L;
    private static final Deque<PendingOutgoing> PENDING_OUTGOING = new ArrayDeque<>();

    public record Resolution(
            UUID peerId,
            String peerPlayerId,
            ChatAuthor author,
            @Nullable McText body) {
        public Resolution {
            peerPlayerId = safe(peerPlayerId);
            if (peerId == null || author == null) {
                throw new IllegalArgumentException("private message resolution requires peer and author");
            }
        }
    }

    private ChatPrivateMessageResolver() {
    }

    public static synchronized void rememberOutgoing(UUID peerId, String message) {
        rememberOutgoing(peerId, playerName(peerId), message);
    }

    public static synchronized void rememberOutgoing(UUID peerId, String peerPlayerId, String message) {
        String body = safe(message);
        if (peerId == null || body.isBlank()) {
            return;
        }
        pruneExpired(System.currentTimeMillis());
        PENDING_OUTGOING.addFirst(new PendingOutgoing(
                peerId,
                safe(peerPlayerId),
                body,
                System.currentTimeMillis()));
        while (PENDING_OUTGOING.size() > 16) {
            PENDING_OUTGOING.removeLast();
        }
    }

    public static @Nullable Resolution resolve(@Nullable McText component, @Nullable ChatAuthor fallbackAuthor) {
        if (component == null) {
            return null;
        }
        Translation privateTranslation = findPrivateTranslation(component);
        if (privateTranslation != null) {
            UUID peerId = playerUuid(privateTranslation.peerIdentity());
            if (peerId != null) {
                boolean incoming = "commands.message.display.incoming".equals(privateTranslation.key());
                ChatAuthor author = incoming
                        ? playerAuthor(peerId, privateTranslation.peerIdentity(), component, fallbackAuthor)
                        : localAuthor(component, fallbackAuthor);
                return new Resolution(
                        peerId,
                        resolvedPlayerName(peerId, privateTranslation.peerIdentity()),
                        author,
                        privateTranslation.body());
            }
        }

        PendingOutgoing pending = consumePendingFor(component.getString());
        if (pending != null) {
            String peerPlayerId = pending.peerPlayerId().isBlank()
                    ? playerName(pending.peerId())
                    : pending.peerPlayerId();
            return new Resolution(
                    pending.peerId(),
                    peerPlayerId,
                    localAuthor(component, fallbackAuthor),
                    McText.literal(pending.message()).withStyle(component.getStyle()));
        }

        String text = component.getString();
        if (!looksPrivate(text)) {
            return null;
        }
        McPlayerInfo peer = uniqueMentionedPlayer(text);
        if (peer == null || peer.id() == null) {
            return null;
        }
        UUID peerId = peer.id();
        return new Resolution(
                peerId,
                peer.name(),
                playerAuthor(peerId, peer.name(), component, fallbackAuthor),
                null);
    }

    public static synchronized void clearSession() {
        PENDING_OUTGOING.clear();
    }

    private static @Nullable Translation findPrivateTranslation(McText component) {
        String key = component.translationKey();
        if (key != null) {
            List<Object> args = component.translationArgs();
            if (("commands.message.display.incoming".equals(key)
                    || "commands.message.display.outgoing".equals(key))
                    && !args.isEmpty()) {
                return new Translation(
                        key,
                        argumentText(args.get(0)),
                        args.size() > 1 ? argumentComponent(args.get(1)) : null);
            }
            for (Object argument : args) {
                if (argument instanceof McText child) {
                    Translation nested = findPrivateTranslation(child);
                    if (nested != null) {
                        return nested;
                    }
                }
            }
        }
        for (McText sibling : component.getSiblings()) {
            Translation nested = findPrivateTranslation(sibling);
            if (nested != null) {
                return nested;
            }
        }
        return null;
    }

    private static String argumentText(Object argument) {
        return argument instanceof McText component
                ? component.getString()
                : safe(String.valueOf(argument));
    }

    private static McText argumentComponent(Object argument) {
        return argument instanceof McText component
                ? component
                : McText.literal(String.valueOf(argument));
    }

    private static @Nullable PendingOutgoing consumePendingFor(String renderedText) {
        String normalized = safe(renderedText).toLowerCase(Locale.ROOT);
        if (normalized.isBlank()) {
            return null;
        }
        synchronized (ChatPrivateMessageResolver.class) {
            pruneExpired(System.currentTimeMillis());
            for (var iterator = PENDING_OUTGOING.iterator(); iterator.hasNext();) {
                PendingOutgoing pending = iterator.next();
                if (normalized.contains(pending.message().toLowerCase(Locale.ROOT))) {
                    iterator.remove();
                    return pending;
                }
            }
        }
        return null;
    }

    private static void pruneExpired(long nowMs) {
        PENDING_OUTGOING.removeIf(pending -> nowMs - pending.createdAtMs() > PENDING_TTL_MS);
    }

    public static @Nullable UUID playerUuid(String identity) {
        String normalized = safe(identity);
        try {
            return UUID.fromString(normalized);
        } catch (IllegalArgumentException ignored) {
        }
        McPlayerInfo player = playerInfo(normalized);
        return player == null ? null : player.id();
    }

    public static String playerName(@Nullable UUID playerId) {
        McPlayerInfo player = playerId == null ? null : playerInfo(playerId.toString());
        return player == null ? "" : safe(player.name());
    }

    private static String resolvedPlayerName(UUID playerId, String identity) {
        String onlineName = playerName(playerId);
        if (!onlineName.isBlank()) {
            return onlineName;
        }
        String candidate = safe(identity);
        try {
            UUID.fromString(candidate);
            return "";
        } catch (IllegalArgumentException ignored) {
            return candidate;
        }
    }

    private static ChatAuthor playerAuthor(
            UUID playerId,
            String identity,
            McText component,
            @Nullable ChatAuthor fallbackAuthor) {
        McPlayerInfo player = playerInfo(playerId.toString());
        if (player != null) {
            return ChatIdentityResolver.resolve(
                    new ChatAuthor(
                            playerId,
                            player.tabListDisplayName(),
                            player.name(),
                            null,
                            false),
                    component,
                    ChatMessageKind.PLAYER);
        }
        String name = safe(identity);
        ChatAuthor resolved = new ChatAuthor(
                playerId,
                McText.literal(name.isBlank() ? "?" : name),
                name,
                null,
                false);
        return fallbackAuthor != null && playerId.equals(fallbackAuthor.playerId())
                ? fallbackAuthor
                : resolved;
    }

    private static ChatAuthor localAuthor(McText component, @Nullable ChatAuthor fallbackAuthor) {
        McClient client = McClient.getInstance();
        McClientPlayer player = client == null ? null : client.player();
        if (player != null) {
            return ChatIdentityResolver.resolve(
                    new ChatAuthor(
                            player.uuid(),
                            player.displayName(),
                            player.scoreboardName(),
                            null,
                            true),
                    component,
                    ChatMessageKind.PLAYER);
        }
        return fallbackAuthor == null ? ChatAuthor.legacy("") : fallbackAuthor;
    }

    private static @Nullable McPlayerInfo playerInfo(String identity) {
        McClientConnection connection = connection();
        if (connection == null || identity == null || identity.isBlank()) {
            return null;
        }
        String normalized = identity.trim();
        for (McPlayerInfo player : connection.onlinePlayers()) {
            if (player == null || player.id() == null) {
                continue;
            }
            if (normalized.equalsIgnoreCase(player.name())
                    || normalized.equalsIgnoreCase(player.id().toString())) {
                return player;
            }
        }
        return null;
    }

    private static @Nullable McPlayerInfo uniqueMentionedPlayer(String renderedText) {
        McClientConnection connection = connection();
        McClient client = McClient.getInstance();
        if (connection == null || renderedText == null || renderedText.isBlank()) {
            return null;
        }
        String normalized = renderedText.toLowerCase(Locale.ROOT);
        McPlayerInfo match = null;
        for (McPlayerInfo player : connection.onlinePlayers()) {
            if (player == null || player.name() == null) {
                continue;
            }
            UUID playerId = player.id();
            if (client != null && client.player() != null && playerId.equals(client.player().uuid())) {
                continue;
            }
            String name = player.name();
            if (!normalized.contains(name.toLowerCase(Locale.ROOT))
                    && !normalized.contains(playerId.toString().toLowerCase(Locale.ROOT))) {
                continue;
            }
            if (match != null && !match.id().equals(playerId)) {
                return null;
            }
            match = player;
        }
        return match;
    }

    private static boolean looksPrivate(String value) {
        String text = safe(value).toLowerCase(Locale.ROOT);
        return text.contains("whisper")
                || text.contains("private message")
                || text.contains("私聊")
                || text.contains("悄悄地对")
                || text.contains("悄悄告诉")
                || text.contains(" -> ")
                || text.contains(" → ");
    }

    private static @Nullable McClientConnection connection() {
        McClient client = McClient.getInstance();
        return client == null ? null : client.connection();
    }

    private static String safe(@Nullable String value) {
        return value == null ? "" : value.trim();
    }

    private record Translation(String key, String peerIdentity, @Nullable McText body) {
    }

    private record PendingOutgoing(UUID peerId, String peerPlayerId, String message, long createdAtMs) {
    }
}
