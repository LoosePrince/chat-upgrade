package com.chat.upgrade.ui.style;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Parses CSS color syntax into Minecraft ARGB integers. */
public final class UiColorParser {
    private static final Map<String, Integer> NAMED = Map.ofEntries(
            Map.entry("transparent", 0x00000000),
            Map.entry("black", 0xFF000000),
            Map.entry("white", 0xFFFFFFFF),
            Map.entry("red", 0xFFFF0000),
            Map.entry("green", 0xFF008000),
            Map.entry("lime", 0xFF00FF00),
            Map.entry("blue", 0xFF0000FF),
            Map.entry("yellow", 0xFFFFFF00),
            Map.entry("cyan", 0xFF00FFFF),
            Map.entry("aqua", 0xFF00FFFF),
            Map.entry("magenta", 0xFFFF00FF),
            Map.entry("fuchsia", 0xFFFF00FF),
            Map.entry("gray", 0xFF808080),
            Map.entry("grey", 0xFF808080),
            Map.entry("silver", 0xFFC0C0C0),
            Map.entry("maroon", 0xFF800000),
            Map.entry("olive", 0xFF808000),
            Map.entry("purple", 0xFF800080),
            Map.entry("teal", 0xFF008080),
            Map.entry("navy", 0xFF000080),
            Map.entry("orange", 0xFFFFA500));

    private static final ConcurrentHashMap<String, Integer> CACHE = new ConcurrentHashMap<>();
    private static final int MAX_CACHE_ENTRIES = 4096;

    private UiColorParser() {
    }

    public static int parse(String value, int defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        String text = value.trim();
        if (text.isEmpty() || "none".equalsIgnoreCase(text)) {
            return defaultValue;
        }
        Integer cached = CACHE.get(text);
        if (cached != null) {
            return cached;
        }
        Integer parsed = parseValue(text);
        if (parsed == null) {
            return defaultValue;
        }
        if (CACHE.size() >= MAX_CACHE_ENTRIES) {
            CACHE.clear();
        }
        CACHE.put(text, parsed);
        return parsed;
    }

    private static Integer parseValue(String text) {
        char first = text.charAt(0);
        if (first == '#') {
            int parsed = parseHex(text.substring(1), Integer.MIN_VALUE);
            return parsed == Integer.MIN_VALUE ? null : parsed;
        }
        if ((first == 'r' || first == 'R') && text.length() >= 4
                && (text.regionMatches(true, 0, "rgb(", 0, 4)
                || (text.length() >= 5 && text.regionMatches(true, 0, "rgba(", 0, 5)))) {
            int parsed = parseRgb(text, Integer.MIN_VALUE);
            return parsed == Integer.MIN_VALUE ? null : parsed;
        }
        return NAMED.get(text.toLowerCase(Locale.ROOT));
    }

    private static int parseHex(String hex, int defaultValue) {
        try {
            if (hex.length() == 3) {
                int r = Integer.parseInt(hex.substring(0, 1), 16) * 17;
                int g = Integer.parseInt(hex.substring(1, 2), 16) * 17;
                int b = Integer.parseInt(hex.substring(2, 3), 16) * 17;
                return 0xFF000000 | (r << 16) | (g << 8) | b;
            }
            if (hex.length() == 4) {
                int r = Integer.parseInt(hex.substring(0, 1), 16) * 17;
                int g = Integer.parseInt(hex.substring(1, 2), 16) * 17;
                int b = Integer.parseInt(hex.substring(2, 3), 16) * 17;
                int a = Integer.parseInt(hex.substring(3, 4), 16) * 17;
                return (a << 24) | (r << 16) | (g << 8) | b;
            }
            if (hex.length() == 6) {
                return 0xFF000000 | Integer.parseInt(hex, 16);
            }
            if (hex.length() == 8) {
                int rgb = Integer.parseInt(hex.substring(0, 6), 16);
                int alpha = Integer.parseInt(hex.substring(6, 8), 16);
                return (alpha << 24) | rgb;
            }
        } catch (NumberFormatException ignored) {
        }
        return defaultValue;
    }

