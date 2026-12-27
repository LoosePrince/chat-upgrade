package com.chat.upgrade.ui.action;

import com.chat.upgrade.ui.api.UiConfigException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Open registry for UI actions. Handlers may execute arbitrary Java code. */
public final class UiActionRegistry {
    private final Map<String, UiActionHandler> handlers = new LinkedHashMap<>();

    public void register(String name, UiActionHandler handler) {
        if (name == null || name.isBlank() || handler == null) {
            throw new IllegalArgumentException("action name and handler are required");
        }
        handlers.put(name, handler);
    }

    public boolean contains(String name) {
        return handlers.containsKey(name);
    }

    public void execute(String action, String argsText, UiActionContext context) {
        if (action == null || action.isBlank()) {
            return;
        }
        UiActionHandler handler = handlers.get(action);
        if (handler == null) {
            throw new UiConfigException("unknown UI action: " + action);
        }
        handler.execute(context, parseArgs(argsText));
    }

    private static List<String> parseArgs(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        List<String> args = new ArrayList<>();
        for (String part : text.split(",")) {
            args.add(part.trim());
        }
        return args;
    }

    public Map<String, UiActionHandler> handlers() {
        return Collections.unmodifiableMap(handlers);
    }
}
