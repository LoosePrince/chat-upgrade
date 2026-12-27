package com.chat.upgrade.ui.render;

import com.chat.upgrade.api.mc.text.McFormattedText;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.ArrayList;
import java.util.List;

import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.render.McGraphics;
import com.chat.upgrade.api.mc.render.McPipelines;
import com.chat.upgrade.api.mc.client.McResourceId;
import com.chat.upgrade.api.mc.text.McText;
import com.chat.upgrade.ui.style.UiColorParser;
import com.chat.upgrade.ui.style.UiComputedStyle;
import com.chat.upgrade.ui.api.UiDocument;
import com.chat.upgrade.ui.layout.UiLayoutBox;
import com.chat.upgrade.ui.layout.UiLayoutNode;
import com.chat.upgrade.ui.api.UiNode;
import com.chat.upgrade.ui.api.UiNodeRenderer;
import com.chat.upgrade.ui.api.UiRenderContext;
import com.chat.upgrade.ui.api.UiState;

/** Renders a laid-out UI document using the default node renderers or registered custom renderers. */
public final class UiRenderer {
    public void render(UiDocument document, UiRenderContext context) {
        if (document == null || context == null || context.graphics() == null) {
            return;
        }
        UiLayoutBox available = new UiLayoutBox(
                0.0F,
                0.0F,
                context.graphics().guiWidth(),
                context.graphics().guiHeight());
        UiLayoutNode root = context.layoutEngine().layout(document.root(), context, available);
        if (root != null) {
            renderNode(root, context, new ArrayList<>(), UiState.EMPTY);
        }
    }

    public void renderChildren(UiLayoutNode layoutNode, UiRenderContext context, List<UiNode> ancestors, UiState state) {
        if (layoutNode == null || context == null) {
            return;
        }
        if (ancestors instanceof ArrayList<UiNode> mutable) {
            mutable.add(layoutNode.node());
            try {
                for (UiLayoutNode child : layoutNode.children()) {
                    renderNode(child, context, mutable, state);
                }
            } finally {
                mutable.remove(mutable.size() - 1);
            }
            return;
        }
        List<UiNode> nextAncestors = new ArrayList<>(ancestors.size() + 1);
        nextAncestors.addAll(ancestors);
        nextAncestors.add(layoutNode.node());
        for (UiLayoutNode child : layoutNode.children()) {
            renderNode(child, context, nextAncestors, state);
        }
    }

    private void renderNode(
            UiLayoutNode layoutNode,
            UiRenderContext context,
            List<UiNode> ancestors,
            UiState inheritedState) {
        UiNode node = layoutNode.node();
        UiLayoutBox box = layoutNode.box();
        if (box.isEmpty()) {
            return;
        }
        int localsDepth = context.localsDepth();
        context.pushLocals(node);
        try {
            renderNodeInner(layoutNode, context, ancestors, inheritedState);
        } finally {
            context.restoreLocals(localsDepth);
        }
    }

