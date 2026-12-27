package com.chat.upgrade.feature.chat.viewport;

import com.chat.upgrade.ui.layout.UiBounds;

public record RichChatMediaBox(RichChatRenderNodeKind kind, int width, int height) {
    public RichChatMediaBox {
        if (kind == null) {
            throw new IllegalArgumentException("kind must not be null");
        }
        width = Math.max(1, width);
        height = Math.max(1, height);
    }

    public UiBounds at(int left, int top) {
        return UiBounds.ofSize(left, top, width, height);
    }
}