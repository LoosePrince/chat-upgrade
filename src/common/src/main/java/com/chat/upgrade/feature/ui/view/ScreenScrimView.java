package com.chat.upgrade.feature.ui.view;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.LinkedHashMap;
import java.util.Map;

import com.chat.upgrade.ui.style.UiColorParser;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;

/** Config-driven full-screen scrim rendering. */
public final class ScreenScrimView {
    private ScreenScrimView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.binding("screenBounds", (context, args) -> {
            int width = context.variable("width") instanceof Number number ? number.intValue() : 0;
            int height = context.variable("height") instanceof Number number ? number.intValue() : 0;
            return UiBounds.ofSize(0, 0, width, height);
        });
        registrar.surface(UiDocuments.SCREEN_SCRIM, ScreenScrimView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        if (context.graphics() == null) {
            return false;
        }
        int width = context.variable("width") instanceof Number number ? number.intValue() : 0;
        int height = context.variable("height") instanceof Number number ? number.intValue() : 0;
        int color = context.variable("color") instanceof Number number ? number.intValue() : 0;
        if (width <= 0 || height <= 0) {
            return false;
        }
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("width", width);
        variables.put("height", height);
        return UiRegistry.INSTANCE.render(
                UiDocuments.SCREEN_SCRIM,
                context.graphics(),
                context.font(),
                context.mouseX(),
                context.mouseY(),
                context.partialTick(),
                Map.of("--scrim", UiColorParser.toCss(color)),
                variables);
    }
}
