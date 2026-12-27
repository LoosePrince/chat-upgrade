package com.chat.upgrade.ui.action;

import com.chat.upgrade.ui.api.UiNode;
import com.chat.upgrade.ui.api.UiPointerEvent;
import com.chat.upgrade.ui.api.UiRenderContext;
import com.chat.upgrade.ui.layout.UiLayoutBox;
import com.chat.upgrade.ui.style.UiComputedStyle;

import java.util.List;

public final class UiActionContext {
    private final UiRenderContext render;
    private final UiNode node;
    private final UiComputedStyle style;
    private final UiLayoutBox box;
    private final UiPointerEvent pointer;
    private final List<String> args;

    public UiActionContext(
            UiRenderContext render,
            UiNode node,
            UiComputedStyle style,
            UiLayoutBox box,
            UiPointerEvent pointer,
            List<String> args) {
        this.render = render;
        this.node = node;
        this.style = style;
        this.box = box;
        this.pointer = pointer;
        this.args = args == null ? List.of() : List.copyOf(args);
    }

    public UiRenderContext render() {
        return render;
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

    public UiPointerEvent pointer() {
        return pointer;
    }

    public List<String> args() {
        return args;
    }

    public Object variable(String name) {
        if (render != null) {
            return render.variable(node, name);
        }
        return node == null ? null : node.local(name);
    }
}
