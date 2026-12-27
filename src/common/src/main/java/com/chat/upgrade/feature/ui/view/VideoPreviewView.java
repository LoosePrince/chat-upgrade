package com.chat.upgrade.feature.ui.view;

import com.chat.upgrade.ui.binding.UiBindingContext;

import java.util.LinkedHashMap;
import java.util.Map;

import com.chat.upgrade.bootstrap.ChatUpgradeFormatters;
import com.chat.upgrade.feature.media.video.VideoEntry;
import com.chat.upgrade.feature.media.video.VideoLoader;
import com.chat.upgrade.feature.media.video.VideoPlayerService;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.feature.ui.UiAppearanceVariables;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceRuntime;
import com.chat.upgrade.feature.chat.viewport.RichChatMediaLayout;
import com.chat.upgrade.ui.render.UiTextureAtlas;
import com.chat.upgrade.feature.screen.VideoPreviewScreen;
import com.chat.upgrade.api.mc.client.McI18n;
import com.chat.upgrade.api.mc.client.McResourceId;
import com.chat.upgrade.api.mc.util.McUtil;

/** Config-driven video preview screen rendering. */
public final class VideoPreviewView {
    private VideoPreviewView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.action("video-preview.close", (context, args) -> {
            if (context.variable("screen") instanceof VideoPreviewScreen screen) {
                screen.onClose();
            }
        });
        registrar.action("video-preview.play", (context, args) -> {
            if (context.variable("screen") instanceof VideoPreviewScreen screen) {
                VideoPlayerService.toggle(screen.url);
            }
        });
        registrar.action("video-preview.seek", (context, args) -> {
            if (context.variable("screen") instanceof VideoPreviewScreen screen
                    && context.box() != null && context.box().width() > 0.0F) {
                double ratio = (context.pointer().x() - context.box().x()) / context.box().width();
                VideoPlayerService.seek(screen.url, Math.clamp(ratio, 0.0D, 1.0D));
            }
        });
        registrar.binding("videoPreviewTitle", (context, args) -> {
            VideoPreviewScreen screen = screen(context);
            return screen == null ? "" : RichChatMediaLayout.displayName(screen.nameHint, screen.url);
        });
        registrar.binding("videoPreviewMetadata", (context, args) -> {
            VideoPreviewScreen screen = screen(context);
            if (screen == null) {
                return "";
            }
            return McI18n.get(
                    "chatupgrade.screen.preview.metadata",
                    ChatUpgradeFormatters.formatBytes(entry(screen).getFetchedByteLength()),
                    screen.url);
        });
        registrar.binding("videoPreviewTexture", (context, args) -> texture(screen(context)));
        registrar.binding("videoPreviewTextureWidth", (context, args) -> textureWidth(entry(screen(context))));
        registrar.binding("videoPreviewTextureHeight", (context, args) -> textureHeight(entry(screen(context))));
        registrar.binding("videoPreviewImageVisible", (context, args) -> {
            VideoPreviewScreen screen = screen(context);
            return screen != null && entry(screen).getState() == VideoEntry.State.LOADED
                    && texture(screen) != null;
        });
        registrar.binding("videoPreviewMessage", (context, args) -> message(screen(context)));
        registrar.binding("videoPreviewMessageVisible", (context, args) -> !message(screen(context)).isBlank());
        registrar.binding("videoPreviewFailed", (context, args) -> failed(screen(context)));
        registrar.binding("videoPreviewPlayIcon", (context, args) -> {
            VideoPreviewScreen screen = screen(context);
            return screen != null && VideoPlayerService.isPlaying(screen.url)
                    ? UiTextureAtlas.Icon.PAUSE
                    : UiTextureAtlas.Icon.PLAY;
        });
        registrar.binding("videoPreviewPositionLabel", (context, args) -> {
            VideoPreviewScreen screen = screen(context);
            return screen == null ? "" : ChatUpgradeFormatters.formatMs(
                    Math.max(0L, VideoPlayerService.positionMs(screen.url)));
        });
        registrar.binding("videoPreviewDurationLabel", (context, args) -> {
            VideoPreviewScreen screen = screen(context);
            return screen == null ? "" : ChatUpgradeFormatters.formatMs(duration(screen));
        });
        registrar.binding("videoPreviewProgress", (context, args) -> {
            VideoPreviewScreen screen = screen(context);
            if (screen == null) {
                return 0.0D;
            }
            long total = duration(screen);
            if (total <= 0L) {
                return 0.0D;
            }
            return Math.clamp((double) Math.max(0L, VideoPlayerService.positionMs(screen.url)) / total, 0.0D, 1.0D);
        });
        registrar.surface(UiDocuments.VIDEO_PREVIEW, VideoPreviewView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        Object screenValue = context.variable("screen");
        if (context.graphics() == null || context.font() == null
                || !(screenValue instanceof VideoPreviewScreen screen)) {
            return false;
        }
        int width = context.variable("width") instanceof Number number ? number.intValue() : 0;
        int height = context.variable("height") instanceof Number number ? number.intValue() : 0;
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("screen", screen);
        variables.put("width", width);
        variables.put("height", height);
        return UiRegistry.INSTANCE.render(
                UiDocuments.VIDEO_PREVIEW,
                context.graphics(),
                context.font(),
                context.mouseX(),
                context.mouseY(),
                context.partialTick(),
                UiAppearanceVariables.of(ChatAppearanceRuntime.current()),
                variables);
    }

    private static VideoPreviewScreen screen(com.chat.upgrade.ui.binding.UiBindingContext context) {
        Object value = context.variable("screen");
        return value instanceof VideoPreviewScreen screen ? screen : null;
    }

    private static VideoEntry entry(VideoPreviewScreen screen) {
        return screen == null ? null : VideoLoader.getOrLoad(screen.url);
    }

    private static McResourceId texture(VideoPreviewScreen screen) {
        return screen == null ? null : VideoPlayerService.textureIdAtMillis(screen.url, McUtil.millis());
    }

    private static int textureWidth(VideoEntry entry) {
        return entry != null && entry.getRawWidth() > 0 ? entry.getRawWidth() : 16;
    }

    private static int textureHeight(VideoEntry entry) {
        return entry != null && entry.getRawHeight() > 0 ? entry.getRawHeight() : 16;
    }

    private static long duration(VideoPreviewScreen screen) {
        VideoEntry entry = entry(screen);
        long durationMs = VideoPlayerService.durationMs(screen.url);
        if (durationMs <= 0L && entry != null) {
            durationMs = entry.getDurationMs();
        }
        return Math.max(0L, durationMs);
    }

    private static String message(VideoPreviewScreen screen) {
        VideoEntry entry = entry(screen);
        if (entry == null) {
            return "";
        }
        if (entry.getState() == VideoEntry.State.LOADING) {
            return McI18n.get("chatupgrade.screen.video_preview.loading");
        }
        if (entry.getState() == VideoEntry.State.FAILED) {
            return McI18n.get("chatupgrade.screen.video_preview.failed");
        }
        if (texture(screen) == null) {
            return McI18n.get("chatupgrade.screen.video_preview.no_frame");
        }
        return "";
    }

    private static boolean failed(VideoPreviewScreen screen) {
        VideoEntry entry = entry(screen);
        return entry != null && (entry.getState() == VideoEntry.State.FAILED
                || (entry.getState() == VideoEntry.State.LOADED && texture(screen) == null));
    }
}
