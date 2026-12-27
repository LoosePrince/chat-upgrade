package com.chat.upgrade.feature.ui;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.chat.upgrade.ui.style.UiColorParser;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceSnapshot;

/** Maps runtime appearance tokens to CSS custom properties consumed by built-in documents. */
public final class UiAppearanceVariables {
    private static ChatAppearanceSnapshot cachedAppearance;
    private static Map<String, String> cachedVariables = Map.of();

    private UiAppearanceVariables() {
    }

    public static synchronized Map<String, String> of(ChatAppearanceSnapshot appearance) {
        if (appearance == null) {
            return Map.of();
        }
        if (appearance.equals(cachedAppearance)) {
            return cachedVariables;
        }
        Map<String, String> variables = build(appearance);
        cachedAppearance = appearance;
        cachedVariables = Collections.unmodifiableMap(variables);
        return cachedVariables;
    }

    private static Map<String, String> build(ChatAppearanceSnapshot appearance) {
        Map<String, String> variables = new LinkedHashMap<>();
        ChatAppearanceSnapshot.Surface surface = appearance.surface();
        putColor(variables, "--surface-panel-background", surface.panelBackground());
        putColor(variables, "--surface-panel-border", surface.panelBorder());
        putColor(variables, "--surface-header-background", surface.headerBackground());
        putColor(variables, "--surface-timeline-background", surface.timelineBackground());
        putColor(variables, "--surface-composer-background", surface.composerBackground());
        putColor(variables, "--surface-separator", surface.separator());
        putColor(variables, "--surface-title", surface.title());
        putColor(variables, "--surface-muted", surface.muted());
        putColor(variables, "--surface-restricted", surface.restricted());
        putColor(variables, "--surface-restricted-hud-background", surface.restrictedHudBackground());
        putColor(variables, "--surface-restricted-hud-border", surface.restrictedHudBorder());
        putColor(variables, "--surface-resize-grip", surface.resizeGrip());
        variables.put("--surface-panel-border-width", String.valueOf(surface.panelBorderWidth()));
        variables.put("--surface-corner-radius", String.valueOf(appearance.cornerRadius()));
        variables.put("--surface-screen-margins", String.valueOf(appearance.screenMarginsEnabled()));

        ChatAppearanceSnapshot.Message message = appearance.message();
        putColor(variables, "--message-line-background", message.lineBackground());
        putColor(variables, "--message-player-background", message.playerBackground());
        putColor(variables, "--message-player-border", message.playerBorder());
        putColor(variables, "--message-system-background", message.systemBackground());
        putColor(variables, "--message-system-border", message.systemBorder());
        putColor(variables, "--message-announcement-background", message.announcementBackground());
        putColor(variables, "--message-announcement-border", message.announcementBorder());
        putColor(variables, "--message-error-background", message.errorBackground());
        putColor(variables, "--message-error-border", message.errorBorder());
        putColor(variables, "--message-reply-background", message.replyBackground());
        putColor(variables, "--message-reply-border", message.replyBorder());
        putColor(variables, "--message-deleted-background", message.deletedBackground());
        putColor(variables, "--message-deleted-border", message.deletedBorder());
        putColor(variables, "--message-text", message.text());
        putColor(variables, "--message-system-text", message.systemText());
        putColor(variables, "--message-reply-text", message.replyText());
        putColor(variables, "--message-deleted-text", message.deletedText());
        variables.put("--message-bubble-border-width", String.valueOf(message.bubbleBorderWidth()));

        ChatAppearanceSnapshot.Identity identity = appearance.identity();
        putColor(variables, "--identity-name", identity.fallbackName());
        putColor(variables, "--identity-avatar-border", identity.avatarBorder());

        ChatAppearanceSnapshot.Media media = appearance.media();
        putColor(variables, "--media-card-background", media.cardBackground());
        putColor(variables, "--media-card-border", media.cardBorder());
        putColor(variables, "--media-background", media.mediaBackground());
        putColor(variables, "--media-loading-background", media.loadingBackground());
        putColor(variables, "--media-pending-background", media.pendingBackground());
        putColor(variables, "--media-failure-background", media.failureBackground());
        putColor(variables, "--media-text", media.text());
        putColor(variables, "--media-muted", media.muted());
        putColor(variables, "--media-failure-text", media.failureText());
        putColor(variables, "--media-control-background", media.controlBackground());
        putColor(variables, "--media-control-hover-background", media.controlHoverBackground());
        putColor(variables, "--media-control-active-background", media.controlActiveBackground());
        putColor(variables, "--media-progress-track", media.progressTrack());
        putColor(variables, "--media-progress-fill", media.progressFill());
        putColor(variables, "--media-scrim", media.scrim());
        putColor(variables, "--media-emoji-loading-background", media.emojiLoadingBackground());

        ChatAppearanceSnapshot.Scrollbar scrollbar = appearance.scrollbar();
        putColor(variables, "--scrollbar-thumb", scrollbar.thumb());
        putColor(variables, "--scrollbar-track", scrollbar.track());
        putColor(variables, "--scrollbar-new-message-thumb", scrollbar.newMessageThumb());

        ChatAppearanceSnapshot.ContextMenu contextMenu = appearance.contextMenu();
        putColor(variables, "--context-menu-background", contextMenu.background());
        putColor(variables, "--context-menu-border", contextMenu.border());
        variables.put("--context-menu-border-width", String.valueOf(contextMenu.borderWidth()));
        variables.put("--context-menu-radius", String.valueOf(contextMenu.cornerRadius()));
        variables.put("--context-menu-scale", String.valueOf(contextMenu.scalePercent()));
        return variables;
    }

    private static void putColor(Map<String, String> variables, String name, int color) {
        variables.put(name, UiColorParser.toCss(color));
    }
}
