package com.chat.upgrade.api.mc.util;

import net.minecraft.util.Util;

public final class McUtil {
    private McUtil() {
    }

    public static long millis() {
        return Util.getMillis();
    }

    public static String platform() {
        return Util.getPlatform().name();
    }

    public static void openUri(String uri) {
        //? if >=26.3 {
        com.mojang.blaze3d.Blaze3D.openUri(java.net.URI.create(uri));
        //? } else {
        /* Util.getPlatform().openUri(java.net.URI.create(uri)); */
        //? }
    }
}
