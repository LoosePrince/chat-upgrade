package com.chat.upgrade.ui.render;

import com.chat.upgrade.ui.style.UiPropertyAccess;

import java.util.List;
import java.util.Objects;

import com.chat.upgrade.api.mc.client.McI18n;
import com.chat.upgrade.api.mc.text.McText;
import com.chat.upgrade.ui.binding.UiBindingRegistry;
import com.chat.upgrade.ui.style.UiColorParser;

/** Built-in bindings available to every UI document. */
public final class UiBuiltins {
    private UiBuiltins() {
    }

    public static void register(UiBindingRegistry registry) {
        registry.register("i18n", (context, args) -> {
            if (args.isEmpty()) {
                return "";
            }
            Object[] converted = new Object[Math.max(0, args.size() - 1)];
            for (int i = 1; i < args.size(); i++) {
                String arg = args.get(i);
                converted[i - 1] = arg;
            }
            return McI18n.get(args.get(0), converted);
        });
        registry.register("var", (context, args) -> args.isEmpty() ? null : context.variable(args.get(0)));
        registry.register("prop", (context, args) -> {
            if (args.isEmpty()) {
                return null;
            }
            String path = args.get(0);
            int dot = path.indexOf('.');
            String head = dot < 0 ? path : path.substring(0, dot);
            Object local = context.variable(head);
            if (local != null) {
                return dot < 0 ? local : UiPropertyAccess.get(local, path.substring(dot + 1));
            }
            return UiPropertyAccess.get(context.render() == null ? null : context.render().variables(), path);
        });
        registry.register("item", (context, args) -> {
            Object item = context.variable("item");
            if (args.isEmpty()) {
                return item;
            }
            return UiPropertyAccess.get(item, args.get(0));
        });
        registry.register("index", (context, args) -> context.variable("index"));
        registry.register("count", (context, args) -> context.variable("count"));
        registry.register("first", (context, args) -> Boolean.TRUE.equals(context.variable("first")));
        registry.register("last", (context, args) -> Boolean.TRUE.equals(context.variable("last")));
        registry.register("hovered", (context, args) -> {
            Object item = context.render() == null ? null : context.render().variable("hoveredItem");
            if (args.isEmpty()) {
                return item;
            }
            return UiPropertyAccess.get(item, args.get(0));
        });
        registry.register("literal", (context, args) -> args.isEmpty() ? "" : args.get(0));
        registry.register("concat", (context, args) -> String.join("", args));
        registry.register("equals", (context, args) -> args.size() >= 2 && Objects.equals(args.get(0), args.get(1)));
        registry.register("not", (context, args) -> !truthy(args.isEmpty() ? null : args.get(0)));
        registry.register("if", (context, args) -> {
            boolean condition = truthy(args.isEmpty() ? null : args.get(0));
            if (condition) {
                return args.size() >= 2 ? args.get(1) : "";
            }
            return args.size() >= 3 ? args.get(2) : "";
        });
        registry.register("default", (context, args) -> {
            String value = args.isEmpty() ? null : args.get(0);
            return value == null || value.isBlank() ? (args.size() >= 2 ? args.get(1) : "") : value;
        });
        registry.register("color", (context, args) -> UiColorParser.parse(args.isEmpty() ? null : args.get(0), 0));
        registry.register("cssColor", (context, args) -> {
            if (args.isEmpty()) {
                return "";
            }
            try {
                return UiColorParser.toCss(Integer.parseInt(args.get(0).trim()));
            } catch (NumberFormatException ignored) {
                return "";
            }
        });
        registry.register("attr", (context, args) -> {
            if (args.isEmpty() || context.node() == null) {
                return null;
            }
            return context.node().attribute(args.get(0));
        });
        registry.register("flag", (context, args) -> {
            if (args.isEmpty() || context.node() == null) {
                return false;
            }
            return context.node().flag(args.get(0));
        });
        registry.register("style", (context, args) -> {
            if (args.isEmpty() || context.style() == null) {
                return null;
            }
            return context.style().get(args.get(0));
        });
        registry.register("text", (context, args) -> {
            if (args.isEmpty()) {
                return McText.empty();
            }
            return McText.translatable(args.get(0), args.subList(1, args.size()).toArray());
        });
    }

    private static boolean truthy(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof Number number) {
            return number.doubleValue() != 0.0D;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return false;
        }
        return switch (text.toLowerCase(java.util.Locale.ROOT)) {
            case "false", "0", "no", "off", "null" -> false;
            default -> true;
        };
    }
}
