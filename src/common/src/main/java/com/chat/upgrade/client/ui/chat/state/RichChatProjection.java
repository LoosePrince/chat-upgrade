package com.chat.upgrade.client.ui.chat.state;

import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.client.media.model.RichAttachment;
import com.chat.upgrade.mc.McText;

public record RichChatProjection(
        RichChatMessage message,
        ChatProjectionMode mode,
        McText textProjection,
        @Nullable RichAttachment mediaAttachment) {
    public RichChatProjection {
        if (message == null) {
            throw new IllegalArgumentException("message must not be null");
        }
        mode = mode == null ? ChatProjectionMode.VANILLA_COMPAT : mode;
        textProjection = textProjection == null ? McText.empty() : textProjection;
    }

    public boolean hasMediaBlock() {
        return mediaAttachment != null && mediaAttachment.hasRenderableUrl();
    }
}
