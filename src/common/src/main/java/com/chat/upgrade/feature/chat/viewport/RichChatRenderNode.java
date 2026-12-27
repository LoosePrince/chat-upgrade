package com.chat.upgrade.feature.chat.viewport;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.feature.media.model.RichAttachment;
import com.chat.upgrade.feature.chat.InlineEmojiSlot;

import com.chat.upgrade.api.mc.text.McText;
import com.chat.upgrade.api.mc.text.McFormattedText;

public record RichChatRenderNode(
        RichChatRenderNodeKind kind,
        String messageId,
        UiBounds bounds,
        int order,
        @Nullable McFormattedText text,
        @Nullable McText component,
        @Nullable RichAttachment attachment,
        List<InlineEmojiSlot> inlineEmojiSlots) {
    public RichChatRenderNode {
        if (kind == null) {
            throw new IllegalArgumentException("kind must not be null");
        }
        if (messageId == null) {
            throw new IllegalArgumentException("messageId must not be null");
        }
        if (bounds == null) {
            throw new IllegalArgumentException("bounds must not be null");
        }
        inlineEmojiSlots = List.copyOf(inlineEmojiSlots == null ? List.of() : inlineEmojiSlots);
    }

    public static RichChatRenderNode deleted(
            String messageId,
            UiBounds bounds,
            int order,
            McFormattedText text,
            McText component) {
        return new RichChatRenderNode(
                RichChatRenderNodeKind.DELETED,
                messageId,
                bounds,
                order,
                text,
                component,
                null,
                List.of());
    }

    public static RichChatRenderNode reply(
            String messageId,
            UiBounds bounds,
            int order,
            McFormattedText text,
            McText component) {
        return new RichChatRenderNode(
                RichChatRenderNodeKind.REPLY,
                messageId,
                bounds,
                order,
                text,
                component,
                null,
                List.of());
    }

    public static RichChatRenderNode text(
            String messageId,
            UiBounds bounds,
            int order,
            McFormattedText text,
            McText component) {
        return text(messageId, bounds, order, text, component, List.of());
    }

    public static RichChatRenderNode text(
            String messageId,
            UiBounds bounds,
            int order,
            McFormattedText text,
            McText component,
            List<InlineEmojiSlot> inlineEmojiSlots) {
        return new RichChatRenderNode(
                RichChatRenderNodeKind.TEXT,
                messageId,
                bounds,
                order,
                text,
                component,
                null,
                inlineEmojiSlots);
    }

    public static RichChatRenderNode system(
            String messageId,
            UiBounds bounds,
            int order,
            McFormattedText text,
            McText component) {
        return system(messageId, bounds, order, text, component, List.of());
    }

    public static RichChatRenderNode system(
            String messageId,
            UiBounds bounds,
            int order,
            McFormattedText text,
            McText component,
            List<InlineEmojiSlot> inlineEmojiSlots) {
        return new RichChatRenderNode(
                RichChatRenderNodeKind.SYSTEM,
                messageId,
                bounds,
                order,
                text,
                component,
                null,
                inlineEmojiSlots);
    }

    public static RichChatRenderNode attachment(
            RichChatRenderNodeKind kind,
            String messageId,
            UiBounds bounds,
            int order,
            RichAttachment attachment) {
        return new RichChatRenderNode(kind, messageId, bounds, order, null, null, attachment, List.of());
    }
}