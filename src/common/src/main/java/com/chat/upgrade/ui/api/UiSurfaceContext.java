package com.chat.upgrade.ui.api;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.render.McGraphics;

/** Input passed to a registered UI surface renderer. */
public final class UiSurfaceContext {
    private final McGraphics graphics;
    private final McFont font;
    private final int mouseX;
    private final int mouseY;
    private final float partialTick;
    private final Map<String, Object> variables;
    private final Map<String, Object> variablesView;

    public UiSurfaceContext(
            McGraphics graphics,
            McFont font,
            int mouseX,
            int mouseY,
            float partialTick,
            Map<String, Object> variables) {
        this.graphics = graphics;
        this.font = font;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.partialTick = partialTick;
        this.variables = variables == null ? Map.of() : variables;
        this.variablesView = Collections.unmodifiableMap(this.variables);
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

    public Map<String, Object> variables() {
        return variablesView;
    }

    public Object variable(String name) {
        return variables.get(name);
    }

    public boolean hasVariable(String name) {
        return variables.containsKey(name);
    }
}
