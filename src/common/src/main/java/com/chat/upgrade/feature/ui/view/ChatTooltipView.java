package com.chat.upgrade.feature.ui.view;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.LinkedHashMap;
import java.util.Map;

import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.api.mc.text.McText;

/** Config-driven tooltip rendering. */
public final class ChatTooltipView {
    private ChatTooltipView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.binding("tooltipBounds", (context, args) -> {
            int x = context.variable("x") instanceof Number number ? number.intValue() : 0;
            int y = context.variable("y") instanceof Number number ? number.intValue() : 0;
            return UiBounds.ofSize(x, y, 0, 0);
        });
        registrar.binding("tooltipText", (context, args) -> {
            Object value = context.variable("text");
            return value instanceof McText text ? text : value == null ? null : McText.literal(String.valueOf(value));
        });
        registrar.surface(UiDocuments.CHAT_TOOLTIP, ChatTooltipView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        Object textValue = context.variable("text");
        McText text = textValue instanceof McText value
                ? value
                : textValue instanceof String value ? McText.literal(value) : null;
        if (context.graphics() == null || context.font() == null || text == null) {
            return false;
        }
        int x = context.variable("x") instanceof Number number ? number.intValue() : context.mouseX();
        int y = context.variable("y") instanceof Number number ? number.intValue() : context.mouseY();
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("text", text);
        variables.put("x", x);
        variables.put("y", y);
        return UiRegistry.INSTANCE.render(
                UiDocuments.CHAT_TOOLTIP,
                context.graphics(),
                context.font(),
                x,
                y,
                context.partialTick(),
                Map.of(),
                variables);
    }
}
