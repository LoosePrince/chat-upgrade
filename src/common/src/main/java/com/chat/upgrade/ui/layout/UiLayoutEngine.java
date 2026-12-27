package com.chat.upgrade.ui.layout;

import com.chat.upgrade.ui.api.UiNode;
import com.chat.upgrade.ui.api.UiRenderContext;
import com.chat.upgrade.ui.api.UiState;
import com.chat.upgrade.ui.style.UiComputedStyle;

import java.util.ArrayList;
import java.util.List;

import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.text.McText;

/** Small flex/absolute layout engine for declarative UI documents. */
public final class UiLayoutEngine {
    public UiLayoutNode layout(UiNode root, UiRenderContext context, UiLayoutBox available) {
        if (root == null) {
            return null;
        }
        UiLayoutBox viewport = available == null ? UiLayoutBox.EMPTY : available;
        Float forcedWidth = null;
        Float forcedHeight = null;
        if ("ui".equals(root.type()) && !root.hasAttribute("bounds")) {
            UiComputedStyle rootStyle = context.resolveStyle(root, List.of(), UiState.EMPTY);
            if (rootStyle.getWidth().isAuto()) {
                forcedWidth = viewport.width();
            }
            if (rootStyle.getHeight().isAuto()) {
                forcedHeight = viewport.height();
            }
        }
        return layoutNode(root, List.of(), context, viewport, forcedWidth, forcedHeight);
    }

    private UiLayoutNode layoutNode(
            UiNode node,
            List<UiNode> ancestors,
            UiRenderContext context,
            UiLayoutBox available,
            Float forcedWidth,
            Float forcedHeight) {
        int localsDepth = context.localsDepth();
        context.pushLocals(node);
        try {
            return layoutNodeInner(node, ancestors, context, available, forcedWidth, forcedHeight);
        } finally {
            context.restoreLocals(localsDepth);
        }
    }