    private void renderNodeInner(
            UiLayoutNode layoutNode,
            UiRenderContext context,
            List<UiNode> ancestors,
            UiState inheritedState) {
        UiNode node = layoutNode.node();
        UiLayoutBox box = layoutNode.box();
        UiComputedStyle baseStyle = context.resolveStyle(node, ancestors, inheritedState);
        UiState childState = inheritedState;
        if (flag(node, "disabled", context, baseStyle)) {
            childState = childState.with("disabled");
        }
        if (flag(node, "selected", context, baseStyle)) {
            childState = childState.with("selected");
        }
        if (flag(node, "open", context, baseStyle)) {
            childState = childState.with("open");
        }
        UiState state = childState;
        if (box.contains(context.mouseX(), context.mouseY())) {
            state = state.with("hover");
            Object hoveredItem = context.variable(node, "item");
            if (hoveredItem != null) {
                context.putVariable("hoveredItem", hoveredItem);
            }
        }
        UiComputedStyle style = state == inheritedState
                ? baseStyle
                : context.resolveStyle(node, ancestors, state);
        if (node.hasDynamicAttributes()) {
            style = dynamicStyle(node, style, context, "background-color");
            style = dynamicStyle(node, style, context, "color");
            style = dynamicStyle(node, style, context, "border-color");
            style = dynamicStyle(node, style, context, "border-radius");
            style = dynamicStyle(node, style, context, "texture-width");
            style = dynamicStyle(node, style, context, "texture-height");
            style = dynamicStyle(node, style, context, "source-x");
            style = dynamicStyle(node, style, context, "source-y");
            style = dynamicStyle(node, style, context, "source-width");
            style = dynamicStyle(node, style, context, "source-height");
            style = dynamicStyle(node, style, context, "object-fit");
            style = dynamicStyle(node, style, context, "text-align");
            style = dynamicStyle(node, style, context, "vertical-align");
        }
        String opacityExpression = node.dynamicAttribute("opacity");
        if (opacityExpression != null) {
            Object opacityValue = context.evaluate(opacityExpression, node, style);
            if (opacityValue instanceof Number number) {
                style = style.with("opacity", String.valueOf(Math.clamp(number.floatValue(), 0.0F, 1.0F)));
            }
        }
        String visibleExpression = node.visibleExpression();
        if (visibleExpression != null && !context.evaluateBoolean(visibleExpression, node, style, false)) {
            return;
        }
        UiNodeRenderer custom = context.nodeTypeRegistry().renderer(node.type());
        if (custom != null) {
            custom.render(context, node, style, box);
            return;
        }
        switch (node.type()) {
            case "text" -> renderText(layoutNode, context, ancestors, state, style);
            case "button" -> renderButton(layoutNode, context, ancestors, childState, style);
            case "image" -> renderImage(layoutNode, context, style);
            case "icon" -> renderIcon(layoutNode, context, style);
            case "tooltip" -> renderTooltip(layoutNode, context, style);
            case "progress" -> renderProgress(layoutNode, context, style);
            case "gradient" -> renderGradient(layoutNode, context, style);
            case "scrollbar" -> renderScrollbar(layoutNode, context, style);
            case "slider" -> renderSlider(layoutNode, context, style);
            case "spacer" -> {
            }
            default -> renderContainer(layoutNode, context, ancestors, childState, style);
        }
    }

    private void renderContainer(
            UiLayoutNode layoutNode,
            UiRenderContext context,
            List<UiNode> ancestors,
            UiState state,
            UiComputedStyle style) {
        UiNode node = layoutNode.node();
        UiBounds bounds = layoutNode.box().toBounds();
        McGraphics graphics = context.graphics();
        float opacity = style.getOpacity();
        int background = style.getBackgroundColor(0);
        int radius = style.getBorderRadius(0);
        int borderWidth = style.getBorderWidth(0);
        int borderColor = style.getBorderColor(0);
        if (background != 0) {
            UiPrimitives.fillRounded(graphics, bounds, radius, UiPrimitives.withOpacity(background, opacity));
        }
        if (style.isOverflowHidden() || node.flag("clip")) {
            Runnable children = () -> context.renderChildren(layoutNode, ancestors, state);
            if (radius > 0) {
                UiPrimitives.withRoundedClip(graphics, bounds, radius, children);
            } else {
                graphics.enableScissor(bounds.left(), bounds.top(), bounds.right(), bounds.bottom());
                try {
                    children.run();
                } finally {
                    graphics.disableScissor();
                }
            }
        } else {
            context.renderChildren(layoutNode, ancestors, state);
        }
        if (borderWidth > 0 && borderColor != 0) {
            UiPrimitives.strokeRounded(
                    graphics,
                    bounds,
                    radius,
                    borderWidth,
                    UiPrimitives.withOpacity(borderColor, opacity));
        }
    }

