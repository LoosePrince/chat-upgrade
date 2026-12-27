package com.chat.upgrade.ui.style;

/** Supplies a global stylesheet merged before every document stylesheet. */
@FunctionalInterface
public interface UiStylesheetProvider {
    UiStylesheet stylesheet();
}
