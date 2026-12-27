package com.chat.upgrade.ui.style;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import com.chat.upgrade.ui.binding.UiBindingContext;
import com.chat.upgrade.ui.binding.UiBindingRegistry;

/** Evaluates {@code {binding}} and {@code {binding:arg1,arg2}} expressions. */
public final class UiExpression {
    private static final Object NOT_SINGLE = new Object();
    private static final BindingSpec EMPTY_SPEC = new BindingSpec("", null, null);
    private static final ConcurrentHashMap<String, Object> SINGLE_BINDING_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, BindingSpec> BINDING_CACHE = new ConcurrentHashMap<>();

    private UiExpression() {
    }

    public static Object evaluate(String expression, UiBindingContext context, UiBindingRegistry registry) {
        if (expression == null) {
            return null;
        }
        if (expression.indexOf('{') < 0) {
            return expression;
        }
        if (expression.charAt(0) == '{' && (expression.length() < 2 || expression.charAt(1) != '{')) {
            Object cached = SINGLE_BINDING_CACHE.get(expression);
            if (cached == null) {
                int close = findClosingBrace(expression, 1);
                if (close == expression.length() - 1) {
                    String body = expression.substring(1, close).trim();
                    cached = body.isEmpty() ? EMPTY_SPEC : bindingSpec(body);
                } else {
                    cached = NOT_SINGLE;
                }
                SINGLE_BINDING_CACHE.put(expression, cached);
            }
            if (cached != NOT_SINGLE) {
                return resolveSpec((BindingSpec) cached, context, registry);
            }
        }
        List<Object> parts = new ArrayList<>();
        StringBuilder literal = new StringBuilder();
        int index = 0;
        int length = expression.length();
        while (index < length) {
            char c = expression.charAt(index);
            if (c == '{') {
                if (index + 1 < length && expression.charAt(index + 1) == '{') {
                    literal.append('{');
                    index += 2;
                    continue;
                }
                if (literal.length() > 0) {
                    parts.add(literal.toString());
                    literal.setLength(0);
                }
                int close = findClosingBrace(expression, index + 1);
                if (close < 0) {
                    literal.append(expression.substring(index));
                    break;
                }
                String body = expression.substring(index + 1, close).trim();
                parts.add(resolveBinding(body, context, registry));
                index = close + 1;
            } else if (c == '}' && index + 1 < length && expression.charAt(index + 1) == '}') {
                literal.append('}');
                index += 2;
            } else {
                literal.append(c);
                index++;
            }
        }
        if (literal.length() > 0) {
            parts.add(literal.toString());
        }
        if (parts.size() == 1) {
            return parts.get(0);
        }
        StringBuilder out = new StringBuilder();
        for (Object part : parts) {
            if (part != null) {
                out.append(part);
            }
        }
        return out.toString();
    }

    public static String evaluateString(String expression, UiBindingContext context, UiBindingRegistry registry) {
        Object value = evaluate(expression, context, registry);
        return value == null ? "" : String.valueOf(value);
    }

    public static boolean evaluateBoolean(String expression, UiBindingContext context, UiBindingRegistry registry, boolean defaultValue) {
        Object value = evaluate(expression, context, registry);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return defaultValue;
        }
        return switch (text.toLowerCase(java.util.Locale.ROOT)) {
            case "true", "1", "yes", "on" -> true;
            case "false", "0", "no", "off" -> false;
            default -> defaultValue;
        };
    }

    private static Object resolveBinding(String body, UiBindingContext context, UiBindingRegistry registry) {
        if (body.isEmpty()) {
            return null;
        }
        return resolveSpec(bindingSpec(body), context, registry);
    }

    private static BindingSpec bindingSpec(String body) {
        BindingSpec spec = BINDING_CACHE.get(body);
        if (spec == null) {
            spec = parseBinding(body);
            BINDING_CACHE.put(body, spec);
        }
        return spec;
    }

    private static Object resolveSpec(BindingSpec spec, UiBindingContext context, UiBindingRegistry registry) {
        if (spec == EMPTY_SPEC) {
            return null;
        }
        if (spec.singleArgs != null) {
            return registry.resolve(spec.name, context.withArgs(spec.singleArgs), spec.singleArgs);
        }
        if (spec.rawArgs == null) {
            return registry.resolve(spec.name, context, List.of());
        }
        List<String> args = new ArrayList<>(spec.rawArgs.size());
        for (String raw : spec.rawArgs) {
            if (raw.indexOf('{') >= 0) {
                Object evaluated = evaluate(raw, context, registry);
                args.add(evaluated == null ? "" : String.valueOf(evaluated));
            } else {
                args.add(raw);
            }
        }
        return registry.resolve(spec.name, context.withArgs(args), args);
    }

    private static BindingSpec parseBinding(String body) {
        int colon = body.indexOf(':');
        if (colon < 0) {
            return new BindingSpec(body, null, null);
        }
        String name = body.substring(0, colon).trim();
        String rawText = body.substring(colon + 1);
        if (rawText.indexOf(',') < 0
                && rawText.indexOf('{') < 0
                && rawText.indexOf('"') < 0
                && rawText.indexOf('\'') < 0) {
            return new BindingSpec(name, List.of(rawText.trim()), null);
        }
        return new BindingSpec(name, null, parseArgs(rawText));
    }

    private record BindingSpec(String name, List<String> singleArgs, List<String> rawArgs) {
    }

    private static List<String> parseArgs(String text) {
        List<String> args = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        char quote = 0;
        int depth = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quote != 0) {
                if (c == quote && (i == 0 || text.charAt(i - 1) != '\\')) {
                    quote = 0;
                } else {
                    current.append(c);
                }
                continue;
            }
            if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '(') {
                depth++;
                current.append(c);
            } else if (c == ')') {
                depth = Math.max(0, depth - 1);
                current.append(c);
            } else if (c == ',' && depth == 0) {
                args.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        args.add(current.toString().trim());
        return args;
    }

    private static int findClosingBrace(String text, int from) {
        int depth = 0;
        char quote = 0;
        for (int i = from; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quote != 0) {
                if (c == quote && (i == 0 || text.charAt(i - 1) != '\\')) {
                    quote = 0;
                }
                continue;
            }
            if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '{') {
                depth++;
            } else if (c == '}') {
                if (depth == 0) {
                    return i;
                }
                depth--;
            }
        }
        return -1;
    }
}
