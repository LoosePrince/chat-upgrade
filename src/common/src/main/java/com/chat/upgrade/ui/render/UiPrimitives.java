package com.chat.upgrade.ui.render;

import com.chat.upgrade.ui.layout.UiBounds;

import com.chat.upgrade.api.mc.render.McGraphics;

/** Shared geometry primitives. Textures and icon rendering are layered above this class. */
public final class UiPrimitives {
    private UiPrimitives() {
    }

    public static int withOpacity(int color, float opacity) {
        int sourceAlpha = color >>> 24;
        int alpha = Math.clamp(Math.round(sourceAlpha * Math.clamp(opacity, 0.0F, 1.0F)), 0, 255);
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    public static boolean visible(int color) {
        return (color >>> 24) != 0;
    }

    public static void paintBox(
            McGraphics graphics,
            UiBounds bounds,
            int radius,
            int borderWidth,
            int fillColor,
            int borderColor) {
        if (graphics == null || bounds == null || bounds.width() <= 0 || bounds.height() <= 0) {
            return;
        }
        int safeBorder = Math.clamp(borderWidth, 0, Math.min(bounds.width(), bounds.height()) / 2);
        if (visible(fillColor)) {
            fillRounded(graphics, bounds, radius, fillColor);
        }
        if (safeBorder > 0 && visible(borderColor)) {
            strokeRounded(graphics, bounds, radius, safeBorder, borderColor);
        }
    }

    public static void fillRounded(
            McGraphics graphics,
            UiBounds bounds,
            int radius,
            int color) {
        if (graphics == null || bounds == null || !visible(color) || bounds.width() <= 0 || bounds.height() <= 0) {
            return;
        }
        int safeRadius = Math.clamp(radius, 0, Math.min(bounds.width(), bounds.height()) / 2);
        if (safeRadius == 0) {
            graphics.fill(bounds.left(), bounds.top(), bounds.right(), bounds.bottom(), color);
            return;
        }
        if (UiTextureAtlas.paintRounded(graphics, bounds, safeRadius, color)) {
            return;
        }
        int left = bounds.left();
        int top = bounds.top();
        int right = bounds.right();
        int bottom = bounds.bottom();
        graphics.fill(left, top + safeRadius, right, bottom - safeRadius, color);
        for (int row = 0; row < safeRadius; row++) {
            int inset = cornerInset(safeRadius, row);
            graphics.fill(left + inset, top + row, right - inset, top + row + 1, color);
            graphics.fill(left + inset, bottom - 1 - row, right - inset, bottom - row, color);
        }
    }

    public static void withRoundedClip(
            McGraphics graphics,
            UiBounds bounds,
            int radius,
            Runnable draw) {
        if (graphics == null || bounds == null || draw == null || bounds.width() <= 0 || bounds.height() <= 0) {
            return;
        }
        graphics.enableScissor(bounds.left(), bounds.top(), bounds.right(), bounds.bottom());
        try {
            draw.run();
        } finally {
            graphics.disableScissor();
        }
    }

    public static void withBottomRoundedClip(
            McGraphics graphics,
            UiBounds bounds,
            int radius,
            Runnable draw) {
        if (graphics == null || bounds == null || draw == null || bounds.width() <= 0 || bounds.height() <= 0) {
            return;
        }
        graphics.enableScissor(bounds.left(), bounds.top(), bounds.right(), bounds.bottom());
        try {
            draw.run();
        } finally {
            graphics.disableScissor();
        }
    }

    public static boolean containsRounded(UiBounds bounds, int x, int y, int radius) {
        if (bounds == null || !bounds.contains(x, y)) {
            return false;
        }
        int safeRadius = Math.clamp(radius, 0, Math.min(bounds.width(), bounds.height()) / 2);
        if (safeRadius == 0) {
            return true;
        }
        int row = y - bounds.top();
        int edgeRow = Math.min(row, bounds.height() - 1 - row);
        int edgeInset = edgeRow >= safeRadius ? 0 : cornerInset(safeRadius, edgeRow);
        return x >= bounds.left() + edgeInset && x < bounds.right() - edgeInset;
    }

    public static boolean containsBottomRounded(UiBounds bounds, int x, int y, int radius) {
        if (bounds == null || !bounds.contains(x, y)) {
            return false;
        }
        int safeRadius = Math.clamp(radius, 0, Math.min(bounds.width(), bounds.height()) / 2);
        int edgeRow = bounds.bottom() - 1 - y;
        if (safeRadius == 0 || edgeRow >= safeRadius) {
            return true;
        }
        int edgeInset = cornerInset(safeRadius, edgeRow);
        return x >= bounds.left() + edgeInset && x < bounds.right() - edgeInset;
    }

    public static void strokeRounded(
            McGraphics graphics,
            UiBounds bounds,
            int radius,
            int width,
            int color) {
        if (graphics == null || bounds == null || !visible(color) || bounds.width() <= 0 || bounds.height() <= 0) {
            return;
        }
        int safeWidth = Math.clamp(width, 0, Math.min(bounds.width(), bounds.height()) / 2);
        if (safeWidth == 0) {
            return;
        }
        int safeRadius = Math.clamp(radius, 0, Math.min(bounds.width(), bounds.height()) / 2);
        if (safeRadius > 0
                && safeWidth <= 4
                && UiTextureAtlas.paintRoundedBorder(graphics, bounds, safeRadius, safeWidth, color)) {
            return;
        }
        int left = bounds.left();
        int top = bounds.top();
        int right = bounds.right();
        int bottom = bounds.bottom();
        if (safeRadius == 0) {
            graphics.fill(left, top, right, top + safeWidth, color);
            graphics.fill(left, bottom - safeWidth, right, bottom, color);
            graphics.fill(left, top + safeWidth, left + safeWidth, bottom - safeWidth, color);
            graphics.fill(right - safeWidth, top + safeWidth, right, bottom - safeWidth, color);
            return;
        }
        graphics.fill(left + safeRadius, top, right - safeRadius, top + safeWidth, color);
        graphics.fill(left + safeRadius, bottom - safeWidth, right - safeRadius, bottom, color);
        graphics.fill(left, top + safeRadius, left + safeWidth, bottom - safeRadius, color);
        graphics.fill(right - safeWidth, top + safeRadius, right, bottom - safeRadius, color);
        int innerHeight = bounds.height() - safeWidth * 2;
        int innerRadius = Math.max(0, safeRadius - safeWidth);
        for (int row = 0; row < safeRadius; row++) {
            int outerInset = cornerInset(safeRadius, row);
            int outerLeft = left + outerInset;
            int outerRight = right - outerInset;
            int innerRow = row - safeWidth;
            if (innerRow < 0 || innerRow >= innerHeight || bounds.width() <= safeWidth * 2) {
                graphics.fill(outerLeft, top + row, outerRight, top + row + 1, color);
            } else {
                int innerInset = roundedInset(innerHeight, innerRadius, innerRow);
                int innerLeft = left + safeWidth + innerInset;
                int innerRight = right - safeWidth - innerInset;
                graphics.fill(outerLeft, top + row, Math.min(outerRight, innerLeft), top + row + 1, color);
                graphics.fill(Math.max(outerLeft, innerRight), top + row, outerRight, top + row + 1, color);
            }
            int bottomRow = bounds.height() - 1 - row;
            int bottomOuterLeft = left + outerInset;
            int bottomOuterRight = right - outerInset;
            int bottomInnerRow = bottomRow - safeWidth;
            if (bottomInnerRow < 0 || bottomInnerRow >= innerHeight || bounds.width() <= safeWidth * 2) {
                graphics.fill(bottomOuterLeft, top + bottomRow, bottomOuterRight, top + bottomRow + 1, color);
            } else {
                int innerInset = roundedInset(innerHeight, innerRadius, bottomInnerRow);
                int innerLeft = left + safeWidth + innerInset;
                int innerRight = right - safeWidth - innerInset;
                graphics.fill(bottomOuterLeft, top + bottomRow, Math.min(bottomOuterRight, innerLeft), top + bottomRow + 1, color);
                graphics.fill(Math.max(bottomOuterLeft, innerRight), top + bottomRow, bottomOuterRight, top + bottomRow + 1, color);
            }
        }
    }

    private static void drawClippedBand(
            McGraphics graphics,
            int left,
            int top,
            int right,
            int bottom,
            Runnable draw) {
        if (right <= left || bottom <= top) {
            return;
        }
        graphics.enableScissor(left, top, right, bottom);
        try {
            draw.run();
        } finally {
            graphics.disableScissor();
        }
    }

    private static int roundedInset(int height, int radius, int row) {
        if (radius <= 0 || row >= radius && row < height - radius) {
            return 0;
        }
        int edgeRow = Math.min(row, height - 1 - row);
        return cornerInset(radius, edgeRow);
    }

    private static int cornerInset(int radius, int row) {
        double centerDistance = radius - row - 0.5D;
        double horizontal = Math.sqrt(Math.max(0.0D, radius * radius - centerDistance * centerDistance));
        return Math.max(0, radius - (int) Math.floor(horizontal));
    }
}