package com.chat.upgrade.ui.layout;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.chat.upgrade.ui.api.UiDocument;
import com.chat.upgrade.ui.api.UiNode;
import com.chat.upgrade.ui.api.UiRenderContext;
import com.chat.upgrade.ui.api.UiState;

/** Expands {@code repeat="{items}"} nodes into concrete children before layout and rendering. */
public final class UiRepeatExpander {
    private UiRepeatExpander() {
    }

    public static UiDocument expand(UiDocument document, UiRenderContext context) {
        if (document == null || context == null) {
            return document;
        }
        if (!document.root().needsExpansion()) {
            return document;
        }
        List<UiNode> expanded = expandNode(document.root(), context);
        if (expanded.isEmpty()) {
            return document.withRoot(new UiNode("ui", document.id(), null, null, List.of(), document.source()));
        }
        UiNode root = expanded.get(0);
        return document.withRoot(root);
    }

    private static List<UiNode> expandNode(UiNode node, UiRenderContext context) {
        if (!node.needsExpansion()) {
            return List.of(node);
        }
        int depth = context.localsDepth();
        context.pushLocals(node);
        try {
            UiNode current = withDynamicClasses(node, context);
            String repeat = current.attribute("repeat");
            if (repeat == null || repeat.isBlank()) {
                return List.of(expandChildren(current, context));
            }
            Object value = context.evaluate(repeat, current, context.resolveStyle(current, List.of(), UiState.EMPTY));
            List<Item> items = items(value);
            if (items.isEmpty()) {
                return List.of();
            }
            Map<String, String> attributes = new LinkedHashMap<>(current.attributes());
            attributes.remove("repeat");
            String alias = attributes.remove("repeat-as");
            if (alias == null || alias.isBlank()) {
                alias = "item";
            }
            UiNode base = current.withAttributes(attributes);
            List<UiNode> result = new ArrayList<>(items.size());
            for (int index = 0; index < items.size(); index++) {
                Item item = items.get(index);
                Map<String, Object> locals = new LinkedHashMap<>();
                locals.put(alias, item.value());
                if (!"item".equals(alias)) {
                    locals.put("item", item.value());
                }
                locals.put(alias + "Index", index);
                locals.put("index", index);
                locals.put("count", items.size());
                locals.put("first", index == 0);
                locals.put("last", index == items.size() - 1);
                if (item.key() != null) {
                    locals.put("key", item.key());
                }
                UiNode clone = base.withLocals(locals);
                int itemDepth = context.localsDepth();
                context.pushLocals(clone);
                try {
                    result.add(expandChildren(withDynamicClasses(clone, context), context));
                } finally {
                    context.restoreLocals(itemDepth);
                }
            }
            return result;
        } finally {
            context.restoreLocals(depth);
        }
    }

    private static UiNode withDynamicClasses(UiNode node, UiRenderContext context) {
        String expression = node.dynamicAttribute("class");
        if (expression == null) {
            return node;
        }
        Object value = context.evaluate(expression, node, context.resolveStyle(node, List.of(), UiState.EMPTY));
        if (value == null) {
            return node;
        }
        Set<String> classes = null;
        String text = String.valueOf(value);
        int start = 0;
        for (int i = 0; i <= text.length(); i++) {
            if (i == text.length() || Character.isWhitespace(text.charAt(i))) {
                if (i > start) {
                    String part = text.substring(start, i);
                    if (!node.hasClass(part)) {
                        if (classes == null) {
                            classes = new LinkedHashSet<>(node.classes());
                        }
                        classes.add(part);
                    }
                }
                start = i + 1;
            }
        }
        return classes == null ? node : node.withClasses(classes);
    }

    private static UiNode expandChildren(UiNode node, UiRenderContext context) {
        if (node.children().isEmpty() || !node.needsExpansion()) {
            return node;
        }
        List<UiNode> children = null;
        int index = 0;
        for (UiNode child : node.children()) {
            List<UiNode> expanded = expandNode(child, context);
            boolean unchanged = expanded.size() == 1 && expanded.get(0) == child;
            if (children == null) {
                if (unchanged) {
                    index++;
                    continue;
                }
                children = new ArrayList<>(node.children().size());
                for (int i = 0; i < index; i++) {
                    children.add(node.children().get(i));
                }
            }
            children.addAll(expanded);
            index++;
        }
        if (children == null) {
            return node;
        }
        return node.withChildren(children);
    }

    private static List<Item> items(Object value) {
        if (value == null) {
            return List.of();
        }
        List<Item> result = new ArrayList<>();
        if (value instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                result.add(new Item(entry.getValue(), entry.getKey()));
            }
            return result;
        }
        if (value instanceof Iterable<?> iterable) {
            for (Object item : iterable) {
                result.add(new Item(item, null));
            }
            return result;
        }
        if (value.getClass().isArray()) {
            int length = Array.getLength(value);
            for (int index = 0; index < length; index++) {
                result.add(new Item(Array.get(value, index), null));
            }
            return result;
        }
        result.add(new Item(value, null));
        return result;
    }

    private record Item(Object value, Object key) {
    }
}
