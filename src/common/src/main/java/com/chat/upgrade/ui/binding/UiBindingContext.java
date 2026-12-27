package com.chat.upgrade.ui.binding;

import com.chat.upgrade.ui.api.UiNode;
import com.chat.upgrade.ui.api.UiRenderContext;
import com.chat.upgrade.ui.style.UiComputedStyle;

import java.util.List;

public final class UiBindingContext {
    private final UiRenderContext render;
    private final UiNode node;
    private final UiComputedStyle style;
    private final List<String> args;

    public UiBindingContext(UiRenderContext render, UiNode node, UiComputedStyle style, List<String> args) {
        this(render, node, style, args, true);
    }

    private UiBindingContext(
            UiRenderContext render,
            UiNode node,
            UiComputedStyle style,
            List<String> args,
            boolean copyArgs) {
        this.render = render;
        this.node = node;
        this.style = style;
        this.args = args == null ? List.of() : copyArgs ? List.copyOf(args) : args;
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

    public List<String> args() {
        return args;
    }

    public String arg(int index) {
        return index >= 0 && index < args.size() ? args.get(index) : null;
    }

    public String arg(int index, String defaultValue) {
        String value = arg(index);
        return value == null ? defaultValue : value;
    }

    public Object variable(String name) {
        if (render != null) {
            return render.variable(node, name);
        }
        return node == null ? null : node.local(name);
    }

    public UiBindingContext withArgs(List<String> nextArgs) {
        return new UiBindingContext(render, node, style, nextArgs, false);
    }
}
