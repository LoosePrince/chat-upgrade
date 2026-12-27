package com.chat.upgrade.ui.api;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Open registry for custom UI node types. */
public final class UiNodeTypeRegistry {
    private final Map<String, UiNodeRenderer> renderers = new LinkedHashMap<>();

    public void register(String type, UiNodeRenderer renderer) {
        if (type == null || type.isBlank() || renderer == null) {
            throw new IllegalArgumentException("node type and renderer are required");
        }
        renderers.put(type, renderer);
    }

    public UiNodeRenderer renderer(String type) {
        return renderers.get(type);
    }

    public Map<String, UiNodeRenderer> renderers() {
        return Collections.unmodifiableMap(renderers);
    }
}
