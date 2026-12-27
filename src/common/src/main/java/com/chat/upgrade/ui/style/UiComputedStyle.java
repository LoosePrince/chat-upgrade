package com.chat.upgrade.ui.style;

import com.chat.upgrade.ui.layout.UiEdges;
import com.chat.upgrade.ui.layout.UiLength;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Resolved CSS declarations for one node. */
public final class UiComputedStyle {
    private final Map<String, String> rawValues;
    private final Map<String, String> valuesView;
    private final Map<String, String> overrides;
    private Map<String, String> mergedView;
    private Map<String, Integer> colorCache;
    private Map<String, Integer> backgroundCache;
    private Map<String, Integer> borderColorCache;
    private Map<String, Integer> intCache;
    private Map<String, Float> floatCache;
    private Map<String, Object> booleanCache;
    private Map<String, UiLength> lengthCache;
    private Map<String, UiEdges> edgesCache;
    private Map<String, Integer> borderRadiusCache;
    private Map<String, Integer> borderWidthCache;
    private Map<String, String> normalizedCache;
    private Integer borderRadiusValue;
    private Integer borderWidthValue;
    private Integer borderColorValue;
    private Integer backgroundColorValue;
    private Integer colorValue;
    private Float opacityValue;
    private UiEdges paddingEdges;
    private UiEdges marginEdges;
    private String displayValue;
    private String flexDirectionValue;
    private String alignItemsValue;
    private String justifyContentValue;
    private String positionValue;
    private String textAlignValue;
    private String verticalAlignValue;
    private String overflowValue;
    private String flexWrapValue;
    private UiLength widthValue;
    private UiLength heightValue;
    private UiLength leftValue;
    private UiLength topValue;
    private UiLength rightValue;
    private UiLength bottomValue;
    private UiLength gapValue;
    private UiLength minWidthValue;
    private UiLength minHeightValue;
    private UiLength maxWidthValue;
    private UiLength maxHeightValue;
    private UiComputedStyle base;
    private static final UiLength ABSENT = new UiLength(Float.NaN, UiLength.Unit.PX);
    private static final Integer ABSENT_COLOR = Integer.valueOf(Integer.MIN_VALUE);
    private static final Integer ABSENT_INT = Integer.valueOf(Integer.MIN_VALUE);
    private static final Object ABSENT_BOOLEAN = new Object();

    public UiComputedStyle(Map<String, String> values) {
        this(values, true);
    }

    UiComputedStyle(Map<String, String> values, boolean copy) {
        Map<String, String> source = values == null ? Map.of() : values;
        this.rawValues = copy ? new LinkedHashMap<>(source) : source;
        this.valuesView = Collections.unmodifiableMap(this.rawValues);
        this.overrides = null;
    }

    private UiComputedStyle(Map<String, String> rawValues, Map<String, String> overrides) {
        this.rawValues = rawValues;
        this.valuesView = Collections.unmodifiableMap(rawValues);
        this.overrides = overrides;
    }

    private String lookup(String property) {
        if (overrides != null) {
            String value = overrides.get(property);
            if (value != null) {
                return value;
            }
        }
        return rawValues.get(property);
    }

    public Map<String, String> values() {
        if (overrides == null) {
            return valuesView;
        }
        if (mergedView == null) {
            Map<String, String> merged = new LinkedHashMap<>(rawValues);
            merged.putAll(overrides);
            mergedView = Collections.unmodifiableMap(merged);
        }
        return mergedView;
    }

    public UiComputedStyle with(String property, String value) {
        UiComputedStyle next;
        if (value == null) {
            Map<String, String> merged = new LinkedHashMap<>(rawValues);
            if (overrides != null) {
                merged.putAll(overrides);
            }
            merged.remove(property);
            next = new UiComputedStyle(merged, false);
        } else {
            Map<String, String> nextOverrides = overrides == null
                    ? new LinkedHashMap<>(2)
                    : new LinkedHashMap<>(overrides);
            nextOverrides.put(property, value);
            next = new UiComputedStyle(rawValues, nextOverrides);
            next.base = this.base != null ? this.base : this;
        }
        next.copyScalarCachesFrom(this);
        next.invalidateScalar(property);
        return next;
    }

