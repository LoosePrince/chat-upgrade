package com.chat.upgrade.feature.media.image;

import java.util.ArrayList;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import javax.imageio.ImageIO;

import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.ChatUpgrade;
import com.chat.upgrade.bootstrap.ChatUpgradeConfig;
import com.chat.upgrade.feature.emoji.EmojiImageCache;
import com.chat.upgrade.feature.media.MediaFetchSupport;
import com.chat.upgrade.feature.media.model.MediaFailureKind;
import com.chat.upgrade.feature.net.servermedia.ServerMediaClient;
import com.chat.upgrade.feature.chat.ChatUpgradeChatPipelineGate;
import com.chat.upgrade.feature.chat.UpgradePhantomHudLayout;
import com.chat.upgrade.feature.chat.viewport.RichChatViewport;
import com.chat.upgrade.api.mc.render.McTextures;
import com.chat.upgrade.api.mc.render.McImage;
import com.chat.upgrade.api.mc.client.McWindow;

import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.client.McResourceId;

public final class ImageLoader {
    static {
        ImageIO.scanForPlugins();
    }

    // Preview region: PHANTOM_COUNT lines × 9px/line
    public static final int PHANTOM_COUNT = 6;
    public static final int PREVIEW_HEIGHT = PHANTOM_COUNT * 9;
    public static final int MAX_PREVIEW_WIDTH = 320;

    /**
     * Extra multiplier on top of {@linkplain #previewTexelsPerGuiPixel(McWindow)
     * logical→framebuffer density}:
     * texture is still blitted into the same MC-unit rectangle, but holds more
     * texels for sharper minification.
     */
    public static final int PREVIEW_SUPER_SAMPLING = 2;

    /** Hard cap so huge remote images do not blow VRAM (long edge). */
    private static final int MAX_TEXTURE_DIMENSION = 1024;
    /** Full preview texture cap for popup preview screen (static images). */
    private static final int MAX_FULL_TEXTURE_DIMENSION = 4096;

    private static final ConcurrentHashMap<String, ImageEntry> CACHE = new ConcurrentHashMap<>();
    private static final AtomicInteger TEXTURE_COUNTER = new AtomicInteger(0);

    private ImageLoader() {
    }

    /**
     * How many framebuffer pixels correspond to one horizontal GUI unit (and
     * similarly vertical).
     * Layout stays in MC units; texture resolution tracks this so ~one texel can
     * cover one physical pixel under the quad.
     */
    public static double previewTexelsPerGuiPixelX(McWindow window) {
        int sw = window.guiScaledWidth();
        return sw <= 0 ? 1.0 : (double) window.width() / sw;
    }

    public static double previewTexelsPerGuiPixelY(McWindow window) {
        int sh = window.guiScaledHeight();
        return sh <= 0 ? 1.0 : (double) window.height() / sh;
    }

    /**
     * Releases loaded chat-image textures. Failed entries remain cached as a stable
     * negative result; only an explicit reload starts another request.
     */
    public static void invalidateTextureCache() {
        McClient mc = McClient.getInstance();
        if (mc == null)
            return;
        CACHE.entrySet().removeIf(entry -> {
            ImageEntry image = entry.getValue();
            if (!image.isLoaded()) {
                return false;
            }
            image.forEachRegisteredTexture(McTextures::release);
            ServerMediaClient.forgetRequestForUrl(entry.getKey());
            return true;
        });
        clearCompatLayoutRegistrations();
        RichChatViewport.invalidateAll();
    }

    public static void clearRuntimeCache() {
        McClient mc = McClient.getInstance();
        if (mc != null) {
            for (ImageEntry image : new ArrayList<>(CACHE.values())) {
                if (image.isLoaded()) {
                    image.forEachRegisteredTexture(McTextures::release);
                }
            }
        }
        CACHE.clear();
        clearCompatLayoutRegistrations();
        RichChatViewport.invalidateAll();
    }

    /**
     * Returns the cached entry and starts a load only when the URL has no prior
     * result. Failed entries are retained until {@link #forceReload(String)}.
     */
    public static ImageEntry getOrLoad(String url) {
        return CACHE.computeIfAbsent(url, u -> {
            ImageEntry entry = new ImageEntry();
            startLoad(u, entry);
            return entry;
        });
    }