    private UiLayoutNode layoutNodeInner(
            UiNode node,
            List<UiNode> ancestors,
            UiRenderContext context,
            UiLayoutBox available,
            Float forcedWidth,
            Float forcedHeight) {
        UiComputedStyle style = context.resolveStyle(node, ancestors, UiState.EMPTY);
        if (node.hasDynamicAttributes()) {
            style = dynamicLength(node, style, context, "width");
            style = dynamicLength(node, style, context, "height");
            style = dynamicLength(node, style, context, "left");
            style = dynamicLength(node, style, context, "top");
            style = dynamicLength(node, style, context, "right");
            style = dynamicLength(node, style, context, "bottom");
            style = dynamicProperty(node, style, context, "display");
            style = dynamicProperty(node, style, context, "padding");
            style = dynamicProperty(node, style, context, "margin");
        }
        if (style.isDisplayNone() || !isVisible(node, style, context)) {
            return new UiLayoutNode(node, style, new UiLayoutBox(available.x(), available.y(), 0.0F, 0.0F), List.of());
        }
        UiLayoutBox bound = boundBox(node, style, context);
        if (bound != null) {
            List<UiLayoutNode> children = layoutChildren(node, ancestors, context, bound, style);
            return new UiLayoutNode(node, style, bound, children);
        }
        float width = resolveWidth(style, available.width(), forcedWidth);
        float height = resolveHeight(style, available.height(), forcedHeight);
        String position = style.getPosition();
        if ("absolute".equals(position)) {
            UiLength left = style.getLeft();
            UiLength right = style.getRight();
            UiLength top = style.getTop();
            UiLength bottom = style.getBottom();
            if (Float.isNaN(width) && !left.isAuto() && !right.isAuto()) {
                width = Math.max(0.0F, available.width() - left.resolve(available.width()) - right.resolve(available.width()));
            }
            if (Float.isNaN(height) && !top.isAuto() && !bottom.isAuto()) {
                height = Math.max(0.0F, available.height() - top.resolve(available.height()) - bottom.resolve(available.height()));
            }
        }
        if (Float.isNaN(width) || Float.isNaN(height)) {
            Size measured = measureNode(node, style, ancestors, context, available.width(), available.height());
            if (Float.isNaN(width)) {
                width = measured.width();
            }
            if (Float.isNaN(height)) {
                height = measured.height();
            }
        }
        width = constrainWidth(style, width, available.width());
        height = constrainHeight(style, height, available.height());
        float x = available.x();
        float y = available.y();
        if ("absolute".equals(position)) {
            UiLength left = style.getLeft();
            UiLength top = style.getTop();
            UiLength right = style.getRight();
            UiLength bottom = style.getBottom();
            if (!left.isAuto()) {
                x = available.x() + left.resolve(available.width());
            } else if (!right.isAuto()) {
                x = available.right() - width - right.resolve(available.width());
            }
            if (!top.isAuto()) {
                y = available.y() + top.resolve(available.height());
            } else if (!bottom.isAuto()) {
                y = available.bottom() - height - bottom.resolve(available.height());
            }
        } else if ("popup".equals(position)) {
            UiLength left = style.getLeft();
            UiLength top = style.getTop();
            UiLength right = style.getRight();
            UiLength bottom = style.getBottom();
            float margin = style.getLength("popup-margin", new UiLength(3.0F, UiLength.Unit.PX)).resolve(0.0F);
            if (!left.isAuto()) {
                x = available.x() + left.resolve(available.width());
            } else if (!right.isAuto()) {
                x = available.right() - width - right.resolve(available.width());
            }
            if (!top.isAuto()) {
                float anchorY = available.y() + top.resolve(available.height());
                String placement = style.get("popup-placement", "at").trim().toLowerCase(java.util.Locale.ROOT);
                if ("below".equals(placement)) {
                    y = anchorY + margin;
                } else if ("above".equals(placement)) {
                    y = anchorY - height - margin;
                    if (y < available.y() + margin) {
                        y = anchorY + margin;
                    }
                } else {
                    y = anchorY;
                }
            } else if (!bottom.isAuto()) {
                y = available.bottom() - height - bottom.resolve(available.height());
            }
            x = Math.clamp(x, available.x() + margin, Math.max(available.x() + margin, available.right() - width - margin));
            y = Math.clamp(y, available.y() + margin, Math.max(available.y() + margin, available.bottom() - height - margin));
        } else if ("centered".equals(position)) {
            x = available.x() + (available.width() - width) / 2.0F;
            y = available.y() + (available.height() - height) / 2.0F;
        } else if ("fill".equals(position)) {
            if (Float.isNaN(resolveWidth(style, available.width(), forcedWidth))) {
                width = available.width();
            }
            if (Float.isNaN(resolveHeight(style, available.height(), forcedHeight))) {
                height = available.height();
            }
            x = available.x();
            y = available.y();
        }
        x += style.getLength("offset-x", UiLength.ZERO).resolve(available.width());
        y += style.getLength("offset-y", UiLength.ZERO).resolve(available.height());
        UiLayoutBox box = new UiLayoutBox(x, y, Math.max(0.0F, width), Math.max(0.0F, height));
        List<UiLayoutNode> children = layoutChildren(node, ancestors, context, box, style);
        return new UiLayoutNode(node, style, box, children);
    }

