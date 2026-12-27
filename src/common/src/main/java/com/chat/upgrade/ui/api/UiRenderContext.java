package com.chat.upgrade.ui.api;

import com.chat.upgrade.ui.action.UiActionContext;
import com.chat.upgrade.ui.action.UiActionRegistry;
import com.chat.upgrade.ui.binding.UiBindingContext;
import com.chat.upgrade.ui.binding.UiBindingRegistry;
import com.chat.upgrade.ui.layout.UiLayoutBox;
import com.chat.upgrade.ui.layout.UiLayoutEngine;
import com.chat.upgrade.ui.layout.UiLayoutNode;
import com.chat.upgrade.ui.style.UiComputedStyle;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.render.McGraphics;
import com.chat.upgrade.ui.style.UiExpression;
import com.chat.upgrade.ui.render.UiRenderer;
import com.chat.upgrade.ui.style.UiStyleResolver;

public final class UiRenderContext {
    private final McGraphics graphics;
    private final McFont font;
    private final int mouseX;
    private final int mouseY;
    private final float partialTick;
    private final UiDocument document;
    private final UiStyleResolver styleResolver;
    private final UiBindingRegistry bindingRegistry;
    private final UiActionRegistry actionRegistry;
    private final UiNodeTypeRegistry nodeTypeRegistry;
    private final UiLayoutEngine layoutEngine;
    private final UiRenderer renderer;
    private final UiPointerEvent pointer;
    private final Map<String, Object> variables = new LinkedHashMap<>();
    private final Map<String, Object> variablesView = Collections.unmodifiableMap(variables);
    private final java.util.ArrayList<Map<String, Object>> localsStack = new java.util.ArrayList<>();
    private final java.util.IdentityHashMap<UiNode, StyleCacheEntry> styleCache = new java.util.IdentityHashMap<>();
    private UiNode lastBindingNode;
    private UiComputedStyle lastBindingStyle;
    private UiBindingContext lastBindingContext;

    public UiRenderContext(
            McGraphics graphics,
            McFont font,
            int mouseX,
            int mouseY,
            float partialTick,
            UiDocument document,
            UiStyleResolver styleResolver,
            UiBindingRegistry bindingRegistry,
            UiActionRegistry actionRegistry,
            UiNodeTypeRegistry nodeTypeRegistry,
            UiLayoutEngine layoutEngine,
            UiRenderer renderer,
            UiPointerEvent pointer) {
        this.graphics = graphics;
        this.font = font;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.partialTick = partialTick;
        this.document = document;
        this.styleResolver = styleResolver;
        this.bindingRegistry = bindingRegistry;
        this.actionRegistry = actionRegistry;
        this.nodeTypeRegistry = nodeTypeRegistry;
        this.layoutEngine = layoutEngine;
        this.renderer = renderer;
        this.pointer = pointer;
    }

    public McGraphics graphics() {
        return graphics;
    }

    public McFont font() {
        return font;
    }

    public int mouseX() {
        return mouseX;
    }

    public int mouseY() {
        return mouseY;
    }

    public float partialTick() {
        return partialTick;
    }

    public UiDocument document() {
        return document;
    }

    public UiStyleResolver styleResolver() {
        return styleResolver;
    }

    public UiBindingRegistry bindingRegistry() {
        return bindingRegistry;
    }

    public UiActionRegistry actionRegistry() {
        return actionRegistry;
    }

    public UiNodeTypeRegistry nodeTypeRegistry() {
        return nodeTypeRegistry;
    }

    public UiLayoutEngine layoutEngine() {
        return layoutEngine;
    }

    public UiRenderer renderer() {
        return renderer;
    }

    public UiPointerEvent pointer() {
        return pointer;
    }

    public Map<String, Object> variables() {
        return variablesView;
    }

    public Object variable(String name) {
        for (int i = localsStack.size() - 1; i >= 0; i--) {
            Object local = localsStack.get(i).get(name);
            if (local != null) {
                return local;
            }
        }
        return variables.get(name);
    }

    public Object variable(UiNode node, String name) {
        for (int i = localsStack.size() - 1; i >= 0; i--) {
            Object local = localsStack.get(i).get(name);
            if (local != null) {
                return local;
            }
        }
        if (node != null) {
            Object local = node.local(name);
            if (local != null) {
                return local;
            }
        }
        return variables.get(name);
    }

    public int localsDepth() {
        return localsStack.size();
    }

    public void pushLocals(UiNode node) {
        if (node == null) {
            return;
        }
        Map<String, Object> locals = node.locals();
        if (!locals.isEmpty()) {
            localsStack.add(locals);
        }
    }

