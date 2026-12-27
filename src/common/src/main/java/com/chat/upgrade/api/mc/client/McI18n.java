package com.chat.upgrade.api.mc.client;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;

public final class McI18n {
    private McI18n() {
    }

    public static String get(String key) {
        return I18n.get(key);
    }

    public static String get(String key, Object... args) {
        return I18n.get(key, args);
    }

    public static boolean exists(String key) {
        return Language.getInstance().has(key);
    }
}
