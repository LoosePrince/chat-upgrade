package com.chat.upgrade.ui.document;

import com.chat.upgrade.ui.style.UiSelector;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import com.chat.upgrade.ui.api.UiConfigException;
import com.chat.upgrade.ui.style.UiCssRule;
import com.chat.upgrade.ui.style.UiDeclaration;
import com.chat.upgrade.ui.style.UiStylesheet;

/** Parses the small CSS subset used by the declarative UI engine. */
public final class UiCssParser {
    private UiCssParser() {
    }

    public static UiStylesheet parse(String css, String source) {
        if (css == null || css.isBlank()) {
            return UiStylesheet.empty();
        }
        String text = stripComments(css);
        List<UiCssRule> rules = new ArrayList<>();
        Map<String, String> variables = new LinkedHashMap<>();
        int order = 0;
        int index = 0;
        int length = text.length();
        while (index < length) {
            index = skipWhitespace(text, index);
            if (index >= length) {
                break;
            }
            if (text.charAt(index) == '@') {
                index = skipAtRule(text, index);
                continue;
            }
            int open = findNext(text, index, '{');
            if (open < 0) {
                break;
            }
            String selectorText = text.substring(index, open).trim();
            int close = findMatchingBrace(text, open);
            if (close < 0) {
                throw new UiConfigException("unclosed CSS block in " + source + " near: " + selectorText);
            }
            String block = text.substring(open + 1, close);
            Map<String, UiDeclaration> declarations = parseDeclarations(block, source);
            for (String selectorPart : splitTopLevel(selectorText, ',')) {
                String trimmed = selectorPart.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                UiSelector selector = UiSelector.parse(trimmed);
                rules.add(new UiCssRule(selector, declarations, order++, source));
                if (isRootSelector(trimmed)) {
                    for (UiDeclaration declaration : declarations.values()) {
                        if (declaration.property().startsWith("--")) {
                            variables.put(declaration.property(), declaration.value());
                        }
                    }
                }
            }
            index = close + 1;
        }
        return new UiStylesheet(rules, variables);
    }

    public static Map<String, UiDeclaration> parseDeclarations(String block, String source) {
        Map<String, UiDeclaration> declarations = new LinkedHashMap<>();
        if (block == null || block.isBlank()) {
            return declarations;
        }
        for (String part : splitTopLevel(block, ';')) {
            String declaration = part.trim();
            if (declaration.isEmpty()) {
                continue;
            }
            int colon = findTopLevel(declaration, ':');
            if (colon <= 0) {
                continue;
            }
            String property = declaration.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String value = declaration.substring(colon + 1).trim();
            boolean important = false;
            String lower = value.toLowerCase(Locale.ROOT);
            int importantIndex = lower.lastIndexOf("!important");
            if (importantIndex >= 0 && lower.substring(importantIndex).trim().equals("!important")) {
                important = true;
                value = value.substring(0, importantIndex).trim();
            }
            if (property.isEmpty() || value.isEmpty()) {
                continue;
            }
            declarations.put(property, new UiDeclaration(property, value, important));
        }
        return declarations;
    }

    private static boolean isRootSelector(String selector) {
        String normalized = selector.replace(" ", "");
        return ":root".equals(normalized) || "*:root".equals(normalized);
    }

    private static String stripComments(String css) {
        StringBuilder out = new StringBuilder(css.length());
        int index = 0;
        int length = css.length();
        while (index < length) {
            char c = css.charAt(index);
            if (c == '/' && index + 1 < length && css.charAt(index + 1) == '*') {
                int end = css.indexOf("*/", index + 2);
                if (end < 0) {
                    break;
                }
                index = end + 2;
            } else {
                out.append(c);
                index++;
            }
        }
        return out.toString();
    }

    private static int skipWhitespace(String text, int index) {
        while (index < text.length() && Character.isWhitespace(text.charAt(index))) {
            index++;
        }
        return index;
    }

    private static int skipAtRule(String text, int index) {
        int length = text.length();
        while (index < length) {
            char c = text.charAt(index);
            if (c == ';') {
                return index + 1;
            }
            if (c == '{') {
                int close = findMatchingBrace(text, index);
                return close < 0 ? length : close + 1;
            }
            index++;
        }
        return length;
    }

    private static int findNext(String text, int from, char target) {
        for (int i = from; i < text.length(); i++) {
            if (text.charAt(i) == target) {
                return i;
            }
        }
        return -1;
    }

    private static int findMatchingBrace(String text, int open) {
        int depth = 0;
        for (int i = open; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static List<String> splitTopLevel(String text, char delimiter) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int parenDepth = 0;
        int bracketDepth = 0;
        char quote = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quote != 0) {
                current.append(c);
                if (c == quote && (i == 0 || text.charAt(i - 1) != '\\')) {
                    quote = 0;
                }
                continue;
            }
            if (c == '"' || c == '\'') {
                quote = c;
                current.append(c);
                continue;
            }
            if (c == '(') {
                parenDepth++;
            } else if (c == ')') {
                parenDepth = Math.max(0, parenDepth - 1);
            } else if (c == '[') {
                bracketDepth++;
            } else if (c == ']') {
                bracketDepth = Math.max(0, bracketDepth - 1);
            }
            if (c == delimiter && parenDepth == 0 && bracketDepth == 0) {
                parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        parts.add(current.toString());
        return parts;
    }

    private static int findTopLevel(String text, char target) {
        int parenDepth = 0;
        char quote = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quote != 0) {
                if (c == quote && (i == 0 || text.charAt(i - 1) != '\\')) {
                    quote = 0;
                }
                continue;
            }
            if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '(') {
                parenDepth++;
            } else if (c == ')') {
                parenDepth = Math.max(0, parenDepth - 1);
            } else if (c == target && parenDepth == 0) {
                return i;
            }
        }
        return -1;
    }
}
