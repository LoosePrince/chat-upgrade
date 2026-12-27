package com.chat.upgrade.ui.layout;


public record UiLayoutBox(float x, float y, float width, float height) {
    public static final UiLayoutBox EMPTY = new UiLayoutBox(0.0F, 0.0F, 0.0F, 0.0F);

    public float right() {
        return x + width;
    }

    public float bottom() {
        return y + height;
    }

    public boolean contains(double pointX, double pointY) {
        return pointX >= x && pointX < right() && pointY >= y && pointY < bottom();
    }

    public boolean isEmpty() {
        return width <= 0.0F || height <= 0.0F;
    }

    public UiLayoutBox withPosition(float nextX, float nextY) {
        return new UiLayoutBox(nextX, nextY, width, height);
    }

    public UiLayoutBox withSize(float nextWidth, float nextHeight) {
        return new UiLayoutBox(x, y, nextWidth, nextHeight);
    }

    public UiBounds toBounds() {
        int left = Math.round(x);
        int top = Math.round(y);
        int right = Math.round(x + width);
        int bottom = Math.round(y + height);
        return new UiBounds(left, top, right, bottom);
    }
}