    private void renderText(
            UiLayoutNode layoutNode,
            UiRenderContext context,
            List<UiNode> ancestors,
            UiState state,
            UiComputedStyle style) {
        UiNode node = layoutNode.node();
        McFont font = context.font();
        if (font == null) {
            return;
        }
        Object value = node.hasAttribute("text") ? context.evaluate(node.attribute("text"), node, style) : "";
        if (value == null) {
            return;
        }
        UiBounds bounds = layoutNode.box().toBounds();
        int color = UiPrimitives.withOpacity(style.getColor("color", 0xFFFFFFFF), style.getOpacity());
        boolean shadow = style.isTextShadow();
        String align = style.getTextAlign();
        boolean wrap = node.flag("wrap") || style.getBoolean("wrap", false);
        float fontScale = Math.max(0.01F, style.getFloat("font-scale", 1.0F));
        int ellipsisWidth = Math.max(1, Math.round(bounds.width() / fontScale));
        if (!wrap && (node.flag("fit") || style.getBoolean("fit", false)) && bounds.width() > 0) {
            String plain = value instanceof McText typed ? typed.getString() : String.valueOf(value);
            int textWidth = font.width(plain);
            if (textWidth > bounds.width()) {
                float scale = bounds.width() / (float) Math.max(1, textWidth);
                int y = alignedY(font, bounds, style.getVerticalAlign());
                var pose = context.graphics().pose();
                pose.pushMatrix();
                try {
                    pose.translate(bounds.left(), y);
                    pose.scale(scale, scale);
                    context.graphics().text(font, plain, 0, 0, color, shadow);
                } finally {
                    pose.popMatrix();
                }
                return;
            }
        }
        if (value instanceof com.chat.upgrade.api.mc.text.McFormattedText formatted) {
            int x = alignedX(font, plainText(formatted), bounds, align);
            context.graphics().text(font, formatted, x, alignedY(font, bounds, style.getVerticalAlign()), color, shadow);
            return;
        }
        if (value instanceof McText text) {
            if (!wrap && (node.flag("ellipsis") || style.getBoolean("ellipsis", false)) && bounds.width() > 0) {
                text = McText.literal(font.plainSubstrByWidth(text.getString(), ellipsisWidth));
            }
            if (wrap && bounds.width() > 0) {
                List<com.chat.upgrade.api.mc.text.McFormattedText> lines = font.split(text, bounds.width());
                int y = bounds.top();
                for (com.chat.upgrade.api.mc.text.McFormattedText line : lines) {
                    drawFormattedLine(context.graphics(), font, line, bounds, y, color, shadow, align);
                    y += font.lineHeight();
                }
            } else if (fontScale != 1.0F) {
                drawScaledText(context.graphics(), font, text, bounds, color, shadow, align, style.getVerticalAlign(), fontScale);
            } else {
                drawText(context.graphics(), font, text, bounds, color, shadow, align, style.getVerticalAlign());
            }
            return;
        }
        String text = String.valueOf(value);
        if (!wrap && (node.flag("ellipsis") || style.getBoolean("ellipsis", false)) && bounds.width() > 0) {
            text = font.plainSubstrByWidth(text, ellipsisWidth);
        }
        if (wrap && bounds.width() > 0) {
            List<com.chat.upgrade.api.mc.text.McFormattedText> lines = font.split(McText.literal(text), bounds.width());
            int y = bounds.top();
            for (com.chat.upgrade.api.mc.text.McFormattedText line : lines) {
                drawFormattedLine(context.graphics(), font, line, bounds, y, color, shadow, align);
                y += font.lineHeight();
            }
        } else if (fontScale != 1.0F) {
            drawScaledText(context.graphics(), font, text, bounds, color, shadow, align, style.getVerticalAlign(), fontScale);
        } else {
            drawString(context.graphics(), font, text, bounds, color, shadow, align, style.getVerticalAlign());
        }
    }

    private void renderButton(
            UiLayoutNode layoutNode,
            UiRenderContext context,
            List<UiNode> ancestors,
            UiState state,
            UiComputedStyle style) {
        renderContainer(layoutNode, context, ancestors, state, style);
        UiNode node = layoutNode.node();
        McFont font = context.font();
        if (font == null || !node.hasAttribute("text")) {
            return;
        }
        Object value = context.evaluate(node.attribute("text"), node, style);
        if (value == null) {
            return;
        }
        UiBounds bounds = layoutNode.box().toBounds();
        int color = UiPrimitives.withOpacity(style.getColor("color", 0xFFFFFFFF), style.getOpacity());
        boolean shadow = style.isTextShadow();
        String align = style.getTextAlign();
        if (value instanceof McText text) {
            drawText(context.graphics(), font, text, bounds, color, shadow, align, style.getVerticalAlign());
        } else {
            drawString(context.graphics(), font, String.valueOf(value), bounds, color, shadow, align, style.getVerticalAlign());
        }
    }

