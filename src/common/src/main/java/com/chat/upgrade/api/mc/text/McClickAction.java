package com.chat.upgrade.api.mc.text;

public enum McClickAction {
    OPEN_URL,
    OPEN_FILE,
    RUN_COMMAND,
    SUGGEST_COMMAND,
    SHOW_DIALOG,
    CHANGE_PAGE,
    COPY_TO_CLIPBOARD,
    CUSTOM,
    UNKNOWN;

    public static McClickAction fromName(String name) {
        if (name == null) {
            return UNKNOWN;
        }
        try {
            return valueOf(name);
        } catch (IllegalArgumentException ignored) {
            return UNKNOWN;
        }
    }
}
