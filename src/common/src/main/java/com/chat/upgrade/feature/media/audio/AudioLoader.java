package com.chat.upgrade.feature.media.audio;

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

public final class AudioLoader {
    private static final ConcurrentHashMap<String, AudioEntry> CACHE = new ConcurrentHashMap<>();

    private AudioLoader() {
    }

    public static void invalidateAudioCache() {
        CACHE.clear();
        AudioPlayerService.clearAll();
        RichChatViewport.invalidateAll();
    }

    public static AudioEntry getOrLoad(String url) {
        return CACHE.computeIfAbsent(url, u -> {
            AudioEntry e = new AudioEntry();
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
        AudioEntry entry = CACHE.computeIfAbsent(url, u -> new AudioEntry());
        int maxReceive = ChatUpgradeConfig.get().maxReceiveBytes;
        if (body.length > maxReceive) {
            ChatUpgrade.LOGGER.warn("chat-upgrade: audio bytes exceed limit ({}) for {}", maxReceive, url);
            markFailed(url, entry, MediaFailureKind.RESPONSE_BODY_TOO_LARGE);
            return;
        }
        entry.setTransferMetadata(body.length, contentType == null ? "unknown" : contentType, md5Hex);
        entry.setLoadPhase(AudioEntry.LoadPhase.DECODE);
        CompletableFuture.runAsync(() -> {
            if (!FfmpegNativeBootstrap.ensureReady()) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: audio runtime not ready for {}, FFmpeg natives unavailable", url);
                markFailed(url, entry, MediaFailureKind.UNSUPPORTED_FORMAT);
                return;
            }
            long durationMs;
            try {
                durationMs = AudioPlayerService.prepareAsync(url, body).join();
            } catch (Exception ex) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: unsupported audio {}: {}", url, rootCauseMessage(ex));
                markFailed(url, entry, MediaFailureKind.UNSUPPORTED_FORMAT);
                return;
            }
            entry.setLoaded(durationMs);
            notifyChanged(url);
        });
    }

    public static AudioEntry getIfPresent(String url) {
        return CACHE.get(url);
    }

    public static void failServerMediaRequest(String url, MediaFailureKind failureKind) {
        AudioEntry entry = CACHE.get(url);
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
        CACHE.remove(url);
        AudioPlayerService.stopAndRemove(url);
        notifyChanged(url);
        getOrLoad(url);
    }

    private static void startLoad(String url, AudioEntry entry) {
        if (ServerMediaClient.isServerMediaUrl(url)) {
            if (!ServerMediaClient.capability().enabled()) {
                markFailed(url, entry, MediaFailureKind.UNKNOWN);
                return;
            }
            ServerMediaClient.requestIfNeeded(url);
            return;
        }
        int maxReceive = ChatUpgradeConfig.get().maxReceiveBytes;
        CompletableFuture.supplyAsync(() -> MediaFetchSupport.fetch(url, 20, "audio", maxReceive))
                .thenAccept(payload -> {
            if (payload == null) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: audio fetch failed url={}", url);
                markFailed(url, entry, MediaFailureKind.UNKNOWN);
                return;
            }
            long declaredLength = payload.declaredLength();
            String contentType = payload.contentType();
            ChatUpgrade.LOGGER.info(
                    "chat-upgrade: audio fetch complete url={} contentType={} contentLength={} maxReceive={}",
                    url,
                    contentType,
                    declaredLength,
                    maxReceive);
            try {
                byte[] body = payload.body();
                entry.setTransferMetadata(body.length, contentType, payload.md5Hex());
                entry.setLoadPhase(AudioEntry.LoadPhase.DECODE);
                if (!FfmpegNativeBootstrap.ensureReady()) {
                    ChatUpgrade.LOGGER.warn("chat-upgrade: audio runtime not ready for {}, FFmpeg natives unavailable",
                            url);
                    markFailed(url, entry, MediaFailureKind.UNSUPPORTED_FORMAT);
                    return;
                }
                long durationMs;
                try {
                    durationMs = AudioPlayerService.prepareAsync(url, body).join();
                } catch (Exception ex) {
                    ChatUpgrade.LOGGER.warn("chat-upgrade: unsupported audio {}: {}", url, rootCauseMessage(ex));
                    markFailed(url, entry, MediaFailureKind.UNSUPPORTED_FORMAT);
                    return;
                }
                entry.setLoaded(durationMs);
                notifyChanged(url);
            } catch (Exception e) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: failed to decode audio {}: {}", url, e.getMessage());
                markFailed(url, entry, MediaFailureKind.UNKNOWN);
            }
        }).exceptionally(e -> {
            if (hasCause(e, MediaFetchSupport.ResponseBodyTooLarge.class)) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: audio body exceeds limit ({}) for {}", maxReceive, url);
                markFailed(url, entry, MediaFailureKind.RESPONSE_BODY_TOO_LARGE);
                return null;
            }
            ChatUpgrade.LOGGER.warn("chat-upgrade: audio load pipeline failed {}: {}", url, rootCauseMessage(e));
            markFailed(url, entry, MediaFailureKind.UNKNOWN);
            return null;
        });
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

    private static void markFailed(String url, AudioEntry entry, MediaFailureKind kind) {
        entry.setFailed(kind);
        notifyChanged(url);
    }

    private static void notifyCompatLayoutForUrl(String url) {
        if (!ChatUpgradeChatPipelineGate.isTakeoverMode()) {
            UpgradePhantomHudLayout.notifyAudioEntryChanged(url);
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
}