    private boolean overridden(String property) {
        return overrides != null && overrides.containsKey(property);
    }

    private boolean overriddenAny(String first, String second) {
        return overrides != null && (overrides.containsKey(first) || overrides.containsKey(second));
    }

    private boolean overriddenEdges(String property) {
        return overrides != null && (overrides.containsKey(property)
                || overrides.containsKey(property + "-top")
                || overrides.containsKey(property + "-right")
                || overrides.containsKey(property + "-bottom")
                || overrides.containsKey(property + "-left"));
    }

    private void copyScalarCachesFrom(UiComputedStyle source) {
        borderRadiusValue = source.borderRadiusValue;
        borderWidthValue = source.borderWidthValue;
        borderColorValue = source.borderColorValue;
        backgroundColorValue = source.backgroundColorValue;
        colorValue = source.colorValue;
        opacityValue = source.opacityValue;
        paddingEdges = source.paddingEdges;
        marginEdges = source.marginEdges;
        displayValue = source.displayValue;
        flexDirectionValue = source.flexDirectionValue;
        alignItemsValue = source.alignItemsValue;
        justifyContentValue = source.justifyContentValue;
        positionValue = source.positionValue;
        textAlignValue = source.textAlignValue;
        verticalAlignValue = source.verticalAlignValue;
        overflowValue = source.overflowValue;
        flexWrapValue = source.flexWrapValue;
        widthValue = source.widthValue;
        heightValue = source.heightValue;
        leftValue = source.leftValue;
        topValue = source.topValue;
        rightValue = source.rightValue;
        bottomValue = source.bottomValue;
        gapValue = source.gapValue;
        minWidthValue = source.minWidthValue;
        minHeightValue = source.minHeightValue;
        maxWidthValue = source.maxWidthValue;
        maxHeightValue = source.maxHeightValue;
    }

    private void invalidateScalar(String property) {
        switch (property) {
            case "border-radius" -> borderRadiusValue = null;
            case "border-width" -> borderWidthValue = null;
            case "border-color" -> borderColorValue = null;
            case "border" -> {
                borderWidthValue = null;
                borderColorValue = null;
            }
            case "background-color", "background" -> backgroundColorValue = null;
            case "color" -> colorValue = null;
            case "opacity" -> opacityValue = null;
            case "padding" -> paddingEdges = null;
            case "margin" -> marginEdges = null;
            case "display" -> displayValue = null;
            case "flex-direction" -> flexDirectionValue = null;
            case "align-items" -> alignItemsValue = null;
            case "justify-content" -> justifyContentValue = null;
            case "position" -> positionValue = null;
            case "text-align" -> textAlignValue = null;
            case "vertical-align" -> verticalAlignValue = null;
            case "overflow" -> overflowValue = null;
            case "flex-wrap" -> flexWrapValue = null;
            case "width" -> widthValue = null;
            case "height" -> heightValue = null;
            case "left" -> leftValue = null;
            case "top" -> topValue = null;
            case "right" -> rightValue = null;
            case "bottom" -> bottomValue = null;
            case "gap" -> gapValue = null;
            case "min-width" -> minWidthValue = null;
            case "min-height" -> minHeightValue = null;
            case "max-width" -> maxWidthValue = null;
            case "max-height" -> maxHeightValue = null;
            default -> {
            }
        }
    }

    public String get(String property) {
        return lookup(property);
    }

