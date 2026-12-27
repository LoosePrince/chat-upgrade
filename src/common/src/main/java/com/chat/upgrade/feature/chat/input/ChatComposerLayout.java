package com.chat.upgrade.feature.chat.input;

import com.chat.upgrade.feature.media.model.InlineResourceType;

import com.chat.upgrade.api.mc.text.McText;

public final class ChatComposerLayout {
    private ChatComposerLayout() {
    }

    public static McText typeName(InlineResourceType type) {
        return switch (type) {
            case IMAGE -> McText.translatable("chatupgrade.type.image");
            case AUDIO -> McText.translatable("chatupgrade.type.audio");
            case VIDEO -> McText.translatable("chatupgrade.type.video");
        };
    }

    public static String chipLabel(AttachmentDraft draft) {
        String status = switch (draft.status()) {
            case READY -> McText.translatable("chatupgrade.input.status.ready").getString();
            case UPLOADING -> McText.translatable("chatupgrade.input.status.uploading").getString();
            case UPLOADED -> McText.translatable("chatupgrade.input.status.uploaded").getString();
            case FAILED -> draft.failureMessage()
                    .orElseGet(() -> McText.translatable("chatupgrade.input.status.failed").getString());
        };
        return McText.translatable(
                "chatupgrade.input.chip",
                typeName(draft.type()),
                draft.displayName(),
                status).getString();
    }
}
