package com.chat.upgrade.ui.binding;

import com.chat.upgrade.ui.api.UiConfigException;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Open registry for binding functions. Functions may execute arbitrary Java code. */
public final class UiBindingRegistry {
    private final Map<String, UiBindingFunction> functions = new LinkedHashMap<>();

    public void register(String name, UiBindingFunction function) {
        if (name == null || name.isBlank() || function == null) {
            throw new IllegalArgumentException("binding name and function are required");
        }
        functions.put(name, function);
    }

    public boolean contains(String name) {
        return functions.containsKey(name);
    }

    public Object resolve(String name, UiBindingContext context, List<String> args) {
        UiBindingFunction function = functions.get(name);
        if (function == null) {
            throw new UiConfigException("unknown UI binding: " + name);
        }
        return function.resolve(context, args == null ? List.of() : args);
    }

    public Map<String, UiBindingFunction> functions() {
        return Collections.unmodifiableMap(functions);
    }
}
