package com.chat.upgrade.ui.api;

import java.util.List;

/** External mods can contribute UI documents from code or their own resources. */
@FunctionalInterface
public interface UiDocumentProvider {
    List<UiDocument> documents();
}
