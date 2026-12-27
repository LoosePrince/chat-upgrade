package com.chat.upgrade.ui.layout;

import com.chat.upgrade.ui.api.UiNode;
import com.chat.upgrade.ui.style.UiComputedStyle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class UiLayoutNode {
    private final UiNode node;
    private final UiComputedStyle style;
    private final UiLayoutBox box;
    private final List<UiLayoutNode> children;

    public UiLayoutNode(UiNode node, UiComputedStyle style, UiLayoutBox box, List<UiLayoutNode> children) {
        this.node = node;
        this.style = style;
        this.box = box == null ? UiLayoutBox.EMPTY : box;
        this.children = Collections.unmodifiableList(new ArrayList<>(children == null ? List.of() : children));
    }

    public UiNode node() {
        return node;
    }

    public UiComputedStyle style() {
        return style;
    }

    public UiLayoutBox box() {
        return box;
    }

    public List<UiLayoutNode> children() {
        return children;
    }
}