    public String get(String property, String defaultValue) {
        String value = lookup(property);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    public boolean has(String property) {
        return lookup(property) != null;
    }

    public int getInt(String property, int defaultValue) {
        if (base != null && !overridden(property)) {
            return base.getInt(property, defaultValue);
        }
        if (intCache != null) {
            Integer cached = intCache.get(property);
            if (cached != null) {
                return cached == ABSENT_INT ? defaultValue : cached;
            }
        }
        String value = lookup(property);
        if (value == null || value.isBlank()) {
            if (intCache == null) {
                intCache = new HashMap<>();
            }
            intCache.put(property, ABSENT_INT);
            return defaultValue;
        }
        int parsed;
        try {
            parsed = Math.round(Float.parseFloat(value.trim().replace("px", "")));
        } catch (NumberFormatException ignored) {
            parsed = defaultValue;
        }
        if (intCache == null) {
            intCache = new HashMap<>();
        }
        intCache.put(property, parsed);
        return parsed;
    }

    public float getFloat(String property, float defaultValue) {
        if (base != null && !overridden(property)) {
            return base.getFloat(property, defaultValue);
        }
        if (floatCache != null) {
            Float cached = floatCache.get(property);
            if (cached != null) {
                return cached.isNaN() ? defaultValue : cached;
            }
        }
        String value = lookup(property);
        if (value == null || value.isBlank()) {
            if (floatCache == null) {
                floatCache = new HashMap<>();
            }
            floatCache.put(property, Float.NaN);
            return defaultValue;
        }
        float parsed;
        try {
            parsed = Float.parseFloat(value.trim());
        } catch (NumberFormatException ignored) {
            parsed = defaultValue;
        }
        if (floatCache == null) {
            floatCache = new HashMap<>();
        }
        floatCache.put(property, parsed);
        return parsed;
    }

    public boolean getBoolean(String property, boolean defaultValue) {
        if (base != null && !overridden(property)) {
            return base.getBoolean(property, defaultValue);
        }
        if (booleanCache != null) {
            Object cached = booleanCache.get(property);
            if (cached != null) {
                return cached == ABSENT_BOOLEAN ? defaultValue : (Boolean) cached;
            }
        }
        String value = lookup(property);
        if (value == null || value.isBlank()) {
            if (booleanCache == null) {
                booleanCache = new HashMap<>();
            }
            booleanCache.put(property, ABSENT_BOOLEAN);
            return defaultValue;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        boolean parsed = switch (normalized) {
            case "true", "1", "yes", "on" -> true;
            case "false", "0", "no", "off" -> false;
            default -> defaultValue;
        };
        if (booleanCache == null) {
            booleanCache = new HashMap<>();
        }
        booleanCache.put(property, parsed);
        return parsed;
    }

    public int getColor(String property, int defaultValue) {
        if ("color".equals(property) && colorValue != null) {
            return colorValue == ABSENT_COLOR ? defaultValue : colorValue;
        }
        if (base != null && !overridden(property)) {
            return base.getColor(property, defaultValue);
        }
        if (colorCache != null) {
            Integer cached = colorCache.get(property);
            if (cached != null) {
                return cached == ABSENT_COLOR ? defaultValue : cached;
            }
        }
        String value = lookup(property);
        if (value == null || value.isBlank()) {
            if (colorCache == null) {
                colorCache = new HashMap<>();
            }
            colorCache.put(property, ABSENT_COLOR);
            if ("color".equals(property)) {
                colorValue = ABSENT_COLOR;
            }
            return defaultValue;
        }
        int parsed = UiColorParser.parse(value, defaultValue);
        if (colorCache == null) {
            colorCache = new HashMap<>();
        }
        colorCache.put(property, parsed);
        if ("color".equals(property)) {
            colorValue = parsed;
        }
        return parsed;
    }

    public UiLength getLength(String property, UiLength defaultValue) {
        UiLength fast = switch (property) {
            case "width" -> widthValue;
            case "height" -> heightValue;
            case "left" -> leftValue;
            case "top" -> topValue;
            case "right" -> rightValue;
            case "bottom" -> bottomValue;
            case "gap" -> gapValue;
            case "min-width" -> minWidthValue;
            case "min-height" -> minHeightValue;
            case "max-width" -> maxWidthValue;
            case "max-height" -> maxHeightValue;
            default -> null;
        };
        if (fast != null) {
            return fast == ABSENT ? defaultValue : fast;
        }
        return resolveLength(property, defaultValue);
    }

    public UiLength getWidth() {
        UiLength value = widthValue;
        if (value == null) {
            value = resolveLength("width", UiLength.AUTO);
        }
        return value == ABSENT ? UiLength.AUTO : value;
    }

    public UiLength getHeight() {
        UiLength value = heightValue;
        if (value == null) {
            value = resolveLength("height", UiLength.AUTO);
        }
        return value == ABSENT ? UiLength.AUTO : value;
    }

    public UiLength getLeft() {
        UiLength value = leftValue;
        if (value == null) {
            value = resolveLength("left", UiLength.AUTO);
        }
        return value == ABSENT ? UiLength.AUTO : value;
    }

    public UiLength getTop() {
        UiLength value = topValue;
        if (value == null) {
            value = resolveLength("top", UiLength.AUTO);
        }
        return value == ABSENT ? UiLength.AUTO : value;
    }

    public UiLength getRight() {
        UiLength value = rightValue;
        if (value == null) {
            value = resolveLength("right", UiLength.AUTO);
        }
        return value == ABSENT ? UiLength.AUTO : value;
    }

    public UiLength getBottom() {
        UiLength value = bottomValue;
        if (value == null) {
            value = resolveLength("bottom", UiLength.AUTO);
        }
        return value == ABSENT ? UiLength.AUTO : value;
    }

    public UiLength getGap() {
        UiLength value = gapValue;
        if (value == null) {
            value = resolveLength("gap", UiLength.ZERO);
        }
        return value == ABSENT ? UiLength.ZERO : value;
    }

    public UiLength getMinWidth() {
        UiLength value = minWidthValue;
        if (value == null) {
            value = resolveLength("min-width", UiLength.AUTO);
        }
        return value == ABSENT ? UiLength.AUTO : value;
    }

    public UiLength getMinHeight() {
        UiLength value = minHeightValue;
        if (value == null) {
            value = resolveLength("min-height", UiLength.AUTO);
        }
        return value == ABSENT ? UiLength.AUTO : value;
    }

    public UiLength getMaxWidth() {
        UiLength value = maxWidthValue;
        if (value == null) {
            value = resolveLength("max-width", UiLength.AUTO);
        }
        return value == ABSENT ? UiLength.AUTO : value;
    }

    public UiLength getMaxHeight() {
        UiLength value = maxHeightValue;
        if (value == null) {
            value = resolveLength("max-height", UiLength.AUTO);
        }
        return value == ABSENT ? UiLength.AUTO : value;
    }

    private UiLength resolveLength(String property, UiLength defaultValue) {
        if (base != null && !overridden(property)) {
            UiLength value = base.getLength(property, defaultValue);
            UiLength baseField = base.lengthField(property);
            if (baseField != null) {
                storeLength(property, baseField);
            }
            return value;
        }
        String value = lookup(property);
        if (value == null || value.isBlank()) {
            storeLength(property, ABSENT);
            return defaultValue;
        }
        UiLength parsed = UiLength.parse(value, defaultValue);
        storeLength(property, parsed);
        return parsed;
    }

    private void storeLength(String property, UiLength value) {
        switch (property) {
            case "width" -> widthValue = value;
            case "height" -> heightValue = value;
            case "left" -> leftValue = value;
            case "top" -> topValue = value;
            case "right" -> rightValue = value;
            case "bottom" -> bottomValue = value;
            case "gap" -> gapValue = value;
            case "min-width" -> minWidthValue = value;
            case "min-height" -> minHeightValue = value;
            case "max-width" -> maxWidthValue = value;
            case "max-height" -> maxHeightValue = value;
            default -> {
            }
        }
    }

    private UiLength lengthField(String property) {
        return switch (property) {
            case "width" -> widthValue;
            case "height" -> heightValue;
            case "left" -> leftValue;
            case "top" -> topValue;
            case "right" -> rightValue;
            case "bottom" -> bottomValue;
            case "gap" -> gapValue;
            case "min-width" -> minWidthValue;
            case "min-height" -> minHeightValue;
            case "max-width" -> maxWidthValue;
            case "max-height" -> maxHeightValue;
            default -> null;
        };
    }

    public UiEdges getEdges(String property) {
        if ("padding".equals(property) && paddingEdges != null) {
            return paddingEdges;
        }
        if ("margin".equals(property) && marginEdges != null) {
            return marginEdges;
        }
        if (base != null && !overriddenEdges(property)) {
            UiEdges value = base.getEdges(property);
            if ("padding".equals(property)) {
                paddingEdges = base.paddingEdges;
            } else if ("margin".equals(property)) {
                marginEdges = base.marginEdges;
            }
            return value;
        }
        if (edgesCache == null) {
            edgesCache = new HashMap<>();
        }
        UiEdges cached = edgesCache.get(property);
        if (cached != null) {
            return cached;
        }
        UiEdges base = UiEdges.parse(lookup(property), UiLength.ZERO);
        UiEdges parsed = new UiEdges(
                UiLength.parse(lookup(property + "-top"), base.top()),
                UiLength.parse(lookup(property + "-right"), base.right()),
                UiLength.parse(lookup(property + "-bottom"), base.bottom()),
                UiLength.parse(lookup(property + "-left"), base.left()));
        edgesCache.put(property, parsed);
        if ("padding".equals(property)) {
            paddingEdges = parsed;
        } else if ("margin".equals(property)) {
            marginEdges = parsed;
        }
        return parsed;
    }

    public int getBorderRadius(int defaultValue) {
        if (borderRadiusValue != null) {
            return borderRadiusValue < 0 ? defaultValue : borderRadiusValue;
        }
        if (base != null && !overridden("border-radius")) {
            int value = base.getBorderRadius(defaultValue);
            borderRadiusValue = base.borderRadiusValue;
            return value;
        }
        String value = lookup("border-radius");
        if (value == null || value.isBlank()) {
            borderRadiusValue = -1;
            return defaultValue;
        }
        String first = firstTopLevelToken(value);
        UiLength length = UiLength.parse(first, UiLength.ZERO);
        int parsed = Math.max(0, Math.round(length.resolve(0.0F)));
        borderRadiusValue = parsed;
        return parsed;
    }

    public int getBorderWidth(int defaultValue) {
        if (borderWidthValue != null) {
            return borderWidthValue < 0 ? defaultValue : borderWidthValue;
        }
        if (base != null && !overriddenAny("border-width", "border")) {
            int value = base.getBorderWidth(defaultValue);
            borderWidthValue = base.borderWidthValue;
            return value;
        }
        String value = lookup("border-width");
        if (value == null || value.isBlank()) {
            value = lookup("border");
        }
        if (value == null || value.isBlank()) {
            borderWidthValue = -1;
            return defaultValue;
        }
        String first = firstTopLevelToken(value);
        UiLength length = UiLength.parse(first, UiLength.ZERO);
        int parsed = Math.max(0, Math.round(length.resolve(0.0F)));
        borderWidthValue = parsed;
        return parsed;
    }

    public int getBorderColor(int defaultValue) {
        if (borderColorValue != null) {
            return borderColorValue == ABSENT_COLOR ? defaultValue : borderColorValue;
        }
        if (base != null && !overriddenAny("border-color", "border")) {
            int value = base.getBorderColor(defaultValue);
            borderColorValue = base.borderColorValue;
            return value;
        }
        String value = lookup("border-color");
        if (value == null || value.isBlank()) {
            value = lookup("border");
        }
        if (value == null || value.isBlank()) {
            borderColorValue = ABSENT_COLOR;
            return defaultValue;
        }
        int parsed = UiColorParser.parse(value.trim(), Integer.MIN_VALUE);
        if (parsed == Integer.MIN_VALUE) {
            java.util.List<String> parts = topLevelTokens(value);
            parsed = defaultValue;
            for (int i = parts.size() - 1; i >= 0; i--) {
                int candidate = UiColorParser.parse(parts.get(i), Integer.MIN_VALUE);
                if (candidate != Integer.MIN_VALUE) {
                    parsed = candidate;
                    break;
                }
            }
        }
        borderColorValue = parsed;
        return parsed;
    }

    private static String firstTopLevelToken(String value) {
        java.util.List<String> tokens = topLevelTokens(value);
        return tokens.isEmpty() ? "" : tokens.get(0);
    }

    private static java.util.List<String> topLevelTokens(String value) {
        java.util.List<String> tokens = new java.util.ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth = Math.max(0, depth - 1);
            }
            if (Character.isWhitespace(c) && depth == 0) {
                if (current.length() > 0) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
            } else {
                current.append(c);
            }
        }
        if (current.length() > 0) {
            tokens.add(current.toString());
        }
        return tokens;
    }

