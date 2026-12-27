package com.chat.upgrade.api.mc.util;

import net.minecraft.util.Mth;

public final class McMath {
    private McMath() {
    }

    public static int floor(double value) {
        return Mth.floor(value);
    }

    public static int floor(float value) {
        return Mth.floor(value);
    }

    public static int ceil(double value) {
        return Mth.ceil(value);
    }

    public static int ceil(float value) {
        return Mth.ceil(value);
    }

    public static int clamp(int value, int min, int max) {
        return Math.clamp(value, min, max);
    }

    public static float clamp(float value, float min, float max) {
        return Math.clamp(value, min, max);
    }

    public static double clamp(double value, double min, double max) {
        return Math.clamp(value, min, max);
    }
}
