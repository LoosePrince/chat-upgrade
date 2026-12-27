package com.chat.upgrade.mixin.access;

import com.chat.upgrade.mixin.client.GuiMessageLineMixin;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.feature.media.model.InlineResourceType;
import com.chat.upgrade.feature.media.model.RichAttachment;
import com.chat.upgrade.feature.chat.InlineEmojiSlot;

/** Per-line rich attachment / continuation phantom (via {@link com.chat.upgrade.mixin.client.GuiMessageLineMixin}). */
public interface ImageAttachable {
    @Nullable RichAttachment chatupgrade$getAttachment();

    @Nullable String chatupgrade$getImageUrl();
    @Nullable String chatupgrade$getResourceName();

    boolean chatupgrade$isImageContinuation();
    boolean chatupgrade$isImagePhantomTop();

    InlineResourceType chatupgrade$getResourceType();

    List<InlineEmojiSlot> chatupgrade$getInlineEmojiSlots();
}