    private List<UiLayoutNode> layoutChildren(
            UiNode node,
            List<UiNode> ancestors,
            UiRenderContext context,
            UiLayoutBox box,
            UiComputedStyle style) {
        if (node.children().isEmpty() || isLeaf(node)) {
            return List.of();
        }
        List<UiNode> nextAncestors = new ArrayList<>(ancestors.size() + 1);
        nextAncestors.addAll(ancestors);
        nextAncestors.add(node);
        UiEdges padding = style.getEdges("padding");
        float padLeft = padding.left(box.width());
        float padRight = padding.right(box.width());
        float padTop = padding.top(box.height());
        float padBottom = padding.bottom(box.height());
        UiLayoutBox content = new UiLayoutBox(
                box.x() + padLeft,
                box.y() + padTop,
                Math.max(0.0F, box.width() - padLeft - padRight),
                Math.max(0.0F, box.height() - padTop - padBottom));
        List<UiNode> flow = new ArrayList<>();
        List<UiComputedStyle> flowStyles = new ArrayList<>();
        List<UiNode> absolute = new ArrayList<>();
        List<UiLayoutNode> hidden = new ArrayList<>();
        for (UiNode child : node.children()) {
            int childDepth = context.localsDepth();
            context.pushLocals(child);
            try {
                UiComputedStyle childStyle = context.resolveStyle(child, nextAncestors, UiState.EMPTY);
                if (child.hasDynamicAttributes()) {
                    childStyle = dynamicProperty(child, childStyle, context, "display");
                }
                if (childStyle.isDisplayNone()) {
                    continue;
                }
                if (!isVisible(child, childStyle, context)) {
                    hidden.add(new UiLayoutNode(
                            child,
                            childStyle,
                            new UiLayoutBox(content.x(), content.y(), 0.0F, 0.0F),
                            List.of()));
                    continue;
                }
                if (child.hasAttribute("bounds") || isOutOfFlow(childStyle)) {
                    absolute.add(child);
                } else {
                    flow.add(child);
                    flowStyles.add(childStyle);
                }
            } finally {
                context.restoreLocals(childDepth);
            }
        }
        List<UiLayoutNode> result = new ArrayList<>(hidden);
        for (UiNode child : absolute) {
            result.add(layoutNode(child, nextAncestors, context, content, null, null));
        }
        if (flow.isEmpty()) {
            return result;
        }
        String direction = style.getFlexDirection();
        boolean row = "row".equals(direction) || "row-reverse".equals(direction);
        boolean reverse = "row-reverse".equals(direction);
        if (reverse) {
            java.util.Collections.reverse(flow);
            java.util.Collections.reverse(flowStyles);
        }
        float gap = style.getGap().resolve(row ? content.width() : content.height());
        int count = flow.size();
        UiNode[] flowNodes = flow.toArray(new UiNode[count]);
        UiComputedStyle[] flowStylesArray = flowStyles.toArray(new UiComputedStyle[count]);
        Size[] sizes = new Size[count];
        UiEdges[] margins = new UiEdges[count];
        for (int i = 0; i < count; i++) {
            UiNode child = flowNodes[i];
            UiComputedStyle childStyle = flowStylesArray[i];
            sizes[i] = measureNode(child, childStyle, nextAncestors, context, content.width(), content.height());
            margins[i] = childStyle.getEdges("margin");
        }
        float availableMain = row ? content.width() : content.height();
        float availableCross = row ? content.height() : content.width();
        boolean wrap = row && "wrap".equals(style.getFlexWrap());
        List<int[]> lines = new ArrayList<>();
        if (wrap) {
            int[] current = new int[count];
            int currentSize = 0;
            float lineMain = 0.0F;
            for (int i = 0; i < count; i++) {
                float childMain = sizes[i].width() + margins[i].horizontal(content.width());
                float gapContribution = currentSize == 0 ? 0.0F : gap;
                if (currentSize > 0 && lineMain + gapContribution + childMain > availableMain) {
                    lines.add(java.util.Arrays.copyOf(current, currentSize));
                    currentSize = 0;
                    lineMain = 0.0F;
                    gapContribution = 0.0F;
                }
                current[currentSize++] = i;
                lineMain += gapContribution + childMain;
            }
            if (currentSize > 0) {
                lines.add(java.util.Arrays.copyOf(current, currentSize));
            }
        } else {
            int[] single = new int[count];
            for (int i = 0; i < count; i++) {
                single[i] = i;
            }
            lines.add(single);
        }
        String align = style.getAlignItems();
        String justify = style.getJustifyContent();
        float lineCrossCursor = 0.0F;
        for (int[] line : lines) {
            int lineSize = line.length;
            float totalMain = 0.0F;
            float maxCross = 0.0F;
            float growTotal = 0.0F;
            for (int index : line) {
                Size size = sizes[index];
                UiEdges margin = margins[index];
                float marginWidth = margin.horizontal(content.width());
                float marginHeight = margin.vertical(content.height());
                if (row) {
                    totalMain += size.width() + marginWidth;
                    maxCross = Math.max(maxCross, size.height() + marginHeight);
                } else {
                    totalMain += size.height() + marginHeight;
                    maxCross = Math.max(maxCross, size.width() + marginWidth);
                }
                UiComputedStyle childStyle = flowStylesArray[index];
                growTotal += Math.max(0.0F, childStyle.getFloat("flex-grow", 0.0F));
            }
            float remaining = availableMain - totalMain - gap * Math.max(0, lineSize - 1);
            if (growTotal > 0.0F && remaining > 0.0F) {
                for (int index : line) {
                    UiComputedStyle childStyle = flowStylesArray[index];
                    float grow = Math.max(0.0F, childStyle.getFloat("flex-grow", 0.0F));
                    if (grow <= 0.0F) {
                        continue;
                    }
                    float extra = remaining * grow / growTotal;
                    Size size = sizes[index];
                    sizes[index] = row
                            ? new Size(size.width() + extra, size.height())
                            : new Size(size.width(), size.height() + extra);
                }
                totalMain = 0.0F;
                for (int index : line) {
                    Size size = sizes[index];
                    UiEdges margin = margins[index];
                    totalMain += row
                            ? size.width() + margin.horizontal(content.width())
                            : size.height() + margin.vertical(content.height());
                }
                remaining = availableMain - totalMain - gap * Math.max(0, lineSize - 1);
            }
            if (remaining < 0.0F) {
                float shrinkTotal = 0.0F;
                for (int index : line) {
                    UiComputedStyle childStyle = flowStylesArray[index];
                    shrinkTotal += Math.max(0.0F, childStyle.getFloat("flex-shrink", 0.0F));
                }
                if (shrinkTotal > 0.0F) {
                    float overflow = -remaining;
                    for (int index : line) {
                        UiComputedStyle childStyle = flowStylesArray[index];
                        float shrink = Math.max(0.0F, childStyle.getFloat("flex-shrink", 0.0F));
                        if (shrink <= 0.0F) {
                            continue;
                        }
                        Size size = sizes[index];
                        float main = row ? size.width() : size.height();
                        float minMain = row
                                ? minLength(childStyle, "min-width", content.width())
                                : minLength(childStyle, "min-height", content.height());
                        float reduction = Math.min(Math.max(0.0F, main - minMain), overflow * shrink / shrinkTotal);
                        sizes[index] = row
                                ? new Size(main - reduction, size.height())
                                : new Size(size.width(), main - reduction);
                    }
                    totalMain = 0.0F;
                    for (int index : line) {
                        Size size = sizes[index];
                        UiEdges margin = margins[index];
                        totalMain += row
                                ? size.width() + margin.horizontal(content.width())
                                : size.height() + margin.vertical(content.height());
                    }
                }
            }
            float effectiveGap = gap;
            float start = 0.0F;
            switch (justify) {
                case "center" -> start = (availableMain - totalMain - gap * Math.max(0, lineSize - 1)) / 2.0F;
                case "end" -> start = availableMain - totalMain - gap * Math.max(0, lineSize - 1);
                case "space-between" -> {
                    if (lineSize > 1) {
                        effectiveGap = Math.max(0.0F, (availableMain - totalMain) / (lineSize - 1));
                    }
                    start = 0.0F;
                }
                case "space-around" -> {
                    if (lineSize > 0) {
                        float free = Math.max(0.0F, availableMain - totalMain);
                        effectiveGap = free / lineSize;
                        start = effectiveGap / 2.0F;
                    }
                }
                default -> start = 0.0F;
            }
            float crossSize = wrap ? maxCross : availableCross;
            float cursor = start;
            for (int index : line) {
                UiNode child = flowNodes[index];
                Size size = sizes[index];
                UiEdges margin = margins[index];
                float marginMainStart = row ? margin.left(content.width()) : margin.top(content.height());
                float marginMainEnd = row ? margin.right(content.width()) : margin.bottom(content.height());
                float marginCrossStart = row ? margin.top(content.height()) : margin.left(content.width());
                float marginCrossEnd = row ? margin.bottom(content.height()) : margin.right(content.width());
                float childMain = row ? size.width() : size.height();
                float childCross = row ? size.height() : size.width();
                float childCrossWithMargin = childCross + marginCrossStart + marginCrossEnd;
                UiComputedStyle childStyle = flowStylesArray[index];
                boolean autoCross = row
                        ? childStyle.getHeight().isAuto() && !child.hasAttribute("height")
                        : childStyle.getWidth().isAuto() && !child.hasAttribute("width");
                if ("stretch".equals(align) && autoCross) {
                    childCross = Math.max(0.0F, crossSize - marginCrossStart - marginCrossEnd);
                    childCrossWithMargin = childCross + marginCrossStart + marginCrossEnd;
                }
                float crossPosition = switch (align) {
                    case "center" -> (crossSize - childCrossWithMargin) / 2.0F + marginCrossStart;
                    case "end" -> crossSize - childCrossWithMargin + marginCrossStart;
                    default -> marginCrossStart;
                };
                float childX = row ? content.x() + cursor + marginMainStart : content.x() + crossPosition;
                float childY = row ? content.y() + lineCrossCursor + crossPosition : content.y() + cursor + marginMainStart;
                UiLayoutBox childBox = new UiLayoutBox(
                        childX,
                        childY,
                        row ? childMain : childCross,
                        row ? childCross : childMain);
                result.add(layoutNode(child, nextAncestors, context, childBox, childBox.width(), childBox.height()));
                cursor += childMain + marginMainStart + marginMainEnd + effectiveGap;
            }
            if (wrap) {
                lineCrossCursor += maxCross + gap;
            }
        }
        return result;
    }