    /**
     * Completes a load from an already-available payload (e.g. resolved via server packets).
     * The cache key is still the provided {@code url}.
     */
    public static void loadFromBytes(String url, byte[] body, String contentType, @Nullable String md5Hex) {
        if (url == null || url.isBlank() || body == null) {
            return;
        }
        ImageEntry entry = CACHE.computeIfAbsent(url, u -> new ImageEntry());
        ChatUpgrade.LOGGER.info(
                "chat-upgrade: image loadFromBytes url={} bytes={} contentType={}",
                url, body.length, contentType == null ? "unknown" : contentType);
        entry.setTransferMetadata(body.length, contentType == null ? "unknown" : contentType, md5Hex);
        entry.setLoadPhase(ImageEntry.LoadPhase.DECODE);
        CompletableFuture.runAsync(() -> {
            try {
                decodeAndSchedule(url, entry, body, true);
            } catch (Throwable t) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: failed to decode image {} from bytes: {} [{}]",
                        url, t.getMessage(), t.getClass().getName());
                markFailed(url, entry);
            }
        }).exceptionally(t -> {
            ChatUpgrade.LOGGER.warn("chat-upgrade: async decode pipeline crashed for {}: {}",
                    url, t.getMessage());
            markFailed(url, entry);
            return null;
        });
    }

    /**
     * Returns the cached entry without starting a load, or null.
     */
    public static ImageEntry getIfPresent(String url) {
        return CACHE.get(url);
    }

    public static void failServerMediaRequest(String url, MediaFailureKind failureKind) {
        ImageEntry entry = CACHE.get(url);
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
        McClient mc = McClient.getInstance();
        ImageEntry existing = CACHE.remove(url);
        if (mc != null && existing != null && existing.isLoaded()) {
            existing.forEachRegisteredTexture(McTextures::release);
        }
        clearCompatLayoutRegistrations();
        getOrLoad(url);
    }

    private static void startLoad(String url, ImageEntry entry) {
        if (EmojiImageCache.isEmojiLoaderUrl(url)) {
            startEmojiLoad(url, entry);
            return;
        }
        if (ServerMediaClient.isServerMediaUrl(url)) {
            if (!ServerMediaClient.capability().enabled()) {
                markFailed(url, entry);
                return;
            }
            ServerMediaClient.requestIfNeeded(url);
            return;
        }
        int maxReceive = ChatUpgradeConfig.get().maxReceiveBytes;
        CompletableFuture.supplyAsync(() -> MediaFetchSupport.fetch(url, 15, "image", maxReceive))
                .thenAccept(payload -> {
            if (payload == null) {
                markFailed(url, entry);
                return;
            }
            try {
                byte[] body = payload.body();
                String contentType = payload.contentType();
                int declaredLen = payload.declaredLength();
                int byteLen = body.length;
                if (declaredLen >= 0 && declaredLen != byteLen) {
                    ChatUpgrade.LOGGER.debug(
                            "chat-upgrade: Content-Length {} differs from body {} for {}",
                            declaredLen, byteLen, url);
                }
                String md5Hex = payload.md5Hex();
                entry.setTransferMetadata(byteLen, contentType, md5Hex);
                entry.setLoadPhase(ImageEntry.LoadPhase.DECODE);
                decodeAndSchedule(url, entry, body, false);
            } catch (Throwable t) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: failed to decode image {}: {} [{}]",
                        url, t.getMessage(), t.getClass().getName());
                markFailed(url, entry);
            }
        }).exceptionally(e -> {
            if (hasCause(e, MediaFetchSupport.ResponseBodyTooLarge.class)) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: image body exceeds limit ({}) for {}", maxReceive, url);
                markFailedOversize(url, entry);
                return null;
            }
            ChatUpgrade.LOGGER.warn("chat-upgrade: unexpected error loading {}: {}", url, rootCauseMessage(e));
            markFailed(url, entry);
            return null;
        });
    }

    private static void startEmojiLoad(String url, ImageEntry entry) {
        CompletableFuture.supplyAsync(() -> {
            try {
                return EmojiImageCache.readOrDownload(url, ChatUpgradeConfig.get().maxReceiveBytes);
            } catch (MediaFetchSupport.ResponseBodyTooLarge e) {
                throw e;
            } catch (Exception e) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: failed to read emoji image cache {}: {}", url, e.getMessage());
                return Optional.<EmojiImageCache.CachedPayload>empty();
            }
        }).thenAccept(payloadOpt -> {
            if (payloadOpt.isEmpty()) {
                markFailed(url, entry);
                return;
            }
            EmojiImageCache.CachedPayload payload = payloadOpt.get();
            byte[] body = payload.body();
            entry.setTransferMetadata(body.length, payload.contentType(), payload.md5Hex());
            entry.setLoadPhase(ImageEntry.LoadPhase.DECODE);
            try {
                decodeAndSchedule(url, entry, body, false);
            } catch (Throwable t) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: failed to decode emoji image {}: {} [{}]",
                        url, t.getMessage(), t.getClass().getName());
                markFailed(url, entry);
            }
        }).exceptionally(e -> {
            if (hasCause(e, MediaFetchSupport.ResponseBodyTooLarge.class)) {
                markFailedOversize(url, entry);
            } else {
                ChatUpgrade.LOGGER.warn("chat-upgrade: unexpected error loading emoji image {}: {}", url,
                        rootCauseMessage(e));
                markFailed(url, entry);
            }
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

    private static void decodeAndSchedule(String url, ImageEntry entry, byte[] body, boolean logRasterSuccess)
            throws Exception {
        ImagePayloadPolicy.validate(body);
        Optional<AnimatedDecodeResult> animatedOpt = GifAnimatedDecoder.tryDecode(body);
        if (animatedOpt.isEmpty()) {
            animatedOpt = WebpAnimatedDecoder.tryDecode(body);
        }
        if (animatedOpt.isEmpty()) {
            animatedOpt = ApngAnimatedDecoder.tryDecode(body);
        }
        if (animatedOpt.isPresent()) {
            AnimatedDecodeResult r = animatedOpt.get();
            ChatUpgrade.LOGGER.info("chat-upgrade: animated decode ok for {} (frames={})", url, r.frames().length);
            scheduleAnimatedTextureRegistration(url, entry, r.frames(), r.delayMs());
            return;
        }
        McImage img = RasterImageDecoder.decode(body);
        if (logRasterSuccess) {
            ChatUpgrade.LOGGER.info("chat-upgrade: raster decode ok for {} ({}x{}, format={})",
                    url, img.getWidth(), img.getHeight(), img.formatName());
        }
        scheduleTextureRegistration(url, entry, img);
    }

    private static void notifyCompatLayoutForUrl(String url) {
        if (!ChatUpgradeChatPipelineGate.isTakeoverMode()) {
            UpgradePhantomHudLayout.notifyUrlEntryChanged(url);
        }
    }

    private static void clearCompatLayoutRegistrations() {
        if (!ChatUpgradeChatPipelineGate.isTakeoverMode()) {
            UpgradePhantomHudLayout.clearLayoutRegistrations();
        }
    }

    private static void markFailed(String url, ImageEntry entry) {
        markFailed(url, entry, MediaFailureKind.UNKNOWN);
    }

    private static void markFailedOversize(String url, ImageEntry entry) {
        markFailed(url, entry, MediaFailureKind.RESPONSE_BODY_TOO_LARGE);
    }

    private static void markFailed(String url, ImageEntry entry, MediaFailureKind kind) {
        entry.setFailed(kind);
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

    private record PreviewLayout(int displayW, int displayH, int texW, int texH) {
    }

    private static @Nullable PreviewLayout computePreviewLayout(McWindow window, int rawW, int rawH) {
        if (rawH == 0) {
            return null;
        }
        double scale = (double) PREVIEW_HEIGHT / rawH;
        int displayW = (int) Math.min(rawW * scale, MAX_PREVIEW_WIDTH);
        int displayH = PREVIEW_HEIGHT;

        if (rawW > 0 && (double) rawW / rawH > (double) MAX_PREVIEW_WIDTH / PREVIEW_HEIGHT) {
            scale = (double) MAX_PREVIEW_WIDTH / rawW;
            displayW = MAX_PREVIEW_WIDTH;
            displayH = (int) (rawH * scale);
        }

        double pxX = previewTexelsPerGuiPixelX(window);
        double pxY = previewTexelsPerGuiPixelY(window);
        int texW = (int) Math.ceil(displayW * pxX * PREVIEW_SUPER_SAMPLING);
        int texH = (int) Math.ceil(displayH * pxY * PREVIEW_SUPER_SAMPLING);
        if (texW > MAX_TEXTURE_DIMENSION || texH > MAX_TEXTURE_DIMENSION) {
            double shrink = Math.min(
                    (double) MAX_TEXTURE_DIMENSION / texW,
                    (double) MAX_TEXTURE_DIMENSION / texH);
            texW = Math.max(1, (int) (texW * shrink));
            texH = Math.max(1, (int) (texH * shrink));
        }
        return new PreviewLayout(displayW, displayH, texW, texH);
    }

    private static int[] computeFullTextureSize(int rawW, int rawH) {
        int fullW = Math.max(1, rawW);
        int fullH = Math.max(1, rawH);
        if (fullW <= MAX_FULL_TEXTURE_DIMENSION && fullH <= MAX_FULL_TEXTURE_DIMENSION) {
            return new int[] { fullW, fullH };
        }
        double shrink = Math.min(
                (double) MAX_FULL_TEXTURE_DIMENSION / fullW,
                (double) MAX_FULL_TEXTURE_DIMENSION / fullH);
        fullW = Math.max(1, (int) Math.floor(fullW * shrink));
        fullH = Math.max(1, (int) Math.floor(fullH * shrink));
        return new int[] { fullW, fullH };
    }

    private static void closeNativeImages(@Nullable McImage[] frames) {
        if (frames == null) {
            return;
        }
        for (McImage ni : frames) {
            if (ni != null) {
                try {
                    ni.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static void scheduleAnimatedTextureRegistration(
            String url,
            ImageEntry entry,
            McImage[] frames,
            int[] delayMs) {
        McClient.getInstance().execute(() -> {
            ArrayList<McResourceId> registered = new ArrayList<>();
            try {
                McClient mc = McClient.getInstance();
                McWindow window = mc.window();
                McImage first = frames[0];
                int rawW = first.getWidth();
                int rawH = first.getHeight();
                String formatName = first.formatName();

                PreviewLayout layout = computePreviewLayout(window, rawW, rawH);
                if (layout == null) {
                    markFailed(url, entry);
                    closeNativeImages(frames);
                    return;
                }
                int displayW = layout.displayW();
                int displayH = layout.displayH();
                int texW = layout.texW();
                int texH = layout.texH();

                McResourceId[] ids = new McResourceId[frames.length];
                for (int i = 0; i < frames.length; i++) {
                    McImage img = frames[i];
                    int fw = img.getWidth();
                    int fh = img.getHeight();
                    McImage scaled = img.newSized(texW, texH);
                    img.resizeSubRectTo(0, 0, fw, fh, scaled);
                    img.close();
                    frames[i] = null;

                    int idNum = TEXTURE_COUNTER.getAndIncrement();
                    McResourceId location = McResourceId.of(
                            ChatUpgrade.MOD_ID, "upgrade_preview_" + idNum);
                    int finalId = idNum;
                    McTextures.register(location, () -> "upgrade_preview_" + finalId, scaled);
                    registered.add(location);
                    ids[i] = location;
                }

                entry.setDecodedFormatName(formatName);
                entry.setLoadedAnimated(ids, delayMs, displayW, displayH, texW, texH, rawW, rawH);
                notifyCompatLayoutForUrl(url);
                RichChatViewport.invalidateMedia(url);
            } catch (Exception e) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: failed to register animated texture for {}: {}", url,
                        e.getMessage());
                McClient mc = McClient.getInstance();
                for (McResourceId id : registered) {
                    McTextures.release(id);
                }
                closeNativeImages(frames);
                markFailed(url, entry);
            }
        });
    }

    private static void scheduleTextureRegistration(String url, ImageEntry entry, McImage img) {
        McClient.getInstance().execute(() -> {
            try {
                McClient mc = McClient.getInstance();
                McWindow window = mc.window();

                int rawW = img.getWidth();
                int rawH = img.getHeight();

                PreviewLayout layout = computePreviewLayout(window, rawW, rawH);
                if (layout == null) {
                    markFailed(url, entry);
                    img.close();
                    return;
                }
                int displayW = layout.displayW();
                int displayH = layout.displayH();
                int texW = layout.texW();
                int texH = layout.texH();
                int[] fullSize = computeFullTextureSize(rawW, rawH);
                int fullTexW = fullSize[0];
                int fullTexH = fullSize[1];

                // Generate two textures for static images:
                // 1) HUD preview texture (small/supersampled)
                // 2) Preview screen texture (much larger, capped)
                McImage scaled = img.newSized(texW, texH);
                img.resizeSubRectTo(0, 0, rawW, rawH, scaled);
                McImage fullPreview = img.newSized(fullTexW, fullTexH);
                img.resizeSubRectTo(0, 0, rawW, rawH, fullPreview);
                entry.setDecodedFormatName(img.formatName());
                img.close();

                int id = TEXTURE_COUNTER.getAndIncrement();
                McResourceId location = McResourceId.of(
                        ChatUpgrade.MOD_ID, "upgrade_preview_" + id);

                int finalId = id;
                McImage texturePixels = scaled;
                McTextures.register(location, () -> "upgrade_preview_" + finalId, texturePixels);

                int fullId = TEXTURE_COUNTER.getAndIncrement();
                McResourceId fullLocation = McResourceId.of(
                        ChatUpgrade.MOD_ID, "upgrade_preview_full_" + fullId);
                int finalFullId = fullId;
                McTextures.register(fullLocation, () -> "upgrade_preview_full_" + finalFullId, fullPreview);

                entry.setLoaded(location, fullLocation, displayW, displayH, texW, texH, fullTexW, fullTexH, rawW, rawH);
                notifyCompatLayoutForUrl(url);
                RichChatViewport.invalidateMedia(url);
            } catch (Exception e) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: failed to register texture for {}: {}", url, e.getMessage());
                markFailed(url, entry);
            }
        });
    }
}