    private static int parseRgb(String text, int defaultValue) {
        int open = text.indexOf('(');
        int close = text.lastIndexOf(')');
        if (open < 0 || close <= open) {
            return defaultValue;
        }
        String[] parts = text.substring(open + 1, close).split(",");
        if (parts.length < 3) {
            return defaultValue;
        }
        try {
            int r = parseChannel(parts[0]);
            int g = parseChannel(parts[1]);
            int b = parseChannel(parts[2]);
            int a = parts.length >= 4 ? parseAlpha(parts[3]) : 255;
            return (a << 24) | (r << 16) | (g << 8) | b;
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    private static int parseChannel(String value) {
        String text = value.trim();
        if (text.endsWith("%")) {
            float percent = Float.parseFloat(text.substring(0, text.length() - 1).trim());
            return Math.clamp(Math.round(percent * 2.55F), 0, 255);
        }
        return Math.clamp(Math.round(Float.parseFloat(text)), 0, 255);
    }

    private static int parseAlpha(String value) {
        String text = value.trim();
        if (text.endsWith("%")) {
            float percent = Float.parseFloat(text.substring(0, text.length() - 1).trim());
            return Math.clamp(Math.round(percent * 2.55F), 0, 255);
        }
        float alpha = Float.parseFloat(text);
        if (alpha <= 1.0F) {
            return Math.clamp(Math.round(alpha * 255.0F), 0, 255);
        }
        return Math.clamp(Math.round(alpha), 0, 255);
    }

    public static int hsvToRgb(float hue, float saturation, float value) {
        float h = (hue - (float) Math.floor(hue)) * 6.0F;
        int sector = (int) Math.floor(h);
        float fraction = h - sector;
        float p = value * (1.0F - saturation);
        float q = value * (1.0F - fraction * saturation);
        float t = value * (1.0F - (1.0F - fraction) * saturation);
        float red;
        float green;
        float blue;
        switch (sector) {
            case 0 -> { red = value; green = t; blue = p; }
            case 1 -> { red = q; green = value; blue = p; }
            case 2 -> { red = p; green = value; blue = t; }
            case 3 -> { red = p; green = q; blue = value; }
            case 4 -> { red = t; green = p; blue = value; }
            default -> { red = value; green = p; blue = q; }
        }
        return (Math.round(red * 255.0F) << 16)
                | (Math.round(green * 255.0F) << 8)
                | Math.round(blue * 255.0F);
    }

    private static final char[] HEX = "0123456789ABCDEF".toCharArray();

    public static String toCss(int argb) {
        int alpha = (argb >>> 24) & 0xFF;
        int red = (argb >>> 16) & 0xFF;
        int green = (argb >>> 8) & 0xFF;
        int blue = argb & 0xFF;
        if (alpha == 255) {
            char[] out = new char[7];
            out[0] = '#';
            out[1] = HEX[(red >>> 4) & 0xF];
            out[2] = HEX[red & 0xF];
            out[3] = HEX[(green >>> 4) & 0xF];
            out[4] = HEX[green & 0xF];
            out[5] = HEX[(blue >>> 4) & 0xF];
            out[6] = HEX[blue & 0xF];
            return new String(out);
        }
        int thousandths = (alpha * 1000 + 127) / 255;
        StringBuilder out = new StringBuilder(24);
        out.append("rgba(").append(red).append(',').append(green).append(',').append(blue).append(',');
        out.append(thousandths / 1000).append('.');
        int fraction = thousandths % 1000;
        if (fraction < 100) {
            out.append('0');
        }
        if (fraction < 10) {
            out.append('0');
        }
        out.append(fraction).append(')');
        return out.toString();
    }
}