    public int getBackgroundColor(int defaultValue) {
        if (backgroundColorValue != null) {
            return backgroundColorValue == ABSENT_COLOR ? defaultValue : backgroundColorValue;
        }
        if (base != null && !overriddenAny("background-color", "background")) {
            int value = base.getBackgroundColor(defaultValue);
            backgroundColorValue = base.backgroundColorValue;
            return value;
        }
        String value = lookup("background-color");
        if (value == null || value.isBlank()) {
            value = lookup("background");
        }
        if (value == null || value.isBlank()) {
            backgroundColorValue = ABSENT_COLOR;
            return defaultValue;
        }
        int parsed = UiColorParser.parse(value, defaultValue);
        backgroundColorValue = parsed;
        return parsed;
    }

    public float getOpacity() {
        if (opacityValue == null) {
            opacityValue = Math.clamp(getFloat("opacity", 1.0F), 0.0F, 1.0F);
        }
        return opacityValue;
    }

    private String normalized(String property, String defaultValue) {
        if (base != null && !overridden(property)) {
            return base.normalized(property, defaultValue);
        }
        String value = lookup(property);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        if (normalizedCache == null) {
            normalizedCache = new HashMap<>();
        }
        String cached = normalizedCache.get(property);
        if (cached != null) {
            return cached;
        }
        String parsed = value.trim().toLowerCase(Locale.ROOT);
        normalizedCache.put(property, parsed);
        return parsed;
    }

