package com.chat.upgrade.feature.media.video;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import com.chat.upgrade.ChatUpgrade;
import com.chat.upgrade.bootstrap.ChatUpgradeConfig;
import com.chat.upgrade.feature.media.MediaFetchSupport;
import com.chat.upgrade.feature.media.model.MediaFailureKind;
import com.chat.upgrade.feature.net.servermedia.ServerMediaClient;
import com.chat.upgrade.feature.media.plugin.FfmpegNativeBootstrap;
import com.chat.upgrade.feature.chat.ChatUpgradeChatPipelineGate;
import com.chat.upgrade.feature.chat.UpgradePhantomHudLayout;
import com.chat.upgrade.feature.chat.viewport.RichChatViewport;

import com.chat.upgrade.api.mc.client.McClient;

public final class VideoLoader {
    private static final int VIDEO_PREVIEW_HEIGHT = 63;
    private static final int MAX_PREVIEW_WIDTH = 320;
    private static final ConcurrentHashMap<String, VideoEntry> CACHE = new ConcurrentHashMap<>();

    private VideoLoader() {
    }

    public static void invalidateVideoCache() {
        for (String url : CACHE.keySet()) {
            VideoPlayerService.remove(url);
        }
        CACHE.clear();
        RichChatViewport.invalidateAll();
    }

    public static VideoEntry getOrLoad(String url) {
        return CACHE.computeIfAbsent(url, u -> {
            VideoEntry e = new VideoEntry();
            startLoad(u, e);
            return e;
        });
    }

