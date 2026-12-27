package com.chat.upgrade.feature.ui;

import java.util.List;
import java.util.Map;

/** Stable document and surface identifiers used by the built-in UI module. */
public final class UiDocuments {
    public static final String CHAT_SURFACE = "chat-surface";
    public static final String CHAT_SETTINGS_BUTTON = "chat-settings-button";
    public static final String CHAT_TIMELINE = "chat-timeline";
    public static final String CHAT_COMPOSER = "chat-composer";
    public static final String CHAT_COMPOSER_PLACEHOLDER = "chat-composer-placeholder";
    public static final String CHAT_CONTEXT_MENU = "chat-context-menu";
    public static final String COMPACT_AUDIO_OPTIONS = "compact-audio-options";
    public static final String AUDIO_FLOATING_WINDOW = "audio-floating-window";
    public static final String MENTION_NOTIFICATION = "mention-notification";
    public static final String EMOJI_PICKER = "emoji-picker";
    public static final String MENTION_COMPLETION = "mention-completion";
    public static final String SETTINGS_OVERLAY = "settings-overlay";
    public static final String COLOR_PICKER = "color-picker";
    public static final String CHAT_DETAILS = "chat-details";
    public static final String IMAGE_PREVIEW = "image-preview";
    public static final String VIDEO_PREVIEW = "video-preview";
    public static final String INLINE_EMOJI_HUD = "inline-emoji-hud";
    public static final String UPGRADE_HUD_INLINE = "upgrade-hud-inline";
    public static final String CHAT_HOVER_PREVIEW = "chat-hover-preview";
    public static final String CHAT_INLINE_IMAGE_PREVIEW = "chat-inline-image-preview";
    public static final String SCREEN_SCRIM = "screen-scrim";
    public static final String CHAT_TOOLTIP = "chat-tooltip";
    public static final String VOICE_SHORTCUT_PROMPT = "voice-shortcut-prompt";
    public static final String CHAT_MEDIA_CARD = "chat-media-card";
    public static final String CHAT_MESSAGE = "chat-message";

    public static final List<String> ALL = List.of(
            CHAT_SURFACE,
            CHAT_SETTINGS_BUTTON,
            CHAT_TIMELINE,
            CHAT_COMPOSER,
            CHAT_COMPOSER_PLACEHOLDER,
            CHAT_CONTEXT_MENU,
            COMPACT_AUDIO_OPTIONS,
            AUDIO_FLOATING_WINDOW,
            MENTION_NOTIFICATION,
            EMOJI_PICKER,
            MENTION_COMPLETION,
            SETTINGS_OVERLAY,
            COLOR_PICKER,
            CHAT_DETAILS,
            IMAGE_PREVIEW,
            VIDEO_PREVIEW,
            INLINE_EMOJI_HUD,
            UPGRADE_HUD_INLINE,
            CHAT_HOVER_PREVIEW,
            CHAT_INLINE_IMAGE_PREVIEW,
            SCREEN_SCRIM,
            CHAT_TOOLTIP,
            VOICE_SHORTCUT_PROMPT,
            CHAT_MEDIA_CARD,
            CHAT_MESSAGE);

    private static final Map<String, String> RESOURCE_PATHS = Map.ofEntries(
            Map.entry(CHAT_SURFACE, "chat/chat-surface.ui.xml"),
            Map.entry(CHAT_SETTINGS_BUTTON, "settings/chat-settings-button.ui.xml"),
            Map.entry(CHAT_TIMELINE, "chat/chat-timeline.ui.xml"),
            Map.entry(CHAT_COMPOSER, "input/chat-composer.ui.xml"),
            Map.entry(CHAT_COMPOSER_PLACEHOLDER, "input/chat-composer-placeholder.ui.xml"),
            Map.entry(CHAT_CONTEXT_MENU, "chat/chat-context-menu.ui.xml"),
            Map.entry(COMPACT_AUDIO_OPTIONS, "media/compact-audio-options.ui.xml"),
            Map.entry(AUDIO_FLOATING_WINDOW, "chat/audio-floating-window.ui.xml"),
            Map.entry(MENTION_NOTIFICATION, "hud/mention-notification.ui.xml"),
            Map.entry(EMOJI_PICKER, "input/emoji-picker.ui.xml"),
            Map.entry(MENTION_COMPLETION, "input/mention-completion.ui.xml"),
            Map.entry(SETTINGS_OVERLAY, "settings/settings-overlay.ui.xml"),
            Map.entry(COLOR_PICKER, "settings/color-picker.ui.xml"),
            Map.entry(CHAT_DETAILS, "chat/chat-details.ui.xml"),
            Map.entry(IMAGE_PREVIEW, "media/image-preview.ui.xml"),
            Map.entry(VIDEO_PREVIEW, "media/video-preview.ui.xml"),
            Map.entry(INLINE_EMOJI_HUD, "hud/inline-emoji-hud.ui.xml"),
            Map.entry(UPGRADE_HUD_INLINE, "hud/upgrade-hud-inline.ui.xml"),
            Map.entry(CHAT_HOVER_PREVIEW, "chat/chat-hover-preview.ui.xml"),
            Map.entry(CHAT_INLINE_IMAGE_PREVIEW, "chat/chat-inline-image-preview.ui.xml"),
            Map.entry(SCREEN_SCRIM, "hud/screen-scrim.ui.xml"),
            Map.entry(CHAT_TOOLTIP, "chat/chat-tooltip.ui.xml"),
            Map.entry(VOICE_SHORTCUT_PROMPT, "input/voice-shortcut-prompt.ui.xml"),
            Map.entry(CHAT_MEDIA_CARD, "media/chat-media-card.ui.xml"),
            Map.entry(CHAT_MESSAGE, "chat/chat-message.ui.xml"));

    public static Map<String, String> resourcePaths() {
        return RESOURCE_PATHS;
    }

    public static String resourcePath(String id) {
        return RESOURCE_PATHS.getOrDefault(id, id + ".ui.xml");
    }

    private UiDocuments() {
    }
}
