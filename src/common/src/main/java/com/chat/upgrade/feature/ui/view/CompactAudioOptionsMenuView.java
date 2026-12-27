package com.chat.upgrade.feature.ui.view;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.chat.upgrade.feature.media.audio.AudioPlayerService;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.feature.ui.UiAppearanceVariables;
import com.chat.upgrade.feature.chat.AudioFloatingWindow;
import com.chat.upgrade.feature.chat.CompactAudioOptionsMenu;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceRuntime;
import com.chat.upgrade.ui.render.UiTextureAtlas;
import com.chat.upgrade.api.mc.client.McI18n;

/** Config-driven compact audio options menu rendering. */
public final class CompactAudioOptionsMenuView {
    private CompactAudioOptionsMenuView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.action("audio-options.toggle-loop", (context, args) -> {
            AudioPlayerService.toggleLoop(CompactAudioOptionsMenu.url());
            CompactAudioOptionsMenu.close();
        });
        registrar.action("audio-options.toggle-floating", (context, args) -> {
            AudioFloatingWindow.toggleFor(CompactAudioOptionsMenu.url(), CompactAudioOptionsMenu.displayName());
            CompactAudioOptionsMenu.close();
        });
        registrar.binding("audioOptionRows", (context, args) -> rows());
        registrar.surface(UiDocuments.COMPACT_AUDIO_OPTIONS, CompactAudioOptionsMenuView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        if (!CompactAudioOptionsMenu.isVisible() || context.graphics() == null || context.font() == null) {
            return false;
        }
        int mouseX = context.variable("mouseX") instanceof Number number ? number.intValue() : context.mouseX();
        int mouseY = context.variable("mouseY") instanceof Number number ? number.intValue() : context.mouseY();
        int screenWidth = context.variable("screenWidth") instanceof Number number ? number.intValue() : 0;
        int screenHeight = context.variable("screenHeight") instanceof Number number ? number.intValue() : 0;
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("mouseX", mouseX);
        variables.put("mouseY", mouseY);
        variables.put("screenWidth", screenWidth);
        variables.put("screenHeight", screenHeight);
        Map<String, String> runtime = new LinkedHashMap<>(UiAppearanceVariables.of(ChatAppearanceRuntime.current()));
        runtime.putAll(CompactAudioOptionsMenu.runtimeVariables());
        return UiRegistry.INSTANCE.render(
                UiDocuments.COMPACT_AUDIO_OPTIONS,
                context.graphics(),
                context.font(),
                mouseX,
                mouseY,
                context.partialTick(),
                runtime,
                variables);
    }

    private static List<AudioOptionRowView> rows() {
        String url = CompactAudioOptionsMenu.url();
        boolean loop = AudioPlayerService.isLoopEnabled(url);
        boolean floating = AudioFloatingWindow.isVisibleFor(url);
        List<AudioOptionRowView> rows = new ArrayList<>(2);
        rows.add(new AudioOptionRowView(
                UiTextureAtlas.Icon.LOOP,
                loop,
                McI18n.get(loop ? "chatupgrade.audio.options.loop.disable" : "chatupgrade.audio.options.loop.enable"),
                "audio-options.toggle-loop"));
        rows.add(new AudioOptionRowView(
                UiTextureAtlas.Icon.POPOUT,
                floating,
                McI18n.get(floating
                        ? "chatupgrade.audio.options.floating.disable"
                        : "chatupgrade.audio.options.floating.enable"),
                "audio-options.toggle-floating"));
        return rows;
    }

    public record AudioOptionRowView(
            UiTextureAtlas.Icon icon,
            boolean active,
            String label,
            String action) {
        public boolean inactive() {
            return !active;
        }
    }
}