    /**
     * Completes a load from an already-available payload (e.g. resolved via server packets).
     * The cache key is still the provided {@code url}.
     */
    public static void loadFromBytes(String url, byte[] body, String contentType, String md5Hex) {
        if (url == null || url.isBlank() || body == null) {
            return;
        }
        VideoEntry entry = CACHE.computeIfAbsent(url, u -> new VideoEntry());
        int maxReceive = ChatUpgradeConfig.get().maxReceiveBytes;
        if (body.length > maxReceive) {
            ChatUpgrade.LOGGER.warn("chat-upgrade: video bytes exceed limit ({}) for {}", maxReceive, url);
            markFailed(url, entry, MediaFailureKind.RESPONSE_BODY_TOO_LARGE);
            return;
        }
        entry.setTransferMetadata(body.length, contentType == null ? "unknown" : contentType, md5Hex);
        entry.setLoadPhase(VideoEntry.LoadPhase.DECODE);
        CompletableFuture.runAsync(() -> {
            if (!FfmpegNativeBootstrap.ensureReady()) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: video runtime not ready for {}, FFmpeg natives unavailable", url);
                markFailed(url, entry, MediaFailureKind.DECODER_UNAVAILABLE);
                return;
            }
            VideoPlayerService.Prepared meta;
            try {
                meta = VideoPlayerService.prepare(url, body);
            } catch (Exception ex) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: failed to decode video {}: {}", url, ex.getMessage());
                markFailed(url, entry, decodeFailure(ex));
                return;
            }
            PreviewLayout layout = computePreviewLayout(meta.rawWidth(), meta.rawHeight());
            entry.setLoaded(meta.durationMs(), meta.rawWidth(), meta.rawHeight(), layout.displayW(), layout.displayH());
            notifyChanged(url);
        });
    }

    public static VideoEntry getIfPresent(String url) {
        return CACHE.get(url);
    }

    public static void failServerMediaRequest(String url, MediaFailureKind failureKind) {
        VideoEntry entry = CACHE.get(url);
        if (entry != null) {
            markFailed(url, entry, failureKind);
        }
    }

    public static void forceReload(String url) {
        if (url == null || url.isBlank()) {
            return;
        }
        if (ServerMediaClient.isServerMediaUrl(url)) {
            ServerMediaClient.forgetRequestForUrl(url);
        }
        VideoPlayerService.remove(url);
        CACHE.remove(url);
        notifyChanged(url);
        getOrLoad(url);
    }

    private static void startLoad(String url, VideoEntry entry) {
        if (ServerMediaClient.isServerMediaUrl(url)) {
            if (!ServerMediaClient.capability().enabled()) {
                markFailed(url, entry, MediaFailureKind.UNKNOWN);
                return;
            }
            ServerMediaClient.requestIfNeeded(url);
            return;
        }
        int maxReceive = ChatUpgradeConfig.get().maxReceiveBytes;
        CompletableFuture.supplyAsync(() -> MediaFetchSupport.fetch(url, 20, "video", maxReceive))
                .thenAccept(payload -> {
            if (payload == null) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: video fetch failed url={}", url);
                markFailed(url, entry, MediaFailureKind.UNKNOWN);
                return;
            }
            long declaredLength = payload.declaredLength();
            String contentType = payload.contentType();
            ChatUpgrade.LOGGER.info(
                    "chat-upgrade: video fetch complete url={} contentType={} contentLength={} maxReceive={}",
                    url,
                    contentType,
                    declaredLength,
                    maxReceive);
            try {
                if (!FfmpegNativeBootstrap.ensureReady()) {
                    ChatUpgrade.LOGGER.warn("chat-upgrade: video runtime not ready for {}, FFmpeg natives unavailable",
                            url);
                    markFailed(url, entry, MediaFailureKind.DECODER_UNAVAILABLE);
                    return;
                }
                byte[] body = payload.body();
                entry.setTransferMetadata(body.length, contentType, payload.md5Hex());
                entry.setLoadPhase(VideoEntry.LoadPhase.DECODE);
                VideoPlayerService.Prepared meta;
                try {
                    meta = VideoPlayerService.prepare(url, body);
                } catch (Exception ex) {
                    ChatUpgrade.LOGGER.warn("chat-upgrade: unsupported video {}: {}", url, ex.getMessage());
                    markFailed(url, entry, MediaFailureKind.DECODER_UNAVAILABLE);
                    return;
                }
                PreviewLayout layout = computePreviewLayout(meta.rawWidth(), meta.rawHeight());
                entry.setLoaded(meta.durationMs(), meta.rawWidth(), meta.rawHeight(), layout.displayW(),
                        layout.displayH());
                notifyChanged(url);
            } catch (Exception e) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: failed to decode video {}: {}", url, e.getMessage());
                markFailed(url, entry, MediaFailureKind.UNKNOWN);
            }
        }).exceptionally(e -> {
            if (hasCause(e, MediaFetchSupport.ResponseBodyTooLarge.class)) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: video body exceeds limit ({}) for {}", maxReceive, url);
                markFailed(url, entry, MediaFailureKind.RESPONSE_BODY_TOO_LARGE);
                return null;
            }
            ChatUpgrade.LOGGER.warn("chat-upgrade: video load pipeline failed {}: {}", url, rootCauseMessage(e));
            markFailed(url, entry, MediaFailureKind.UNKNOWN);
            return null;
        });
    }

    private static MediaFailureKind decodeFailure(Exception failure) {
        String message = rootCauseMessage(failure).toLowerCase(java.util.Locale.ROOT);
        return message.contains("no decoder") || message.contains("unsupported")
                ? MediaFailureKind.UNSUPPORTED_FORMAT
                : MediaFailureKind.INVALID_FILE;
    }

    private static boolean hasCause(Throwable failure, Class<? extends Throwable> type) {
        Throwable cause = failure;
        while (cause != null) {
            if (type.isInstance(cause)) {
                return true;
            }
            Throwable next = cause.getCause();
            if (next == cause) {
                break;
            }
            cause = next;
        }
        return false;
    }

    private static String rootCauseMessage(Throwable failure) {
        Throwable cause = failure;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        String message = cause.getMessage();
        return message == null || message.isBlank() ? cause.getClass().getSimpleName() : message;
    }

    private static void markFailed(String url, VideoEntry entry, MediaFailureKind kind) {
        entry.setFailed(kind);
        VideoPlayerService.remove(url);
        notifyChanged(url);
    }

    private static void notifyCompatLayoutForUrl(String url) {
        if (!ChatUpgradeChatPipelineGate.isTakeoverMode()) {
            UpgradePhantomHudLayout.notifyVideoEntryChanged(url);
        }
    }

    private static void notifyChanged(String url) {
        McClient mc = McClient.getInstance();
        if (mc == null) {
            RichChatViewport.invalidateMedia(url);
            return;
        }
        mc.execute(() -> {
            notifyCompatLayoutForUrl(url);
            RichChatViewport.invalidateMedia(url);
        });
    }

    private static PreviewLayout computePreviewLayout(int rawW, int rawH) {
        if (rawW <= 0 || rawH <= 0) {
            return new PreviewLayout(VIDEO_PREVIEW_HEIGHT, VIDEO_PREVIEW_HEIGHT);
        }
        double scale = (double) VIDEO_PREVIEW_HEIGHT / rawH;
        int displayW = (int) Math.min(rawW * scale, MAX_PREVIEW_WIDTH);
        int displayH = VIDEO_PREVIEW_HEIGHT;

        if ((double) rawW / rawH > (double) MAX_PREVIEW_WIDTH / VIDEO_PREVIEW_HEIGHT) {
            scale = (double) MAX_PREVIEW_WIDTH / rawW;
            displayW = MAX_PREVIEW_WIDTH;
            displayH = (int) (rawH * scale);
        }
        return new PreviewLayout(Math.max(1, displayW), Math.max(1, displayH));
    }

    private record PreviewLayout(int displayW, int displayH) {
    }

}
