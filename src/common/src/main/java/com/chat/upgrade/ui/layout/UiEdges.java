package com.chat.upgrade.ui.layout;

import java.util.ArrayList;
import java.util.List;

public record UiEdges(UiLength top, UiLength right, UiLength bottom, UiLength left) {
    public static final UiEdges ZERO = new UiEdges(UiLength.ZERO, UiLength.ZERO, UiLength.ZERO, UiLength.ZERO);

    public static UiEdges parse(String text, UiLength defaultValue) {
        if (text == null || text.isBlank()) {
            return new UiEdges(defaultValue, defaultValue, defaultValue, defaultValue);
        }
        List<UiLength> values = new ArrayList<>();
        for (String part : splitTopLevel(text.trim())) {
            values.add(UiLength.parse(part, defaultValue));
        }
        return switch (values.size()) {
            case 1 -> new UiEdges(values.get(0), values.get(0), values.get(0), values.get(0));
            case 2 -> new UiEdges(values.get(0), values.get(1), values.get(0), values.get(1));
            case 3 -> new UiEdges(values.get(0), values.get(1), values.get(2), values.get(1));
            default -> new UiEdges(
                    values.get(0),
                    values.get(1),
                    values.get(2),
                    values.size() > 3 ? values.get(3) : values.get(1));
        };
    }

    private static List<String> splitTopLevel(String text) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth = Math.max(0, depth - 1);
            }
            if (Character.isWhitespace(c) && depth == 0) {
                if (current.length() > 0) {
                    parts.add(current.toString());
                    current.setLength(0);
                }
            } else {
                current.append(c);
            }
        }
        if (current.length() > 0) {
            parts.add(current.toString());
        }
        return parts;
    }

    public float top(float parentHeight) {
        return top.resolve(parentHeight);
    }

    public float right(float parentWidth) {
        return right.resolve(parentWidth);
    }

    public float bottom(float parentHeight) {
        return bottom.resolve(parentHeight);
    }

    public float left(float parentWidth) {
        return left.resolve(parentWidth);
    }

    public float horizontal(float parentWidth) {
        return left(parentWidth) + right(parentWidth);
    }

    public float vertical(float parentHeight) {
        return top(parentHeight) + bottom(parentHeight);
    }
}