    private static boolean isVisible(UiNode node, UiComputedStyle style, UiRenderContext context) {
        String value = node.visibleExpression();
        if (value == null) {
            return true;
        }
        try {
            return context.evaluateBoolean(value, node, style, false);
        } catch (RuntimeException ignored) {
            return true;
        }
    }

    private Size measureNode(
            UiNode node,
            UiComputedStyle style,
            List<UiNode> ancestors,
            UiRenderContext context,
            float availableWidth,
            float availableHeight) {
        int localsDepth = context.localsDepth();
        context.pushLocals(node);
        try {
            return measureNodeInner(node, style, ancestors, context, availableWidth, availableHeight);
        } finally {
            context.restoreLocals(localsDepth);
        }
    }

    private Size measureNodeInner(
            UiNode node,
            UiComputedStyle style,
            List<UiNode> ancestors,
            UiRenderContext context,
            float availableWidth,
            float availableHeight) {
        if (node.hasDynamicAttributes()) {
            style = dynamicLength(node, style, context, "width");
            style = dynamicLength(node, style, context, "height");
            style = dynamicLength(node, style, context, "left");
            style = dynamicLength(node, style, context, "top");
            style = dynamicLength(node, style, context, "right");
            style = dynamicLength(node, style, context, "bottom");
            style = dynamicProperty(node, style, context, "display");
            style = dynamicProperty(node, style, context, "padding");
            style = dynamicProperty(node, style, context, "margin");
        }
        if (style.isDisplayNone() || !isVisible(node, style, context)) {
            return new Size(0.0F, 0.0F);
        }
        UiLayoutBox bound = boundBox(node, style, context);
        if (bound != null) {
            return new Size(bound.width(), bound.height());
        }
        float width = resolveWidth(style, availableWidth, null);
        float height = resolveHeight(style, availableHeight, null);
        if ("text".equals(node.type())) {
            McFont font = context.font();
            String text = textValue(node, style, context);
            if (font != null) {
                if (Float.isNaN(width)) {
                    width = font.width(text);
                }
                if (Float.isNaN(height)) {
                    height = font.lineHeight();
                    if (node.flag("wrap") && !Float.isNaN(width) && width > 0.0F) {
                        int lines = font.split(McText.literal(text), Math.max(1, Math.round(width))).size();
                        height = Math.max(1, lines) * font.lineHeight();
                    }
                }
            }
            return size(style, width, height, availableWidth, availableHeight);
        }
        if ("icon".equals(node.type())) {
            if (Float.isNaN(width)) {
                width = 12.0F;
            }
            if (Float.isNaN(height)) {
                height = 12.0F;
            }
            return size(style, width, height, availableWidth, availableHeight);
        }
        if ("progress".equals(node.type())) {
            if (Float.isNaN(width)) {
                width = 0.0F;
            }
            if (Float.isNaN(height)) {
                height = 4.0F;
            }
            return size(style, width, height, availableWidth, availableHeight);
        }
        if ("button".equals(node.type())) {
            McFont font = context.font();
            String text = textValue(node, style, context);
            UiEdges padding = style.getEdges("padding");
            float paddingWidth = padding.horizontal(availableWidth);
            float paddingHeight = padding.vertical(availableHeight);
            if (Float.isNaN(width)) {
                width = (font == null ? 0.0F : font.width(text)) + paddingWidth;
            }
            if (Float.isNaN(height)) {
                height = (font == null ? 0.0F : font.lineHeight()) + paddingHeight;
            }
            return size(style, width, height, availableWidth, availableHeight);
        }
        if (isLeaf(node)) {
            return size(style, width, height, availableWidth, availableHeight);
        }
        List<UiNode> nextAncestors = new ArrayList<>(ancestors.size() + 1);
        nextAncestors.addAll(ancestors);
        nextAncestors.add(node);
        UiEdges padding = style.getEdges("padding");
        float paddingWidth = padding.horizontal(availableWidth);
        float paddingHeight = padding.vertical(availableHeight);
        float contentAvailableWidth = Float.isNaN(width) ? Math.max(0.0F, availableWidth - paddingWidth) : Math.max(0.0F, width - paddingWidth);
        float contentAvailableHeight = Float.isNaN(height) ? Math.max(0.0F, availableHeight - paddingHeight) : Math.max(0.0F, height - paddingHeight);
        String direction = style.getFlexDirection();
        boolean row = "row".equals(direction) || "row-reverse".equals(direction);
        boolean wrap = row && "wrap".equals(style.getFlexWrap());
        float gap = style.getGap().resolve(row ? contentAvailableWidth : contentAvailableHeight);
        float totalMain = 0.0F;
        float maxCross = 0.0F;
        float wrapLineMain = 0.0F;
        float wrapLineCross = 0.0F;
        float wrapWidth = 0.0F;
        float wrapHeight = 0.0F;
        int wrapLines = 0;
        int count = 0;
        for (UiNode child : node.children()) {
            int childDepth = context.localsDepth();
            context.pushLocals(child);
            try {
                UiComputedStyle childStyle = context.resolveStyle(child, nextAncestors, UiState.EMPTY);
                childStyle = dynamicProperty(child, childStyle, context, "display");
                if (childStyle.isDisplayNone() || !isVisible(child, childStyle, context)
                        || child.hasAttribute("bounds") || isOutOfFlow(childStyle)) {
                    continue;
                }
                Size childSize = measureNode(child, childStyle, nextAncestors, context, contentAvailableWidth, contentAvailableHeight);
                UiEdges margin = childStyle.getEdges("margin");
                float marginWidth = margin.horizontal(contentAvailableWidth);
                float marginHeight = margin.vertical(contentAvailableHeight);
                if (row) {
                    float childMain = childSize.width() + marginWidth;
                    float childCross = childSize.height() + marginHeight;
                    if (wrap) {
                        float gapContribution = wrapLineMain > 0.0F ? gap : 0.0F;
                        if (wrapLineMain > 0.0F && wrapLineMain + gapContribution + childMain > contentAvailableWidth) {
                            wrapWidth = Math.max(wrapWidth, wrapLineMain);
                            wrapHeight += wrapLineCross + (wrapLines > 0 ? gap : 0.0F);
                            wrapLines++;
                            wrapLineMain = 0.0F;
                            wrapLineCross = 0.0F;
                            gapContribution = 0.0F;
                        }
                        wrapLineMain += gapContribution + childMain;
                        wrapLineCross = Math.max(wrapLineCross, childCross);
                    } else {
                        totalMain += childMain;
                        maxCross = Math.max(maxCross, childCross);
                    }
                } else {
                    totalMain += childSize.height() + marginHeight;
                    maxCross = Math.max(maxCross, childSize.width() + marginWidth);
                }
                count++;
            } finally {
                context.restoreLocals(childDepth);
            }
        }
        if (wrap) {
            if (wrapLineMain > 0.0F) {
                wrapWidth = Math.max(wrapWidth, wrapLineMain);
                wrapHeight += wrapLineCross + (wrapLines > 0 ? gap : 0.0F);
                wrapLines++;
            }
            totalMain = wrapWidth;
            maxCross = wrapHeight;
        }
        float contentWidth = row ? (wrap ? totalMain : totalMain + gap * Math.max(0, count - 1)) : maxCross;
        float contentHeight = row ? maxCross : totalMain + gap * Math.max(0, count - 1);
        if (Float.isNaN(width)) {
            width = contentWidth + paddingWidth;
        }
        if (Float.isNaN(height)) {
            height = contentHeight + paddingHeight;
        }
        return size(style, width, height, availableWidth, availableHeight);
    }

