package com.chat.upgrade.api.mc.text;

public enum McHoverAction {
    SHOW_TEXT,
    SHOW_ITEM,
    SHOW_ENTITY,
    UNKNOWN;

    public static McHoverAction fromName(String name) {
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