    public String getDisplay() {
        if (displayValue == null) {
            displayValue = normalized("display", "flex");
        }
        return displayValue;
    }

    public boolean isDisplayNone() {
        return "none".equals(getDisplay());
    }

    public String getFlexDirection() {
        if (flexDirectionValue == null) {
            flexDirectionValue = normalized("flex-direction", "column");
        }
        return flexDirectionValue;
    }

    public String getFlexWrap() {
        if (flexWrapValue == null) {
            flexWrapValue = normalized("flex-wrap", "nowrap");
        }
        return flexWrapValue;
    }

    public String getAlignItems() {
        if (alignItemsValue == null) {
            alignItemsValue = normalized("align-items", "stretch");
        }
        return alignItemsValue;
    }

    public String getJustifyContent() {
        if (justifyContentValue == null) {
            justifyContentValue = normalized("justify-content", "start");
        }
        return justifyContentValue;
    }

    public String getPosition() {
        if (positionValue == null) {
            positionValue = normalized("position", "relative");
        }
        return positionValue;
    }

    public String getTextAlign() {
        if (textAlignValue == null) {
            textAlignValue = normalized("text-align", "left");
        }
        return textAlignValue;
    }

    public String getVerticalAlign() {
        if (verticalAlignValue == null) {
            verticalAlignValue = normalized("vertical-align", "top");
        }
        return verticalAlignValue;
    }

    public boolean isOverflowHidden() {
        if (overflowValue == null) {
            overflowValue = normalized("overflow", "");
        }
        return "hidden".equals(overflowValue);
    }

    public boolean isTextShadow() {
        return getBoolean("text-shadow", false);
    }
}