    private static UiComputedStyle dynamicProperty(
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
        String resolved = String.valueOf(value);
        return resolved.isBlank() ? style : style.with(property, resolved);
    }

    private static float minLength(UiComputedStyle style, String property, float parentSize) {
        UiLength min = "min-width".equals(property) ? style.getMinWidth() : style.getMinHeight();
        return min.isAuto() ? 0.0F : Math.max(0.0F, min.resolve(parentSize));
    }

    private static UiComputedStyle dynamicLength(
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
        String resolved = value instanceof Number number
                ? number.floatValue() + "px"
                : String.valueOf(value);
        return resolved.isBlank() ? style : style.with(property, resolved);
    }

    private static boolean isOutOfFlow(UiComputedStyle style) {
        String position = style.getPosition();
        return !"relative".equals(position) && !"static".equals(position);
    }

    private static boolean isLeaf(UiNode node) {
        if (node.children().isEmpty()) {
            return true;
        }
        return switch (node.type()) {
            case "text", "image", "button", "icon", "tooltip", "progress", "gradient", "scrollbar", "slider", "spacer" -> true;
            default -> false;
        };
    }

    private static UiLayoutBox boundBox(UiNode node, UiComputedStyle style, UiRenderContext context) {
        String expression = node.attribute("bounds");
        if (expression == null || expression.isBlank()) {
            return null;
        }
        Object value = context.evaluate(expression, node, style);
        if (value instanceof UiBounds bounds) {
            return new UiLayoutBox(bounds.left(), bounds.top(), bounds.width(), bounds.height());
        }
        if (value instanceof UiLayoutBox box) {
            return box;
        }
        return null;
    }

