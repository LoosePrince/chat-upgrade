package com.chat.upgrade.ui.style;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Reflective property path access used by the built-in {@code prop} binding. */
public final class UiPropertyAccess {
    private static final ConcurrentHashMap<Class<?>, ConcurrentHashMap<String, Accessor>> ACCESSORS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, String[]> PATHS = new ConcurrentHashMap<>();
    private static final Accessor NULL_ACCESSOR = target -> null;

    private UiPropertyAccess() {
    }

    public static Object get(Object target, String path) {
        if (target == null || path == null || path.isBlank()) {
            return null;
        }
        if (path.indexOf('.') < 0) {
            return read(target, path.trim());
        }
        String[] segments = PATHS.get(path);
        if (segments == null) {
            segments = path.split("\\.");
            PATHS.put(path, segments);
        }
        Object current = target;
        for (String segment : segments) {
            if (current == null) {
                return null;
            }
            current = read(current, segment.trim());
        }
        return current;
    }

    private static Object read(Object target, String name) {
        if (target instanceof Map<?, ?> map) {
            return map.get(name);
        }
        if (target instanceof List<?> list) {
            try {
                int index = Integer.parseInt(name);
                return index >= 0 && index < list.size() ? list.get(index) : null;
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        Class<?> type = target.getClass();
        ConcurrentHashMap<String, Accessor> byName = ACCESSORS.get(type);
        if (byName == null) {
            byName = new ConcurrentHashMap<>();
            ConcurrentHashMap<String, Accessor> existing = ACCESSORS.putIfAbsent(type, byName);
            if (existing != null) {
                byName = existing;
            }
        }
        Accessor accessor = byName.get(name);
        if (accessor == null) {
            accessor = resolveAccessor(type, name);
            byName.putIfAbsent(name, accessor);
        }
        return accessor.get(target);
    }

    private static Accessor resolveAccessor(Class<?> type, String name) {
        String capitalized = name.isEmpty() ? name : Character.toUpperCase(name.charAt(0)) + name.substring(1);
        String[] methodNames = { name, "get" + capitalized, "is" + capitalized };
        for (String methodName : methodNames) {
            try {
                Method method = type.getMethod(methodName);
                if (method.getParameterCount() == 0 && method.getReturnType() != void.class) {
                    return target -> {
                        try {
                            return method.invoke(target);
                        } catch (ReflectiveOperationException ignored) {
                            return null;
                        }
                    };
                }
            } catch (ReflectiveOperationException ignored) {
            }
        }
        String[] fieldNames = { name, "mc" };
        for (String fieldName : fieldNames) {
            try {
                Field field = type.getDeclaredField(fieldName);
                field.setAccessible(true);
                return target -> {
                    try {
                        return field.get(target);
                    } catch (ReflectiveOperationException ignored) {
                        return null;
                    }
                };
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return NULL_ACCESSOR;
    }

    @FunctionalInterface
    private interface Accessor {
        Object get(Object target);
    }

}
