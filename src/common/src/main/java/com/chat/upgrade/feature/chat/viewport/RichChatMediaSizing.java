package com.chat.upgrade.feature.chat.viewport;

import java.util.LinkedHashMap;
import java.util.Map;

import com.chat.upgrade.bootstrap.ChatClientConfigRuntime;
import com.chat.upgrade.feature.media.audio.AudioEntry;
import com.chat.upgrade.feature.media.audio.AudioLoader;
import com.chat.upgrade.feature.media.image.ImageEntry;
import com.chat.upgrade.feature.media.image.ImageLoader;
import com.chat.upgrade.feature.media.model.RichAttachment;
import com.chat.upgrade.feature.media.video.VideoEntry;
import com.chat.upgrade.feature.media.video.VideoLoader;
import com.chat.upgrade.ui.layout.UiBounds;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.layout.UiLayoutBox;
import com.chat.upgrade.ui.api.UiRuntime;

public final class RichChatMediaSizing {
    private RichChatMediaSizing() {
    }

    public static RichChatMediaBox measure(int maxWidth, int fallbackLineHeight, RichAttachment attachment) {
        int safeMaxWidth = Math.max(1, maxWidth);
        int safeLineHeight = Math.max(1, fallbackLineHeight);
        boolean compact = ChatClientConfigRuntime.uiPreferences().compactMediaCards();
        if (attachment == null || !attachment.hasRenderableUrl()) {
            return measured(
                    RichChatRenderNodeKind.ATTACHMENT_PENDING,
                    "media-card-pending",
                    runtime(safeMaxWidth, safeLineHeight));
        }
        String url = attachment.requireRenderableUrl();
        return switch (attachment.type()) {
            case IMAGE -> measureImage(safeMaxWidth, safeLineHeight, url);
            case AUDIO -> measureAudio(safeMaxWidth, safeLineHeight, url, compact);
            case VIDEO -> measureVideo(safeMaxWidth, safeLineHeight, url, compact);
        };
    }

    private static RichChatMediaBox measureImage(int maxWidth, int fallbackLineHeight, String url) {
        ImageEntry entry = ImageLoader.getIfPresent(url);
        if (entry != null && entry.getState() == ImageEntry.State.FAILED) {
            return failed(maxWidth, fallbackLineHeight, false);
        }
        if (entry != null && entry.isLoaded() && entry.getWidth() > 0 && entry.getHeight() > 0) {
            Map<String, String> runtime = runtime(maxWidth, fallbackLineHeight);
            runtime.put("--source-width", String.valueOf(entry.getWidth()));
            runtime.put("--source-height", String.valueOf(entry.getHeight()));
            return measured(RichChatRenderNodeKind.IMAGE, "media-card-image", runtime);
        }
        return measured(
                RichChatRenderNodeKind.IMAGE,
                "media-card-image-placeholder",
                runtime(maxWidth, fallbackLineHeight));
    }

    private static RichChatMediaBox measureAudio(
            int maxWidth,
            int fallbackLineHeight,
            String url,
            boolean compact) {
        AudioEntry entry = AudioLoader.getIfPresent(url);
        if (entry != null && entry.getState() == AudioEntry.State.FAILED) {
            return failed(maxWidth, fallbackLineHeight, true);
        }
        return measured(
                RichChatRenderNodeKind.AUDIO,
                compact ? "media-card-audio-compact" : "media-card-audio-full",
                runtime(maxWidth, fallbackLineHeight));
    }

    private static RichChatMediaBox measureVideo(
            int maxWidth,
            int fallbackLineHeight,
            String url,
            boolean compact) {
        VideoEntry entry = VideoLoader.getIfPresent(url);
        if (entry != null && entry.getState() == VideoEntry.State.FAILED) {
            return failed(maxWidth, fallbackLineHeight, true);
        }
        return measured(
                RichChatRenderNodeKind.VIDEO,
                compact ? "media-card-video-compact" : "media-card-video-full",
                runtime(maxWidth, fallbackLineHeight));
    }

    private static RichChatMediaBox failed(int maxWidth, int fallbackLineHeight, boolean playerCard) {
        return measured(
                RichChatRenderNodeKind.ATTACHMENT_FAILED,
                playerCard ? "media-card-failed-player" : "media-card-failed-image",
                runtime(maxWidth, fallbackLineHeight));
    }

    private static Map<String, String> runtime(int maxWidth, int fallbackLineHeight) {
        Map<String, String> runtime = new LinkedHashMap<>();
        runtime.put("--max-width", Math.max(1, maxWidth) + "px");
        runtime.put("--line-height", Math.max(1, fallbackLineHeight) + "px");
        return runtime;
    }

    private static RichChatMediaBox measured(
            RichChatRenderNodeKind kind,
            String id,
            Map<String, String> runtime) {
        UiLayoutBox box = UiRuntime.boundsOfExpanded(
                UiDocuments.CHAT_MEDIA_CARD,
                null,
                null,
                0,
                0,
                id,
                runtime,
                Map.of());
        UiBounds bounds = box == null ? UiBounds.ofSize(0, 0, 1, 1) : box.toBounds();
        return new RichChatMediaBox(kind, Math.max(1, bounds.width()), Math.max(1, bounds.height()));
    }
}
