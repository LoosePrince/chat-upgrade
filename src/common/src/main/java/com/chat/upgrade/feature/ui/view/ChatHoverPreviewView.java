package com.chat.upgrade.feature.ui.view;

import com.chat.upgrade.ui.binding.UiBindingContext;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.LinkedHashMap;
import java.util.Map;

import com.chat.upgrade.feature.media.image.ImageEntry;
import com.chat.upgrade.feature.media.image.ImageLoader;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.api.mc.client.McResourceId;
import com.chat.upgrade.api.mc.util.McUtil;

/** Config-driven emoji hover preview rendering. */
public final class ChatHoverPreviewView {
    private ChatHoverPreviewView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.binding("previewBounds", (context, args) -> {
            Object value = context.variable("bounds");
            return value instanceof UiBounds bounds ? bounds : UiBounds.ofSize(0, 0, 1, 1);
        });
        registrar.binding("hoverPreviewFrameBounds", (context, args) -> {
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
        registrar.binding("hoverPreviewTexture", (context, args) -> {
            ImageEntry entry = entry(context);
            if (entry == null || entry.getState() != ImageEntry.State.LOADED) {
                return null;
            }
            return entry.isAnimated() ? entry.textureIdAtMillis(McUtil.millis()) : entry.getTextureId();
        });
        registrar.binding("hoverPreviewLoaded", (context, args) -> state(context) == ImageEntry.State.LOADED);
        registrar.binding("hoverPreviewLoading", (context, args) -> state(context) == ImageEntry.State.LOADING);
        registrar.binding("hoverPreviewFailed", (context, args) -> state(context) == ImageEntry.State.FAILED);
        registrar.surface(UiDocuments.CHAT_HOVER_PREVIEW, ChatHoverPreviewView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        Object urlValue = context.variable("url");
        Object boundsValue = context.variable("bounds");
        if (context.graphics() == null || context.font() == null
                || !(urlValue instanceof String url)
                || !(boundsValue instanceof UiBounds bounds)) {
            return false;
        }
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("url", url);
        variables.put("bounds", bounds);
        return UiRegistry.INSTANCE.render(
                UiDocuments.CHAT_HOVER_PREVIEW,
                context.graphics(),
                context.font(),
                context.mouseX(),
                context.mouseY(),
                context.partialTick(),
                Map.of(),
                variables);
    }

    private static ImageEntry entry(com.chat.upgrade.ui.binding.UiBindingContext context) {
        Object url = context.variable("url");
        return url instanceof String value ? ImageLoader.getOrLoad(value) : null;
    }

    private static ImageEntry.State state(com.chat.upgrade.ui.binding.UiBindingContext context) {
        ImageEntry entry = entry(context);
        return entry == null ? null : entry.getState();
    }
}
