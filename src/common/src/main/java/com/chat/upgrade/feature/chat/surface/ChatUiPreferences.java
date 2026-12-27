package com.chat.upgrade.feature.chat.surface;

import com.chat.upgrade.bootstrap.ChatUpgradeConfig;

import com.chat.upgrade.api.mc.text.McText;

/** Immutable non-appearance UI preferences consumed while a chat screen is open. */
public record ChatUiPreferences(
        String inputPlaceholder,
        boolean screenMaskEnabled,
        boolean compactMediaCards,
        ChatUpgradeConfig.MentionNotificationMode mentionNotificationMode,
        boolean messagePassthroughEnabled,
        boolean messageGroupingEnabled,
        ChatUpgradeConfig.MessageGroupPosition messageGroupPosition,
        String privateMessageCommand) {
    public static ChatUiPreferences from(ChatUpgradeConfig config) {
        ChatUpgradeConfig source = config == null ? ChatUpgradeConfig.get() : config;
        String placeholder = source.chatInputPlaceholder == null ? "" : source.chatInputPlaceholder;
        ChatUpgradeConfig.MentionNotificationMode notificationMode = source.mentionNotificationMode == null
                ? ChatUpgradeConfig.MentionNotificationMode.SOUND
                : source.mentionNotificationMode;
        return new ChatUiPreferences(
                placeholder,
                source.usesChatScreenMask(),
                source.compactMediaCards,
                notificationMode,
                Boolean.TRUE.equals(source.messagePassthroughEnabled),
                Boolean.TRUE.equals(source.messageGroupingEnabled),
                source.messageGroupPosition == null
                        ? ChatUpgradeConfig.MessageGroupPosition.LEFT
                        : source.messageGroupPosition,
                source.privateMessageCommand == null
                        ? ChatUpgradeConfig.DEFAULT_PRIVATE_MESSAGE_COMMAND
                        : source.privateMessageCommand);
    }

    public McText resolvedInputPlaceholder() {
        return inputPlaceholder.isBlank()
                ? McText.translatable("chatupgrade.input.placeholder.default")
                : McText.literal(inputPlaceholder);
    }
}