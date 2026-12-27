package com.chat.upgrade.ui.layout;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public record UiLength(float value, Unit unit, String expression) {
    public enum Unit {
        PX,
        PERCENT,
        AUTO,
        EXPRESSION
    }

    public static final UiLength AUTO = new UiLength(0.0F, Unit.AUTO, null);
    public static final UiLength ZERO = new UiLength(0.0F, Unit.PX, null);
    private static final Map<String, Expr> EXPRESSION_CACHE = new ConcurrentHashMap<>();
    private static final int MAX_EXPRESSION_CACHE = 512;

    public UiLength(float value, Unit unit) {
        this(value, unit, null);
    }

    public static UiLength parse(String text, UiLength defaultValue) {
        if (text == null) {
            return defaultValue;
        }
        String value = text.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty()) {
            return defaultValue;
        }
        if ("auto".equals(value)) {
            return AUTO;
        }
        if (containsFunction(value)) {
            try {
                expression(value);
                return new UiLength(0.0F, Unit.EXPRESSION, value);
            } catch (RuntimeException ignored) {
                return defaultValue;
            }
        }
        try {
            if (value.endsWith("%")) {
                return new UiLength(Float.parseFloat(value.substring(0, value.length() - 1).trim()), Unit.PERCENT);
            }
            if (value.endsWith("px")) {
                return new UiLength(Float.parseFloat(value.substring(0, value.length() - 2).trim()), Unit.PX);
            }
            return new UiLength(Float.parseFloat(value), Unit.PX);
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    private static boolean containsFunction(String value) {
        return value.contains("calc(") || value.contains("min(") || value.contains("max(") || value.contains("clamp(");
    }

    public boolean isAuto() {
        return unit == Unit.AUTO;
    }

    public float resolve(float parentSize) {
        return switch (unit) {
            case PX -> value;
            case PERCENT -> parentSize * value / 100.0F;
            case AUTO -> Float.NaN;
            case EXPRESSION -> expression(expression).evaluate(parentSize);
        };
    }

    private static Expr expression(String text) {
        Expr cached = EXPRESSION_CACHE.get(text);
        if (cached != null) {
            return cached;
        }
        Expr parsed = new Parser(text).parseAll();
        if (EXPRESSION_CACHE.size() < MAX_EXPRESSION_CACHE) {
            EXPRESSION_CACHE.put(text, parsed);
        }
        return parsed;
    }

    private static final class Parser {
        private final String text;
        private int index;

        private Parser(String text) {
            this.text = text;
        }

        private Expr parseAll() {
            Expr expr = parseExpression();
            skipWhitespace();
            if (index != text.length()) {
                throw new IllegalArgumentException("unexpected token at " + index);
            }
            return expr;
        }

        private Expr parseExpression() {
            Expr left = parseTerm();
            while (true) {
                skipWhitespace();
                if (consume('+')) {
                    left = binary(left, parseTerm(), '+');
                } else if (consume('-')) {
                    left = binary(left, parseTerm(), '-');
                } else {
                    return left;
                }
            }
        }

        private Expr parseTerm() {
            Expr left = parseFactor();
            while (true) {
                skipWhitespace();
                if (consume('*')) {
                    left = binary(left, parseFactor(), '*');
                } else if (consume('/')) {
                    left = binary(left, parseFactor(), '/');
                } else {
                    return left;
                }
            }
        }

        private Expr parseFactor() {
            skipWhitespace();
            if (consume('+')) {
                return parseFactor();
            }
            if (consume('-')) {
                Expr inner = parseFactor();
                return parent -> -inner.evaluate(parent);
            }
            if (consume('(')) {
                Expr inner = parseExpression();
                skipWhitespace();
                if (!consume(')')) {
                    throw new IllegalArgumentException("missing )");
                }
                return inner;
            }
            if (index < text.length() && Character.isLetter(text.charAt(index))) {
                String name = readIdentifier();
                skipWhitespace();
                if (!consume('(')) {
                    throw new IllegalArgumentException("missing ( after " + name);
                }
                List<Expr> args = new ArrayList<>();
                skipWhitespace();
                if (!consume(')')) {
                    while (true) {
                        args.add(parseExpression());
                        skipWhitespace();
                        if (consume(')')) {
                            break;
                        }
                        if (!consume(',')) {
                            throw new IllegalArgumentException("missing , or )");
                        }
                    }
                }
                return function(name, args);
            }
            float number = readNumber();
            skipWhitespace();
            if (consume('%')) {
                return parent -> parent * number / 100.0F;
            }
            if (index + 1 < text.length() && text.charAt(index) == 'p' && text.charAt(index + 1) == 'x') {
                index += 2;
                return parent -> number;
            }
            return parent -> number;
        }

        private Expr function(String name, List<Expr> args) {
            return switch (name) {
                case "calc" -> {
                    if (args.size() != 1) {
                        throw new IllegalArgumentException("calc expects one argument");
                    }
                    yield args.get(0);
                }
                case "min" -> parent -> {
                    float result = Float.POSITIVE_INFINITY;
                    for (Expr arg : args) {
                        result = Math.min(result, arg.evaluate(parent));
                    }
                    return result;
                };
                case "max" -> parent -> {
                    float result = Float.NEGATIVE_INFINITY;
                    for (Expr arg : args) {
                        result = Math.max(result, arg.evaluate(parent));
                    }
                    return result;
                };
                case "clamp" -> {
                    if (args.size() != 3) {
                        throw new IllegalArgumentException("clamp expects three arguments");
                    }
                    yield parent -> {
                        float min = args.get(0).evaluate(parent);
                        float value = args.get(1).evaluate(parent);
                        float max = args.get(2).evaluate(parent);
                        return Math.max(min, Math.min(max, value));
                    };
                }
                default -> throw new IllegalArgumentException("unknown function " + name);
            };
        }

        private Expr binary(Expr left, Expr right, char operator) {
            return switch (operator) {
                case '+' -> parent -> left.evaluate(parent) + right.evaluate(parent);
                case '-' -> parent -> left.evaluate(parent) - right.evaluate(parent);
                case '*' -> parent -> left.evaluate(parent) * right.evaluate(parent);
                case '/' -> parent -> {
                    float divisor = right.evaluate(parent);
                    return divisor == 0.0F ? 0.0F : left.evaluate(parent) / divisor;
                };
                default -> throw new IllegalArgumentException("unknown operator " + operator);
            };
        }

        private String readIdentifier() {
            int start = index;
            while (index < text.length() && Character.isLetter(text.charAt(index))) {
                index++;
            }
            return text.substring(start, index);
        }

        private float readNumber() {
            int start = index;
            while (index < text.length() && (Character.isDigit(text.charAt(index)) || text.charAt(index) == '.')) {
                index++;
            }
            if (start == index) {
                throw new IllegalArgumentException("expected number at " + index);
            }
            return Float.parseFloat(text.substring(start, index));
        }

        private void skipWhitespace() {
            while (index < text.length() && Character.isWhitespace(text.charAt(index))) {
                index++;
            }
        }

        private boolean consume(char expected) {
            if (index < text.length() && text.charAt(index) == expected) {
                index++;
                return true;
            }
            return false;
        }
    }

    @FunctionalInterface
    private interface Expr {
        float evaluate(float parentSize);
    }
}
