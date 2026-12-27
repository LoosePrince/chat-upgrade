package com.chat.upgrade.api.mc.render;

import net.minecraft.util.ARGB;

public final class McColor {
    private McColor() {
    }

    public static int white(float alpha) {
        return ARGB.white(alpha);
    }

    public static int color(int alpha, int rgb) {
        return ARGB.color(alpha, rgb);
    }

    public static int color(int alpha, int red, int green, int blue) {
        return ARGB.color(alpha, red, green, blue);
    }

    public static int alpha(int color) {
        return ARGB.alpha(color);
    }

    public static int red(int color) {
        return ARGB.red(color);
    }

    public static int green(int color) {
        return ARGB.green(color);
    }

    public static int blue(int color) {
        return ARGB.blue(color);
    }

    public static int multiplyAlpha(int color, float alpha) {
        return ARGB.multiplyAlpha(color, alpha);
    }
}
