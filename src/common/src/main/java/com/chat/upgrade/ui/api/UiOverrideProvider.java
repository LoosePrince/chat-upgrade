package com.chat.upgrade.ui.api;

import java.util.List;

/** External mods can contribute override documents applied after regular documents. */
@FunctionalInterface
public interface UiOverrideProvider {
    List<UiDocument> overrides();
}
