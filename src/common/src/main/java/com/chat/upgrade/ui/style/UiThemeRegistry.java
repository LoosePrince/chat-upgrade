package com.chat.upgrade.ui.style;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Open registry for runtime CSS variables. */
public final class UiThemeRegistry {
    private final Map<String, String> variables = new LinkedHashMap<>();
    private final Map<String, String> variablesView = Collections.unmodifiableMap(variables);

    public void register(String name, String value) {
        if (name == null || name.isBlank() || value == null) {
            throw new IllegalArgumentException("theme variable name and value are required");
        }
        variables.put(name.startsWith("--") ? name : "--" + name, value);
    }

    public Map<String, String> variables() {
        return variablesView;
    }
}
