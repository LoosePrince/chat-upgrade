package com.chat.upgrade.feature.ui.view;

import com.chat.upgrade.ui.binding.UiBindingContext;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.LinkedHashMap;
import java.util.Map;

import com.chat.upgrade.feature.media.image.ImageEntry;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.api.mc.client.McResourceId;
import com.chat.upgrade.api.mc.util.McUtil;

/** Config-driven inline image hover preview rendering. */
public final class ChatInlineImagePreviewView {
    private ChatInlineImagePreviewView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.binding("previewBounds", (context, args) -> {
            Object value = context.variable("bounds");
            return value instanceof UiBounds bounds ? bounds : UiBounds.ofSize(0, 0, 1, 1);
        });
        registrar.binding("inlinePreviewFrameBounds", (context, args) -> {
            Object value = context.variable("bounds");
            if (!(value instanceof UiBounds bounds)) {
                return UiBounds.ofSize(0, 0, 0, 0);
            }
            return new UiBounds(
                    bounds.left() - 1,
                    bounds.top() - 1,
                    bounds.right() + 1,
                    bounds.bottom() + 1);
        });
        registrar.binding("inlinePreviewTexture", (context, args) -> {
            ImageEntry entry = entry(context);
            if (entry == null || entry.getState() != ImageEntry.State.LOADED) {
                return null;
            }
            return entry.isAnimated() ? entry.textureIdAtMillis(McUtil.millis()) : entry.getTextureId();
        });
        registrar.binding("inlinePreviewLoaded", (context, args) -> state(context) == ImageEntry.State.LOADED);
        registrar.binding("inlinePreviewLoading", (context, args) -> state(context) == ImageEntry.State.LOADING);
        registrar.binding("inlinePreviewFailed", (context, args) -> state(context) == ImageEntry.State.FAILED);
        registrar.surface(UiDocuments.CHAT_INLINE_IMAGE_PREVIEW, ChatInlineImagePreviewView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        Object entryValue = context.variable("entry");
        Object boundsValue = context.variable("bounds");
        if (context.graphics() == null || context.font() == null
                || !(entryValue instanceof ImageEntry entry)
                || !(boundsValue instanceof UiBounds bounds)) {
            return false;
        }
        float opacity = context.variable("opacity") instanceof Number number ? number.floatValue() : 1.0F;
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("entry", entry);
        variables.put("bounds", bounds);
        variables.put("opacity", opacity);
        return UiRegistry.INSTANCE.render(
                UiDocuments.CHAT_INLINE_IMAGE_PREVIEW,
                context.graphics(),
                context.font(),
                context.mouseX(),
                context.mouseY(),
                context.partialTick(),
                Map.of("--inline-preview-opacity", String.valueOf(Math.min(1.0F, opacity + 0.1F))),
                variables);
    }

    private static ImageEntry entry(com.chat.upgrade.ui.binding.UiBindingContext context) {
        Object value = context.variable("entry");
        return value instanceof ImageEntry entry ? entry : null;
    }

    private static ImageEntry.State state(com.chat.upgrade.ui.binding.UiBindingContext context) {
        ImageEntry entry = entry(context);
        return entry == null ? null : entry.getState();
    }
}
