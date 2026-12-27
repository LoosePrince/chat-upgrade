package com.chat.upgrade.mixin.access;

import com.chat.upgrade.mixin.client.GuiMessageLineMixin;

import net.minecraft.util.FormattedCharSequence;

/** {@link net.minecraft.client.multiplayer.chat.GuiMessage.Line} content (via {@link com.chat.upgrade.mixin.client.GuiMessageLineMixin}). */
public interface GuiMessageLineReadable {
    FormattedCharSequence chatupgrade$content();

    boolean chatupgrade$endOfEntry();
}