    private void renderIcon(UiLayoutNode layoutNode, UiRenderContext context, UiComputedStyle style) {
        UiNode node = layoutNode.node();
        String expression = node.attribute("name");
        if (expression == null || expression.isBlank()) {
            return;
        }
        Object value = context.evaluate(expression, node, style);
        UiTextureAtlas.Icon icon = null;
        if (value instanceof UiTextureAtlas.Icon typed) {
            icon = typed;
        } else if (value instanceof String name && !name.isBlank()) {
            try {
                icon = UiTextureAtlas.Icon.valueOf(name.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return;
            }
        }
        if (icon == null) {
            return;
        }
        int color = UiPrimitives.withOpacity(style.getColor("color", 0xFFFFFFFF), style.getOpacity());
        UiTextureAtlas.drawIcon(context.graphics(), icon, layoutNode.box().toBounds(), color);
    }

    private void renderTooltip(UiLayoutNode layoutNode, UiRenderContext context, UiComputedStyle style) {
        UiNode node = layoutNode.node();
        McFont font = context.font();
        if (font == null || !node.hasAttribute("text") || style.getOpacity() <= 0.0F) {
            return;
        }
        Object value = context.evaluate(node.attribute("text"), node, style);
        McText text = value instanceof McText typed
                ? typed
                : value == null ? null : McText.literal(String.valueOf(value));
        if (text == null || text.getString().isBlank()) {
            return;
        }
        UiBounds bounds = layoutNode.box().toBounds();
        int maxWidth = style.getInt("max-width", 210);
        context.graphics().setTooltipForNextFrame(
                font,
                font.split(text, Math.max(1, maxWidth)),
                bounds.left(),
                bounds.top());
    }

    private void renderProgress(UiLayoutNode layoutNode, UiRenderContext context, UiComputedStyle style) {
        UiNode node = layoutNode.node();
        String expression = node.attribute("value");
        if (expression == null || expression.isBlank()) {
            return;
        }
        Object value = context.evaluate(expression, node, style);
        double ratio = 0.0D;
        if (value instanceof Number number) {
            ratio = number.doubleValue();
        } else if (value != null) {
            try {
                ratio = Double.parseDouble(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                ratio = 0.0D;
            }
        }
        ratio = Math.clamp(ratio, 0.0D, 1.0D);
        UiBounds bounds = layoutNode.box().toBounds();
        int radius = Math.max(1, style.getBorderRadius(Math.max(1, bounds.height() / 2)));
        int track = UiPrimitives.withOpacity(style.getBackgroundColor(0), style.getOpacity());
        int fill = UiPrimitives.withOpacity(style.getColor("color", 0xFFFFFFFF), style.getOpacity());
        if (track != 0) {
            UiPrimitives.fillRounded(context.graphics(), bounds, radius, track);
        }
        int fillRight = bounds.left() + Math.round(bounds.width() * (float) ratio);
        if (fill != 0 && fillRight > bounds.left()) {
            UiPrimitives.fillRounded(
                    context.graphics(),
                    new UiBounds(bounds.left(), bounds.top(), fillRight, bounds.bottom()),
                    radius,
                    fill);
        }
    }

    private void renderGradient(UiLayoutNode layoutNode, UiRenderContext context, UiComputedStyle style) {
        UiNode node = layoutNode.node();
        String kind = node.attribute("kind");
        if (kind == null || kind.isBlank()) {
            return;
        }
        UiBounds bounds = layoutNode.box().toBounds();
        if (bounds.width() <= 0 || bounds.height() <= 0) {
            return;
        }
        float hue = 0.0F;
        if (node.hasAttribute("hue")) {
            Object value = context.evaluate(node.attribute("hue"), node, style);
            if (value instanceof Number number) {
                hue = number.floatValue();
            }
        }
        McGraphics graphics = context.graphics();
        if ("hsv-square".equalsIgnoreCase(kind)) {
            int size = Math.max(1, Math.min(bounds.width(), bounds.height()));
            for (int y = 0; y < size; y += 2) {
                float currentValue = 1.0F - y / (float) Math.max(1, size - 1);
                for (int x = 0; x < size; x += 2) {
                    float currentSaturation = x / (float) Math.max(1, size - 1);
                    int color = 0xFF000000 | UiColorParser.hsvToRgb(hue, currentSaturation, currentValue);
                    graphics.fill(
                            bounds.left() + x,
                            bounds.top() + y,
                            bounds.left() + Math.min(size, x + 2),
                            bounds.top() + Math.min(size, y + 2),
                            color);
                }
            }
        } else if ("hue-bar".equalsIgnoreCase(kind)) {
            int size = Math.max(1, bounds.height());
            for (int y = 0; y < size; y += 2) {
                int color = 0xFF000000 | UiColorParser.hsvToRgb(y / (float) Math.max(1, size - 1), 1.0F, 1.0F);
                graphics.fill(
                        bounds.left(),
                        bounds.top() + y,
                        bounds.right(),
                        bounds.top() + Math.min(size, y + 2),
                        color);
            }
        }
    }

    private void renderScrollbar(UiLayoutNode layoutNode, UiRenderContext context, UiComputedStyle style) {
        UiNode node = layoutNode.node();
        UiBounds bounds = layoutNode.box().toBounds();
        if (bounds.width() <= 0 || bounds.height() <= 0) {
            return;
        }
        float contentHeight = 0.0F;
        if (node.hasAttribute("content-height")) {
            Object value = context.evaluate(node.attribute("content-height"), node, style);
            if (value instanceof Number number) {
                contentHeight = number.floatValue();
            }
        }
        int trackHeight = bounds.height();
        if (contentHeight <= trackHeight) {
            return;
        }
        float scroll = 0.0F;
        if (node.hasAttribute("value")) {
            Object value = context.evaluate(node.attribute("value"), node, style);
            if (value instanceof Number number) {
                scroll = number.floatValue();
            }
        }
        int maxScroll = Math.max(1, Math.round(contentHeight) - trackHeight);
        int minThumb = Math.max(1, style.getInt("min-thumb-height", 18));
        int thumbHeight = Math.max(minThumb, Math.round(trackHeight * (trackHeight / contentHeight)));
        int travel = Math.max(0, trackHeight - thumbHeight);
        int thumbTop = bounds.top() + Math.round(travel * Math.clamp(scroll / maxScroll, 0.0F, 1.0F));
        int trackColor = UiPrimitives.withOpacity(style.getBackgroundColor(0), style.getOpacity());
        int thumbColor = UiPrimitives.withOpacity(style.getColor("color", 0xFFFFFFFF), style.getOpacity());
        int radius = style.getBorderRadius(0);
        if (trackColor != 0) {
            UiPrimitives.fillRounded(context.graphics(), bounds, radius, trackColor);
        }
        if (thumbColor != 0) {
            UiPrimitives.fillRounded(
                    context.graphics(),
                    UiBounds.ofSize(bounds.left(), thumbTop, bounds.width(), thumbHeight),
                    radius,
                    thumbColor);
        }
    }

    private static final java.util.Set<String> NUMERIC_STYLE_PROPERTIES = java.util.Set.of(
            "texture-width",
            "texture-height",
            "source-x",
            "source-y",
            "source-width",
            "source-height",
            "track-height",
            "knob-size",
            "min-thumb-height");

    private static UiComputedStyle dynamicStyle(
            UiNode node,
            UiComputedStyle style,
            UiRenderContext context,
            String property) {
        String expression = node.dynamicAttribute(property);
        if (expression == null) {
            return style;
        }
        Object value = context.evaluate(expression, node, style);
        if (value == null) {
            return style;
        }
        String resolved;
        if (value instanceof Number number) {
            if ("border-radius".equals(property)) {
                resolved = number.floatValue() + "px";
            } else if (NUMERIC_STYLE_PROPERTIES.contains(property)) {
                resolved = String.valueOf(number.intValue());
            } else {
                resolved = UiColorParser.toCss(number.intValue());
            }
        } else {
            resolved = String.valueOf(value);
        }
        return resolved.isBlank() ? style : style.with(property, resolved);
    }

    private void renderSlider(UiLayoutNode layoutNode, UiRenderContext context, UiComputedStyle style) {
        UiNode node = layoutNode.node();
        UiBounds bounds = layoutNode.box().toBounds();
        if (bounds.width() <= 0 || bounds.height() <= 0) {
            return;
        }
        double ratio = 0.0D;
        if (node.hasAttribute("value")) {
            Object value = context.evaluate(node.attribute("value"), node, style);
            if (value instanceof Number number) {
                ratio = number.doubleValue();
            } else if (value != null) {
                try {
                    ratio = Double.parseDouble(String.valueOf(value).trim());
                } catch (NumberFormatException ignored) {
                    ratio = 0.0D;
                }
            }
        }
        ratio = Math.clamp(ratio, 0.0D, 1.0D);
        int trackHeight = Math.max(1, style.getInt("track-height", 2));
        int trackTop = bounds.top() + (bounds.height() - trackHeight) / 2;
        int knobSize = Math.max(1, style.getInt("knob-size", 10));
        int knobX = bounds.left() + Math.round(bounds.width() * (float) ratio);
        int trackColor = UiPrimitives.withOpacity(style.getBackgroundColor(0), style.getOpacity());
        int fillColor = UiPrimitives.withOpacity(style.getColor("color", 0xFFFFFFFF), style.getOpacity());
        int radius = Math.max(1, trackHeight / 2);
        if (trackColor != 0) {
            UiPrimitives.fillRounded(
                    context.graphics(),
                    UiBounds.ofSize(bounds.left(), trackTop, bounds.width(), trackHeight),
                    radius,
                    trackColor);
        }
        if (fillColor != 0 && knobX > bounds.left()) {
            UiPrimitives.fillRounded(
                    context.graphics(),
                    UiBounds.ofSize(bounds.left(), trackTop, knobX - bounds.left(), trackHeight),
                    radius,
                    fillColor);
        }
        if (fillColor != 0) {
            UiTextureAtlas.drawIcon(
                    context.graphics(),
                    UiTextureAtlas.Icon.SLIDER_KNOB,
                    UiBounds.ofSize(
                            knobX - knobSize / 2,
                            bounds.top() + (bounds.height() - knobSize) / 2,
                            knobSize,
                            knobSize),
                    fillColor);
        }
    }

    private static boolean flag(UiNode node, String name, UiRenderContext context, UiComputedStyle style) {
        String dynamic = node.dynamicAttribute(name);
        if (dynamic != null) {
            return context.evaluateBoolean(dynamic, node, style, false);
        }
        return node.flag(name);
    }

    private void renderImage(UiLayoutNode layoutNode, UiRenderContext context, UiComputedStyle style) {
        UiNode node = layoutNode.node();
        String expression = node.attribute("src");
        if (expression == null || expression.isBlank()) {
            return;
        }
        Object value = context.evaluate(expression, node, style);
        McResourceId texture = null;
        if (value instanceof McResourceId id) {
            texture = id;
        } else if (value instanceof String text && !text.isBlank()) {
            texture = McResourceId.parse(text);
        }
        if (texture == null) {
            return;
        }
        UiBounds bounds = layoutNode.box().toBounds();
        int textureWidth = style.getInt("texture-width", 16);
        int textureHeight = style.getInt("texture-height", 16);
        int sourceX = style.getInt("source-x", 0);
        int sourceY = style.getInt("source-y", 0);
        int sourceWidth = style.getInt("source-width", textureWidth);
        int sourceHeight = style.getInt("source-height", textureHeight);
        int color = UiPrimitives.withOpacity(style.getColor("color", 0xFFFFFFFF), style.getOpacity());
        float drawX = bounds.left();
        float drawY = bounds.top();
        float drawWidth = bounds.width();
        float drawHeight = bounds.height();
        if ("contain".equalsIgnoreCase(style.get("object-fit", "fill"))) {
            float scale = Math.min(
                    bounds.width() / (float) Math.max(1, textureWidth),
                    bounds.height() / (float) Math.max(1, textureHeight));
            drawWidth = textureWidth * scale;
            drawHeight = textureHeight * scale;
            drawX = bounds.left() + (bounds.width() - drawWidth) / 2.0F;
            drawY = bounds.top() + (bounds.height() - drawHeight) / 2.0F;
        }
        float rotate = style.getFloat("rotate", 0.0F);
        float scale = style.getFloat("scale", 1.0F);
        float translateX = style.getFloat("translate-x", 0.0F);
        float translateY = style.getFloat("translate-y", 0.0F);
        if (rotate != 0.0F || scale != 1.0F || translateX != 0.0F || translateY != 0.0F) {
            var pose = context.graphics().pose();
            pose.pushMatrix();
            try {
                pose.translate(drawX + drawWidth / 2.0F + translateX, drawY + drawHeight / 2.0F + translateY);
                pose.rotate((float) Math.toRadians(rotate));
                pose.scale(scale, scale);
                context.graphics().blit(
                        McPipelines.TEXTURED,
                        texture,
                        Math.round(-drawWidth / 2.0F),
                        Math.round(-drawHeight / 2.0F),
                        sourceX,
                        sourceY,
                        Math.round(drawWidth),
                        Math.round(drawHeight),
                        sourceWidth,
                        sourceHeight,
                        textureWidth,
                        textureHeight,
                        color);
            } finally {
                pose.popMatrix();
            }
            return;
        }
        context.graphics().blit(
                McPipelines.TEXTURED,
                texture,
                Math.round(drawX),
                Math.round(drawY),
                sourceX,
                sourceY,
                Math.round(drawWidth),
                Math.round(drawHeight),
                sourceWidth,
                sourceHeight,
                textureWidth,
                textureHeight,
                color);
    }

    private static String plainText(com.chat.upgrade.api.mc.text.McFormattedText text) {
        StringBuilder plain = new StringBuilder();
        text.accept((index, style, codePoint) -> {
            plain.appendCodePoint(codePoint);
            return true;
        });
        return plain.toString();
    }

    private static void drawScaledText(
            McGraphics graphics,
            McFont font,
            Object text,
            UiBounds bounds,
            int color,
            boolean shadow,
            String align,
            String verticalAlign,
            float scale) {
        String plain = text instanceof McText typed ? typed.getString() : String.valueOf(text);
        float width = font.width(plain) * scale;
        float height = font.lineHeight() * scale;
        float x = switch (align) {
            case "center" -> bounds.left() + Math.max(0.0F, (bounds.width() - width) / 2.0F);
            case "right" -> bounds.right() - width;
            default -> bounds.left();
        };
        float y = switch (verticalAlign) {
            case "center" -> bounds.top() + Math.max(0.0F, (bounds.height() - height) / 2.0F);
            case "bottom" -> bounds.bottom() - height;
            default -> bounds.top();
        };
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(x, y);
            pose.scale(scale, scale);
            if (text instanceof McText typed) {
                graphics.text(font, typed, 0, 0, color, shadow);
            } else {
                graphics.text(font, plain, 0, 0, color, shadow);
            }
        } finally {
            pose.popMatrix();
        }
    }

    private static void drawText(
            McGraphics graphics,
            McFont font,
            McText text,
            UiBounds bounds,
            int color,
            boolean shadow,
            String align,
            String verticalAlign) {
        int x = alignedX(font, text.getString(), bounds, align);
        graphics.text(font, text, x, alignedY(font, bounds, verticalAlign), color, shadow);
    }

    private static void drawString(
            McGraphics graphics,
            McFont font,
            String text,
            UiBounds bounds,
            int color,
            boolean shadow,
            String align,
            String verticalAlign) {
        int x = alignedX(font, text, bounds, align);
        graphics.text(font, text, x, alignedY(font, bounds, verticalAlign), color, shadow);
    }

    private static void drawFormattedLine(
            McGraphics graphics,
            McFont font,
            com.chat.upgrade.api.mc.text.McFormattedText line,
            UiBounds bounds,
            int y,
            int color,
            boolean shadow,
            String align) {
        int width = font.width(line);
        int x = switch (align) {
            case "center" -> bounds.left() + Math.max(0, (bounds.width() - width) / 2);
            case "right" -> bounds.right() - width;
            default -> bounds.left();
        };
        graphics.text(font, line, x, y, color, shadow);
    }

    private static int alignedY(McFont font, UiBounds bounds, String align) {
        if ("center".equals(align)) {
            return bounds.top() + Math.max(0, (bounds.height() - font.lineHeight()) / 2);
        }
        if ("bottom".equals(align)) {
            return bounds.bottom() - font.lineHeight();
        }
        return bounds.top();
    }

    private static int alignedX(McFont font, String text, UiBounds bounds, String align) {
        int width = font.width(text);
        return switch (align) {
            case "center" -> bounds.left() + Math.max(0, (bounds.width() - width) / 2);
            case "right" -> bounds.right() - width;
            default -> bounds.left();
        };
    }
}
