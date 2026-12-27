package com.chat.upgrade.feature.chat.viewport;

import java.util.LinkedHashMap;
import java.util.Map;

import com.chat.upgrade.ui.layout.UiBounds;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.layout.UiLayoutBox;
import com.chat.upgrade.ui.api.UiRuntime;
import com.chat.upgrade.api.mc.text.McFont;

/** Media-card geometry resolved from the declarative media-card layout document. */
public final class RichChatMediaLayout {
    private RichChatMediaLayout() {
    }

    public static String displayName(String resourceName, String url) {
        if (resourceName != null && !resourceName.isBlank()) {
            return resourceName.trim();
        }
        String safeUrl = url == null ? "" : url;
        int slash = Math.max(safeUrl.lastIndexOf('/'), safeUrl.lastIndexOf('\\'));
        String base = slash >= 0 && slash + 1 < safeUrl.length()
                ? safeUrl.substring(slash + 1)
                : safeUrl;
        return base.isBlank() ? "—" : base;
    }

    public static int audioHeight(boolean compact) {
        Map<String, String> runtime = new LinkedHashMap<>();
        runtime.put("--max-width", "9999px");
        return box(compact ? "media-card-audio-compact" : "media-card-audio-full", null, runtime, Map.of()).height();
    }

    public static int videoHeight(boolean compact) {
        Map<String, String> runtime = new LinkedHashMap<>();
        runtime.put("--max-width", "9999px");
        return box(compact ? "media-card-video-compact" : "media-card-video-full", null, runtime, Map.of()).height();
    }

    public static AudioGeometry audio(UiBounds bounds, boolean compact) {
        String prefix = compact ? "audio-compact" : "audio-full";
        Map<String, String> runtime = cardRuntime(bounds);
        Map<String, Object> variables = Map.of("compact", compact);
        UiBounds empty = UiBounds.ofSize(0, 0, 0, 0);
        return new AudioGeometry(
                bounds,
                box(prefix + "-title", null, runtime, variables),
                box(prefix + "-play", null, runtime, variables),
                compact ? empty : box(prefix + "-loop", null, runtime, variables),
                compact ? empty : box(prefix + "-open", null, runtime, variables),
                box(prefix + "-popout", null, runtime, variables),
                box(prefix + "-progress", null, runtime, variables),
                compact ? empty : box(prefix + "-current", null, runtime, variables),
                compact ? box(prefix + "-duration", null, runtime, variables) : empty);
    }

    public static VideoGeometry video(
            UiBounds bounds,
            McFont font,
            long positionMs,
            long durationMs,
            int rawWidth,
            int rawHeight,
            boolean compact) {
        String prefix = compact ? "video-compact" : "video-full";
        Map<String, String> runtime = cardRuntime(bounds);
        runtime.put("--raw-width", String.valueOf(Math.max(1, rawWidth)));
        runtime.put("--raw-height", String.valueOf(Math.max(1, rawHeight)));
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("positionMs", positionMs);
        variables.put("durationMs", durationMs);
        variables.put("compact", compact);
        return new VideoGeometry(
                bounds,
                box(prefix + "-preview", font, runtime, variables),
                box(prefix + "-frame", font, runtime, variables),
                box(prefix + "-title", font, runtime, variables),
                box(prefix + "-open", font, runtime, variables),
                box(prefix + "-play", font, runtime, variables),
                box(prefix + "-progress", font, runtime, variables),
                box(prefix + "-left-time", font, runtime, variables),
                box(prefix + "-right-time", font, runtime, variables),
                box(prefix + "-title-scrim", font, runtime, variables),
                box(prefix + "-controls-scrim", font, runtime, variables));
    }

    private static Map<String, String> cardRuntime(UiBounds bounds) {
        Map<String, String> runtime = new LinkedHashMap<>();
        runtime.put("--card-left", bounds.left() + "px");
        runtime.put("--card-top", bounds.top() + "px");
        runtime.put("--card-width", bounds.width() + "px");
        runtime.put("--card-height", bounds.height() + "px");
        return runtime;
    }

    private static UiBounds box(
            String id,
            McFont font,
            Map<String, String> runtime,
            Map<String, Object> variables) {
        UiLayoutBox box = UiRuntime.boundsOfExpanded(
                UiDocuments.CHAT_MEDIA_CARD,
                null,
                font,
                0,
                0,
                id,
                runtime,
                variables);
        return box == null ? UiBounds.ofSize(0, 0, 0, 0) : box.toBounds();
    }

    public record AudioGeometry(
            UiBounds card,
            UiBounds title,
            UiBounds play,
            UiBounds loop,
            UiBounds open,
            UiBounds popout,
            UiBounds progress,
            UiBounds currentTime,
            UiBounds durationTime) {
    }

    public record VideoGeometry(
            UiBounds card,
            UiBounds preview,
            UiBounds frame,
            UiBounds title,
            UiBounds open,
            UiBounds play,
            UiBounds progress,
            UiBounds leftTime,
            UiBounds rightTime,
            UiBounds titleScrim,
            UiBounds controlsScrim) {
    }
}
