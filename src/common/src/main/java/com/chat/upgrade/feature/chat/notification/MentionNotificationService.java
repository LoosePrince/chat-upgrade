package com.chat.upgrade.feature.chat.notification;

import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.bootstrap.ChatClientConfigRuntime;
import com.chat.upgrade.bootstrap.ChatUpgradeConfig;
import com.chat.upgrade.bootstrap.MinecraftGuiBridge;
import com.chat.upgrade.feature.chat.state.RichChatMessage;
import com.chat.upgrade.feature.chat.state.RichChatMessageStatus;

import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.client.McI18n;
import com.chat.upgrade.api.mc.util.McSound;
import com.chat.upgrade.api.mc.util.McUtil;

/** Detects local-player mentions and owns their short-lived presentation state. */
public final class MentionNotificationService {
    public static final long TITLE_DURATION_MS = 3_000L;
    public static final int PREVIEW_DURATION_TICKS = 100;
    public static final int MAX_PREVIEW_MESSAGES = 4;
    public static volatile @Nullable TitleNotification activeTitle;

    private MentionNotificationService() {
    }

    public static void onMessage(RichChatMessage message) {
        McClient minecraft = McClient.getInstance();
        if (!isMentionForLocalPlayer(minecraft, message)) {
            return;
        }
        String senderName = senderName(message);
        ChatUpgradeConfig.MentionNotificationMode mode = ChatClientConfigRuntime.uiPreferences()
                .mentionNotificationMode();
        switch (mode) {
            case NONE -> {
            }
            case SOUND -> playSound(minecraft);
            case TITLE -> activeTitle = new TitleNotification(senderName, McUtil.millis() + TITLE_DURATION_MS);
        }
    }

    public static void clear() {
        activeTitle = null;
    }

    private static boolean isMentionForLocalPlayer(McClient minecraft, RichChatMessage message) {
        if (minecraft == null || minecraft.player() == null || message == null
                || message.status() != RichChatMessageStatus.VISIBLE
                || !message.kind().playerAuthored()
                || message.authoredByLocalPlayer()) {
            return false;
        }
        String localName = minecraft.player().scoreboardName();
        String text = message.plainText().isBlank() ? message.component().getString() : message.plainText();
        return containsMention(text, localName);
    }

    private static boolean containsMention(String text, String playerName) {
        if (text == null || playerName == null || playerName.isBlank()) {
            return false;
        }
        String normalizedText = text.toLowerCase(Locale.ROOT);
        String token = "@" + playerName.toLowerCase(Locale.ROOT);
        int fromIndex = 0;
        while (fromIndex < normalizedText.length()) {
            int match = normalizedText.indexOf(token, fromIndex);
            if (match < 0) {
                return false;
            }
            int end = match + token.length();
            if (end == normalizedText.length() || !isPlayerIdCharacter(normalizedText.charAt(end))) {
                return true;
            }
            fromIndex = match + 1;
        }
        return false;
    }

    private static boolean isPlayerIdCharacter(char character) {
        return character == '_' || Character.isLetterOrDigit(character);
    }

    private static void playSound(McClient minecraft) {
        if (minecraft == null) {
            return;
        }
        minecraft.execute(() -> {
            if (minecraft.player() != null) {
                minecraft.player().playSound(McSound.bell(), 0.7F, 1.0F);
            }
        });
    }

    public static String senderName(RichChatMessage message) {
        String name = message == null ? "" : message.author().searchableName();
        return name.isBlank() || "?".equals(name) ? McI18n.get("chatupgrade.mention.unknown_player") : name;
    }

    public record TitleNotification(String senderName, long expiresAtMs) {
    }
}