    public void restoreLocals(int depth) {
        while (localsStack.size() > depth) {
            localsStack.remove(localsStack.size() - 1);
        }
    }

    public void putVariable(String name, Object value) {
        if (name == null || name.isBlank()) {
            return;
        }
        if (value == null) {
            variables.remove(name);
        } else {
            variables.put(name, value);
        }
    }

    public UiComputedStyle resolveStyle(UiNode node, List<UiNode> ancestors, UiState state) {
        if (node == null) {
            return styleResolver.resolve(null, ancestors, state);
        }
        List<UiNode> safeAncestors = ancestors == null ? List.of() : ancestors;
        UiState safeState = state == null ? UiState.EMPTY : state;
        StyleCacheEntry entry = styleCache.get(node);
        for (; entry != null; entry = entry.next) {
            if ((entry.state == safeState || entry.state.equals(safeState))
                    && sameAncestors(entry.ancestorOrigins, safeAncestors)) {
                return entry.style;
            }
        }
        UiComputedStyle style = styleResolver.resolve(node, safeAncestors, safeState);
        StyleCacheEntry next = new StyleCacheEntry(safeState, ancestorOrigins(safeAncestors), style);
        next.next = styleCache.get(node);
        styleCache.put(node, next);
        return style;
    }

    private static UiNode[] ancestorOrigins(List<UiNode> ancestors) {
        if (ancestors.isEmpty()) {
            return new UiNode[0];
        }
        UiNode[] origins = new UiNode[ancestors.size()];
        for (int i = 0; i < origins.length; i++) {
            origins[i] = ancestors.get(i).origin();
        }
        return origins;
    }

    private static boolean sameAncestors(UiNode[] origins, List<UiNode> ancestors) {
        if (origins.length != ancestors.size()) {
            return false;
        }
        for (int i = 0; i < origins.length; i++) {
            if (origins[i] != ancestors.get(i).origin()) {
                return false;
            }
        }
        return true;
    }

    private static final class StyleCacheEntry {
        private final UiState state;
        private final UiNode[] ancestorOrigins;
        private final UiComputedStyle style;
        private StyleCacheEntry next;

        private StyleCacheEntry(UiState state, UiNode[] ancestorOrigins, UiComputedStyle style) {
            this.state = state;
            this.ancestorOrigins = ancestorOrigins;
            this.style = style;
        }
    }

    public Object evaluate(String expression, UiNode node, UiComputedStyle style) {
        if (expression == null) {
            return null;
        }
        if (expression.indexOf('{') < 0) {
            return expression;
        }
        return UiExpression.evaluate(expression, bindingContext(node, style), bindingRegistry);
    }

    public String evaluateString(String expression, UiNode node, UiComputedStyle style) {
        Object value = evaluate(expression, node, style);
        return value == null ? "" : String.valueOf(value);
    }

    public boolean evaluateBoolean(String expression, UiNode node, UiComputedStyle style, boolean defaultValue) {
        if (expression == null) {
            return defaultValue;
        }
        if (expression.indexOf('{') < 0) {
            String text = expression.trim();
            if (text.isEmpty()) {
                return defaultValue;
            }
            return switch (text.toLowerCase(Locale.ROOT)) {
                case "true", "1", "yes", "on" -> true;
                case "false", "0", "no", "off" -> false;
                default -> defaultValue;
            };
        }
        return UiExpression.evaluateBoolean(
                expression,
                bindingContext(node, style),
                bindingRegistry,
                defaultValue);
    }

    private UiBindingContext bindingContext(UiNode node, UiComputedStyle style) {
        if (node == lastBindingNode && style == lastBindingStyle && lastBindingContext != null) {
            return lastBindingContext;
        }
        UiBindingContext context = new UiBindingContext(this, node, style, List.of());
        lastBindingNode = node;
        lastBindingStyle = style;
        lastBindingContext = context;
        return context;
    }

    public void renderChildren(UiLayoutNode layoutNode, List<UiNode> ancestors, UiState state) {
        if (renderer != null) {
            renderer.renderChildren(layoutNode, this, ancestors, state);
        }
    }

    public void executeAction(String action, String args, UiNode node, UiComputedStyle style, UiLayoutBox box) {
        executeAction(action, args, node, style, box, pointer);
    }

    public void executeAction(
            String action,
            String args,
            UiNode node,
            UiComputedStyle style,
            UiLayoutBox box,
            UiPointerEvent event) {
        if (action == null || action.isBlank()) {
            return;
        }
        actionRegistry.execute(
                action,
                args,
                new UiActionContext(this, node, style, box, event == null ? pointer : event, List.of()));
    }
}
