package com.chat.upgrade.feature.chat.state;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.api.mc.text.McText;

public record ChatAuthor(
        @Nullable UUID playerId,
        McText displayName,
        String fallbackName,
        ChatTeamSnapshot team,
        boolean localPlayer) {
    public ChatAuthor {
        fallbackName = safe(fallbackName);
        displayName = displayName == null
                ? McText.literal(fallbackName.isBlank() ? "?" : fallbackName)
                : displayName;
        team = team == null ? new ChatTeamSnapshot("", "", "", ChatTeamSnapshot.NO_COLOR) : team;
    }

    public static ChatAuthor legacy(@Nullable String senderName) {
        String name = safe(senderName);
        return new ChatAuthor(null, McText.literal(name.isBlank() ? "?" : name), name,
                new ChatTeamSnapshot("", "", "", ChatTeamSnapshot.NO_COLOR), false);
    }

    public static ChatAuthor system() {
        return new ChatAuthor(null, McText.empty(), "",
                new ChatTeamSnapshot("", "", "", ChatTeamSnapshot.NO_COLOR), false);
    }

    public String searchableName() {
        String styled = displayName.getString();
        return styled.isBlank() ? fallbackName : styled;
    }

    public String visibleName() {
        String name = searchableName();
        if (!team.present()) {
            return name;
        }
        String prefix = team.prefix();
        String suffix = team.suffix();
        if (!prefix.isBlank() && name.startsWith(prefix)) {
            prefix = "";
        }
        if (!suffix.isBlank() && name.endsWith(suffix)) {
            suffix = "";
        }
        return prefix + name + suffix;
    }

    public String identityKey() {
        if (playerId != null) {
            return "player:" + playerId;
        }
        String name = searchableName();
        return name.isBlank() || "?".equals(name)
                ? ""
                : "name:" + name;
    }

    private static String safe(@Nullable String value) {
        return value == null ? "" : value.trim();
    }
}
