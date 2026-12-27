package com.chat.upgrade.feature.chat.state;

import com.chat.upgrade.feature.chat.UpgradeBracketCodec;

import java.util.List;

import com.chat.upgrade.bootstrap.ChatUpgradeConfig;
import com.chat.upgrade.feature.media.model.RichAttachment;
import com.chat.upgrade.api.mc.text.McText;

public final class RichChatProjectionService {
    private RichChatProjectionService() {
    }

    public static RichChatProjection project(RichChatMessage message) {
        ChatProjectionMode mode = ChatUpgradeConfig.get().chatInputMode == ChatUpgradeConfig.ChatInputMode.TAKEOVER
                ? ChatProjectionMode.OWNED
                : ChatProjectionMode.VANILLA_COMPAT;
        return new RichChatProjection(message, mode, textProjection(message), message.firstRenderableAttachment());
    }

    private static McText textProjection(RichChatMessage message) {
        if (message.source() != RichChatMessageSource.STRUCTURED_PACKET) {
            return message.originalComponent();
        }
        McText projected = McText.empty();
        if (message.replyTo() != null) {
            String author = message.replyTo().author().visibleName();
            projected.append(McText.literal("↪ " + author + ": " + message.replyTo().excerpt() + "\n"));
        }
        if (message.kind().playerAuthored()) {
            projected.append(McText.literal("<" + message.author().visibleName() + "> "));
        }
        projected.append(message.component());
        for (RichAttachment attachment : message.attachments()) {
            if (attachment == null || !attachment.hasRenderableUrl()) {
                continue;
            }
            if (!projected.getString().isBlank() && !Character.isWhitespace(projected.getString().charAt(projected.getString().length() - 1))) {
                projected.append(McText.literal(" "));
            }
            projected.append(com.chat.upgrade.feature.chat.UpgradeBracketCodec.buildPlaceholderComponent(
                    attachment.type(),
                    attachment.displayName(),
                    attachment.requireRenderableUrl()));
        }
        return projected;
    }

    public static RichChatMessage record(
            String messageId,
            String senderName,
            McText component,
            String fallbackText,
            List<RichAttachment> attachments,
            RichChatMessageSource source) {
        return RichChatIngress.record(
                messageId,
                senderName,
                component,
                fallbackText,
                attachments,
                source);
    }

    public static RichChatProjection recordAndProject(
            String messageId,
            String senderName,
            McText component,
            String fallbackText,
            List<RichAttachment> attachments,
            RichChatMessageSource source) {
        return project(record(messageId, senderName, component, fallbackText, attachments, source));
    }

    public static void clear() {
        RichChatIngress.clear();
    }
}
