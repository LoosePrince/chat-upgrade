package com.chat.upgrade.feature.ui.view;

import java.util.LinkedHashMap;
import java.util.Map;

import com.chat.upgrade.bootstrap.ChatUpgradeFormatters;
import com.chat.upgrade.feature.media.audio.AudioEntry;
import com.chat.upgrade.feature.media.audio.AudioLoader;
import com.chat.upgrade.feature.media.audio.AudioPlayerService;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.feature.ui.UiAppearanceVariables;
import com.chat.upgrade.feature.chat.AudioFloatingWindow;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceRuntime;
import com.chat.upgrade.feature.chat.viewport.RichChatMediaLayout;
import com.chat.upgrade.ui.render.UiTextureAtlas;
import com.chat.upgrade.api.mc.client.McI18n;

/** Config-driven floating audio window rendering. */
public final class AudioFloatingWindowView {
    private AudioFloatingWindowView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.action("audio-floating.close", (context, args) -> AudioFloatingWindow.close());
        registrar.action("audio-floating.play", (context, args) -> AudioFloatingWindow.togglePlay());
        registrar.action("audio-floating.loop", (context, args) -> AudioFloatingWindow.toggleLoop());
        registrar.action("audio-floating.open", (context, args) -> AudioFloatingWindow.openCurrentUrl());
        registrar.action("audio-floating.seek", (context, args) -> {
            if (context.box() != null && context.box().width() > 0.0F) {
                double ratio = (context.pointer().x() - context.box().x()) / context.box().width();
                AudioFloatingWindow.seek(ratio);
            }
        });
        registrar.action("audio-floating.drag", (context, args) ->
                AudioFloatingWindow.startDrag(context.pointer().x(), context.pointer().y()));
        registrar.binding("windowTitle", (context, args) -> {
            String url = AudioFloatingWindow.url();
            return RichChatMediaLayout.displayName(AudioFloatingWindow.displayName(), url);
        });
        registrar.binding("playIcon", (context, args) -> AudioPlayerService.isPlaying(AudioFloatingWindow.url())
                ? UiTextureAtlas.Icon.PAUSE
                : UiTextureAtlas.Icon.PLAY);
        registrar.binding("loopActive", (context, args) -> AudioPlayerService.isLoopEnabled(AudioFloatingWindow.url()));
        registrar.binding("progressRatio", (context, args) -> progressRatio());
        registrar.binding("timeLabel", (context, args) -> timeLabel());
        registrar.binding("controlsVisible", (context, args) -> entry().getState() == AudioEntry.State.LOADED);
        registrar.binding("showStateLabel", (context, args) -> entry().getState() != AudioEntry.State.LOADED);
        registrar.binding("stateFailed", (context, args) -> entry().getState() == AudioEntry.State.FAILED);
        registrar.binding("stateLabel", (context, args) -> McI18n.get(entry().getState() == AudioEntry.State.FAILED
                ? "chatupgrade.floating.audio.failed"
                : "chatupgrade.floating.audio.loading"));
        registrar.surface(UiDocuments.AUDIO_FLOATING_WINDOW, AudioFloatingWindowView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        if (!AudioFloatingWindow.isVisible() || context.graphics() == null || context.font() == null) {
            return false;
        }
        int screenWidth = context.variable("screenWidth") instanceof Number number ? number.intValue() : 0;
        int screenHeight = context.variable("screenHeight") instanceof Number number ? number.intValue() : 0;
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("screenWidth", screenWidth);
        variables.put("screenHeight", screenHeight);
        Map<String, String> runtime = new LinkedHashMap<>(UiAppearanceVariables.of(ChatAppearanceRuntime.current()));
        runtime.putAll(AudioFloatingWindow.runtimeVariables());
        return UiRegistry.INSTANCE.render(
                UiDocuments.AUDIO_FLOATING_WINDOW,
                context.graphics(),
                context.font(),
                context.mouseX(),
                context.mouseY(),
                context.partialTick(),
                runtime,
                variables);
    }

    private static AudioEntry entry() {
        return AudioLoader.getOrLoad(AudioFloatingWindow.url());
    }

    private static double progressRatio() {
        String url = AudioFloatingWindow.url();
        AudioEntry entry = entry();
        long total = AudioPlayerService.durationMs(url);
        if (total <= 0L) {
            total = entry.getDurationMs();
        }
        if (total <= 0L) {
            return 0.0D;
        }
        long position = Math.max(0L, AudioPlayerService.positionMs(url));
        return Math.clamp((double) position / total, 0.0D, 1.0D);
    }

    private static String timeLabel() {
        String url = AudioFloatingWindow.url();
        AudioEntry entry = entry();
        long total = AudioPlayerService.durationMs(url);
        if (total <= 0L) {
            total = entry.getDurationMs();
        }
        total = Math.max(0L, total);
        long position = Math.max(0L, AudioPlayerService.positionMs(url));
        return ChatUpgradeFormatters.formatMs(position) + " / " + ChatUpgradeFormatters.formatMs(total);
    }
}