    private static Size size(UiComputedStyle style, float width, float height, float availableWidth, float availableHeight) {
        return new Size(
                constrainWidth(style, finite(width), availableWidth),
                constrainHeight(style, finite(height), availableHeight));
    }

    private static float constrainWidth(UiComputedStyle style, float width, float parentWidth) {
        if (Float.isNaN(width)) {
            return width;
        }
        UiLength max = style.getMaxWidth();
        if (!max.isAuto()) {
            width = Math.min(width, max.resolve(parentWidth));
        }
        UiLength min = style.getMinWidth();
        if (!min.isAuto()) {
            width = Math.max(width, min.resolve(parentWidth));
        }
        return Math.max(0.0F, width);
    }

    private static float constrainHeight(UiComputedStyle style, float height, float parentHeight) {
        if (Float.isNaN(height)) {
            return height;
        }
        UiLength max = style.getMaxHeight();
        if (!max.isAuto()) {
            height = Math.min(height, max.resolve(parentHeight));
        }
        UiLength min = style.getMinHeight();
        if (!min.isAuto()) {
            height = Math.max(height, min.resolve(parentHeight));
        }
        return Math.max(0.0F, height);
    }

    private static float resolveWidth(UiComputedStyle style, float parentWidth, Float forced) {
        if (forced != null) {
            return forced;
        }
        UiLength length = style.getWidth();
        return length.isAuto() ? Float.NaN : length.resolve(parentWidth);
    }

    private static float resolveHeight(UiComputedStyle style, float parentHeight, Float forced) {
        if (forced != null) {
            return forced;
        }
        UiLength length = style.getHeight();
        return length.isAuto() ? Float.NaN : length.resolve(parentHeight);
    }

    private static float finite(float value) {
        return Float.isNaN(value) || Float.isInfinite(value) ? 0.0F : Math.max(0.0F, value);
    }

    private static String textValue(UiNode node, UiComputedStyle style, UiRenderContext context) {
        String expression = node.attribute("text");
        if (expression == null) {
            return "";
        }
        Object value = context.evaluate(expression, node, style);
        if (value instanceof McText text) {
            return text.getString();
        }
        return value == null ? "" : String.valueOf(value);
    }

    private record Size(float width, float height) {
    }
}
