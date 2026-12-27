package com.chat.upgrade.feature.ui.view;

import java.util.LinkedHashMap;
import java.util.Map;

import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.api.mc.text.McFont;

/** Config-driven voice shortcut prompt rendering. */
public final class VoiceShortcutPromptView {
    private VoiceShortcutPromptView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.binding("voicePromptText", (context, args) -> {
            Object value = context.variable("text");
            return value == null ? "" : String.valueOf(value);
        });
        registrar.surface(UiDocuments.VOICE_SHORTCUT_PROMPT, VoiceShortcutPromptView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        McFont font = context.font();
        Object textValue = context.variable("text");
        if (context.graphics() == null || font == null || !(textValue instanceof String text) || text.isBlank()) {
            return false;
        }
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("text", text);
        return UiRegistry.INSTANCE.render(
                UiDocuments.VOICE_SHORTCUT_PROMPT,
                context.graphics(),
                font,
                context.mouseX(),
                context.mouseY(),
                context.partialTick(),
                Map.of(),
                variables);
    }
}
