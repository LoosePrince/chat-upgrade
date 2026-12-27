package com.chat.upgrade.bootstrap;

import com.chat.upgrade.ChatUpgrade;
import com.chat.upgrade.feature.emoji.TwikooOwoRegistry;
import com.chat.upgrade.feature.media.audio.AudioLoader;
import com.chat.upgrade.feature.media.audio.VoiceShortcutService;
import com.chat.upgrade.feature.media.image.ImageLoader;
import com.chat.upgrade.feature.media.video.VideoLoader;
import com.chat.upgrade.feature.net.servermedia.ServerMediaClient;
import com.chat.upgrade.feature.net.servermedia.ServerMediaNetworking;
import com.chat.upgrade.feature.media.plugin.ExternalImageIoPluginLoader;
import com.chat.upgrade.feature.media.plugin.FfmpegNativeBootstrap;
import com.chat.upgrade.feature.ui.ChatUpgradeUiModule;
import com.chat.upgrade.feature.chat.AudioFloatingWindow;
import com.chat.upgrade.feature.chat.ChatMessageClearService;
import com.chat.upgrade.feature.chat.InlineEmojiCoordinator;
import com.chat.upgrade.feature.chat.interaction.ChatGestureArena;
import com.chat.upgrade.feature.chat.interaction.ChatMessageVisibilityStore;
import com.chat.upgrade.feature.chat.surface.ChatSurfaceController;
import com.chat.upgrade.ui.api.UiMotion;
import com.chat.upgrade.ui.render.UiTextureAtlas;

import com.chat.upgrade.api.mc.client.McClient;

/**
 * Loader-agnostic client bootstrap and lifecycle hooks. Each loader's client entry point calls
 * {@link #init()} once and wires the lifecycle hooks to its native tick/lifecycle events.
 */
public final class ChatUpgradeClientBootstrap {
    private static int lastGuiScaledWidth = -1;
    private static int lastGuiScaledHeight = -1;
    private static int lastFramebufferWidth = -1;
    private static int lastFramebufferHeight = -1;

    private ChatUpgradeClientBootstrap() {
    }

    public static void init() {
        System.setProperty("java.awt.headless", "false");
        ChatUpgradeConfig.load();
        ChatUpgrade.LOGGER.info(
                "chat-upgrade: loaded config from {} | maxReceive={} maxUpload={} manual(image/audio/video)={}/{}/{} volume(audio/video)={}/{}",
                ChatUpgradeConfig.configPath(),
                ChatUpgradeConfig.get().maxReceiveBytes,
                ChatUpgradeConfig.get().maxUploadBytes,
                ChatUpgradeConfig.get().manualImageReveal,
                ChatUpgradeConfig.get().manualAudioReveal,
                ChatUpgradeConfig.get().manualVideoReveal,
                ChatUpgradeConfig.get().audioVolumePercent,
                ChatUpgradeConfig.get().videoVolumePercent);
        ChatClientConfigRuntime.initializeLoadedConfig();
        ChatUpgradeUiModule.register();
        ExternalImageIoPluginLoader.loadAtStartup();
        FfmpegNativeBootstrap.warmupAsync();
        TwikooOwoRegistry.refreshIfExpired();
    }

    /** Invalidate cached HUD textures when the window / GUI scale changes. */
    public static void onClientTick(McClient client) {
        VoiceShortcutService.tick();
        ServerMediaNetworking.onClientTick();
        if (client == null || client.window() == null) {
            return;
        }
        var w = client.window();
        int sw = w.guiScaledWidth();
        int sh = w.guiScaledHeight();
        int fw = w.width();
        int fh = w.height();
        if (sw != lastGuiScaledWidth
                || sh != lastGuiScaledHeight
                || fw != lastFramebufferWidth
                || fh != lastFramebufferHeight) {
            lastGuiScaledWidth = sw;
            lastGuiScaledHeight = sh;
            lastFramebufferWidth = fw;
            lastFramebufferHeight = fh;
            ImageLoader.invalidateTextureCache();
            UiTextureAtlas.invalidate();
        }
    }

    public static void clearAllRuntimeState() {
        VoiceShortcutService.clear();
        clearAllChatRuntimeState();
        clearAllMediaRuntimeState();
    }

    public static void clearAllChatRuntimeState() {
        ChatMessageClearService.clearRuntimeState();
        ChatMessageVisibilityStore.clearSession();
        UiMotion.clear();
        ChatSurfaceController.onChatScreenClosed();
        ChatGestureArena.resetPointerState();
    }

    public static void clearAllMediaRuntimeState() {
        AudioLoader.invalidateAudioCache();
        VideoLoader.invalidateVideoCache();
        ImageLoader.clearRuntimeCache();
        UiTextureAtlas.invalidate();
        AudioFloatingWindow.clear();
        ServerMediaClient.clearRuntimeState();
        InlineEmojiCoordinator.clearPendingSlots();
        TwikooOwoRegistry.clearRuntimeState();
    }
}
