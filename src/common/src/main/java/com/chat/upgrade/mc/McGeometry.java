package com.chat.upgrade.mc;

public final class McGeometry {
    private McGeometry() {
    }

    public static boolean pointInRect(float x, float y, float left, float top, float right, float bottom) {
        return x >= left && x < right && y >= top && y < bottom;
    }
}
