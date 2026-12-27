package com.chat.upgrade.mixin.access;

import com.chat.upgrade.ui.layout.UiBounds;

/** Exposes the horizontal and vertical region available to command suggestions. */
public interface ChatCommandSuggestionAreaAccess {
    UiBounds chatupgrade$commandSuggestionArea();
}