package com.chat.upgrade.feature.ui.view;

import com.chat.upgrade.ui.binding.UiBindingContext;

import java.util.LinkedHashMap;
import java.util.Map;

import com.chat.upgrade.bootstrap.ChatUpgradeFormatters;
import com.chat.upgrade.feature.media.image.ImageEntry;
import com.chat.upgrade.feature.media.image.ImageLoader;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.feature.ui.UiAppearanceVariables;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceRuntime;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceSnapshot;
import com.chat.upgrade.feature.chat.viewport.RichChatMediaLayout;
import com.chat.upgrade.feature.screen.ImagePreviewScreen;
import com.chat.upgrade.api.mc.client.McI18n;
import com.chat.upgrade.api.mc.client.McResourceId;
import com.chat.upgrade.api.mc.util.McUtil;

/** Config-driven image preview screen rendering. */
public final class ImagePreviewView {
    private ImagePreviewView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.action("image-preview.close", (context, args) -> {
            if (context.variable("screen") instanceof ImagePreviewScreen screen) {
                screen.onClose();
            }
        });
        registrar.action("image-preview.zoom-in", (context, args) -> {
            if (context.variable("screen") instanceof ImagePreviewScreen screen) {
                screen.zoomIn();
            }
        });
        registrar.action("image-preview.zoom-out", (context, args) -> {
            if (context.variable("screen") instanceof ImagePreviewScreen screen) {
                screen.zoomOut();
            }
        });
        registrar.action("image-preview.rotate", (context, args) -> {
            if (context.variable("screen") instanceof ImagePreviewScreen screen) {
                screen.rotate();
            }
        });
        registrar.action("image-preview.reset", (context, args) -> {
            if (context.variable("screen") instanceof ImagePreviewScreen screen) {
                screen.resetTransform();
            }
        });
        registrar.binding("imagePreviewTitle", (context, args) -> {
            ImagePreviewScreen screen = screen(context);
            return screen == null ? "" : RichChatMediaLayout.displayName(screen.nameHint, screen.url);
        });
        registrar.binding("imagePreviewMetadata", (context, args) -> {
            ImagePreviewScreen screen = screen(context);
            if (screen == null) {
                return "";
            }
            return McI18n.get(
                    "chatupgrade.screen.preview.metadata",
                    ChatUpgradeFormatters.formatBytes(entry(screen).getFetchedByteLength()),
                    screen.url);
        });
        registrar.binding("imagePreviewTexture", (context, args) -> texture(screen(context)));
        registrar.binding("imagePreviewTextureWidth", (context, args) -> textureWidth(entry(screen(context))));
        registrar.binding("imagePreviewTextureHeight", (context, args) -> textureHeight(entry(screen(context))));
        registrar.binding("imagePreviewImageVisible", (context, args) -> {
            ImagePreviewScreen screen = screen(context);
            return screen != null && texture(screen) != null && validSize(entry(screen));
        });
        registrar.binding("imagePreviewMessage", (context, args) -> message(screen(context)));
        registrar.binding("imagePreviewMessageVisible", (context, args) -> !message(screen(context)).isBlank());
        registrar.binding("imagePreviewFailed", (context, args) -> failed(screen(context)));
        registrar.binding("imagePreviewHint", (context, args) -> {
            ImagePreviewScreen screen = screen(context);
            return screen == null ? "" : McI18n.get(
                    "chatupgrade.screen.image_preview.control_hint",
                    Math.round(screen.scale * 100.0F));
        });
        registrar.surface(UiDocuments.IMAGE_PREVIEW, ImagePreviewView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        Object screenValue = context.variable("screen");
        if (context.graphics() == null || context.font() == null
                || !(screenValue instanceof ImagePreviewScreen screen)) {
            return false;
        }
        int width = context.variable("width") instanceof Number number ? number.intValue() : 0;
        int height = context.variable("height") instanceof Number number ? number.intValue() : 0;
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("screen", screen);
        variables.put("width", width);
        variables.put("height", height);
        Map<String, String> runtime = new LinkedHashMap<>(UiAppearanceVariables.of(ChatAppearanceRuntime.current()));
        runtime.put("--image-zoom", String.valueOf(screen.scale));
        runtime.put("--image-rotation", String.valueOf(screen.rotationDeg));
        runtime.put("--image-pan-x", String.valueOf(screen.panX));
        runtime.put("--image-pan-y", String.valueOf(screen.panY));
        return UiRegistry.INSTANCE.render(
                UiDocuments.IMAGE_PREVIEW,
                context.graphics(),
                context.font(),
                context.mouseX(),
                context.mouseY(),
                context.partialTick(),
                runtime,
                variables);
    }

    private static ImagePreviewScreen screen(com.chat.upgrade.ui.binding.UiBindingContext context) {
        Object value = context.variable("screen");
        return value instanceof ImagePreviewScreen screen ? screen : null;
    }

    private static ImageEntry entry(ImagePreviewScreen screen) {
        return screen == null ? null : ImageLoader.getOrLoad(screen.url);
    }

    private static McResourceId texture(ImagePreviewScreen screen) {
        ImageEntry entry = entry(screen);
        if (entry == null || entry.getState() != ImageEntry.State.LOADED) {
            return null;
        }
        McResourceId textureId = entry.isAnimated()
                ? entry.textureIdAtMillis(McUtil.millis())
                : entry.getFullTextureId();
        if (!entry.isAnimated() && textureId == null) {
            textureId = entry.getTextureId();
        }
        return textureId;
    }

    private static int textureWidth(ImageEntry entry) {
        if (entry == null) {
            return 16;
        }
        int width = entry.isAnimated() ? entry.getTextureWidth() : entry.getFullTextureWidth();
        if (!entry.isAnimated() && width <= 0) {
            width = entry.getTextureWidth();
        }
        return width > 0 ? width : 16;
    }

    private static int textureHeight(ImageEntry entry) {
        if (entry == null) {
            return 16;
        }
        int height = entry.isAnimated() ? entry.getTextureHeight() : entry.getFullTextureHeight();
        if (!entry.isAnimated() && height <= 0) {
            height = entry.getTextureHeight();
        }
        return height > 0 ? height : 16;
    }

    private static boolean validSize(ImageEntry entry) {
        if (entry == null) {
            return false;
        }
        int texW = entry.isAnimated() ? entry.getTextureWidth() : entry.getFullTextureWidth();
        int texH = entry.isAnimated() ? entry.getTextureHeight() : entry.getFullTextureHeight();
        if (!entry.isAnimated() && (texW <= 0 || texH <= 0)) {
            texW = entry.getTextureWidth();
            texH = entry.getTextureHeight();
        }
        return texW > 0 && texH > 0;
    }

    private static String message(ImagePreviewScreen screen) {
        ImageEntry entry = entry(screen);
        if (entry == null) {
            return "";
        }
        if (entry.getState() != ImageEntry.State.LOADED) {
            return McI18n.get("chatupgrade.screen.image_preview.loading");
        }
        if (texture(screen) == null) {
            return McI18n.get("chatupgrade.screen.image_preview.texture_unavailable");
        }
        if (!validSize(entry)) {
            return McI18n.get("chatupgrade.screen.image_preview.invalid_size");
        }
        return "";
    }

    private static boolean failed(ImagePreviewScreen screen) {
        ImageEntry entry = entry(screen);
        return entry != null && entry.getState() == ImageEntry.State.LOADED
                && (texture(screen) == null || !validSize(entry));
    }
}
