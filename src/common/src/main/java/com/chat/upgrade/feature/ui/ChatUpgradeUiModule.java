package com.chat.upgrade.feature.ui;

import com.chat.upgrade.ui.api.UiModule;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.feature.ui.view.AudioFloatingWindowView;
import com.chat.upgrade.feature.ui.view.ChatComposerView;
import com.chat.upgrade.feature.ui.view.ChatContextMenuView;
import com.chat.upgrade.feature.ui.view.ChatDetailsView;
import com.chat.upgrade.feature.ui.view.ChatHoverPreviewView;
import com.chat.upgrade.feature.ui.view.ChatInlineImagePreviewView;
import com.chat.upgrade.feature.ui.view.ChatSettingsView;
import com.chat.upgrade.feature.ui.view.ChatSurfaceView;
import com.chat.upgrade.feature.ui.view.ChatTimelineView;
import com.chat.upgrade.feature.ui.view.ChatTooltipView;
import com.chat.upgrade.feature.ui.view.ColorPickerView;
import com.chat.upgrade.feature.ui.view.CompactAudioOptionsMenuView;
import com.chat.upgrade.feature.ui.view.EmojiPickerView;
import com.chat.upgrade.feature.ui.view.ImagePreviewView;
import com.chat.upgrade.feature.ui.view.InlineEmojiHudView;
import com.chat.upgrade.feature.ui.view.MentionCompletionView;
import com.chat.upgrade.feature.ui.view.MentionNotificationView;
import com.chat.upgrade.feature.ui.view.ScreenScrimView;
import com.chat.upgrade.feature.ui.view.UpgradeHudInlineView;
import com.chat.upgrade.feature.ui.view.VideoPreviewView;
import com.chat.upgrade.feature.ui.view.VoiceShortcutPromptView;
import com.chat.upgrade.ui.document.UiResourceDocumentProvider;
import com.chat.upgrade.ui.api.UiResourceStylesheetProvider;

/** Built-in Chat Upgrade UI module registered through the standard UI API. */
public final class ChatUpgradeUiModule implements UiModule {
    public static final String ID = "chatupgrade:builtin";
    private static final String RESOURCE_ROOT = "assets/chatupgrade/ui/";
    private static boolean registered;

    private ChatUpgradeUiModule() {
    }

    public static synchronized void register() {
        if (registered) {
            return;
        }
        UiRegistry.INSTANCE.registerModule(new ChatUpgradeUiModule());
        registered = true;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void register(UiRegistrar registrar) {
        registrar.globalStylesheet(new UiResourceStylesheetProvider(RESOURCE_ROOT, "theme.css"));
        registrar.documentProvider(new UiResourceDocumentProvider(RESOURCE_ROOT, UiDocuments.ALL, UiDocuments.resourcePaths()));
        ChatSurfaceView.register(registrar);
        ChatTimelineView.register(registrar);
        ChatComposerView.register(registrar);
        ChatContextMenuView.register(registrar);
        CompactAudioOptionsMenuView.register(registrar);
        AudioFloatingWindowView.register(registrar);
        MentionNotificationView.register(registrar);
        EmojiPickerView.register(registrar);
        MentionCompletionView.register(registrar);
        ChatSettingsView.register(registrar);
        ColorPickerView.register(registrar);
        ChatDetailsView.register(registrar);
        ImagePreviewView.register(registrar);
        VideoPreviewView.register(registrar);
        InlineEmojiHudView.register(registrar);
        UpgradeHudInlineView.register(registrar);
        ChatHoverPreviewView.register(registrar);
        ChatInlineImagePreviewView.register(registrar);
        ChatTooltipView.register(registrar);
        VoiceShortcutPromptView.register(registrar);
        ScreenScrimView.register(registrar);
    }
}
