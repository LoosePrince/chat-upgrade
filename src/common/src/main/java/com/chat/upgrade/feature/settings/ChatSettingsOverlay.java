package com.chat.upgrade.feature.settings;

import com.chat.upgrade.api.mc.input.McInput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.bootstrap.ChatClientConfigRuntime;
import com.chat.upgrade.bootstrap.ChatUpgradeConfig;
import com.chat.upgrade.feature.media.audio.VoiceInputDevices;
import com.chat.upgrade.feature.media.audio.VoiceShortcutKey;
import com.chat.upgrade.feature.chat.surface.ChatPanelGeometry;
import com.chat.upgrade.feature.chat.surface.ChatSurfaceController;
import com.chat.upgrade.feature.chat.surface.ChatSurfaceState;
import com.chat.upgrade.ui.api.UiMotion;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.layout.UiLayoutBox;
import com.chat.upgrade.ui.api.UiRuntime;

import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.client.McEditBox;
import com.chat.upgrade.api.mc.input.McCharEvent;
import com.chat.upgrade.api.mc.input.McKeyEvent;
import com.chat.upgrade.api.mc.input.McMouseEvent;
import com.chat.upgrade.api.mc.input.McPreeditEvent;
import com.chat.upgrade.api.mc.client.McI18n;
import com.chat.upgrade.api.mc.text.McText;

/** Owns settings draft state, rendering, hit testing, preview, commit, and rollback. */
public final class ChatSettingsOverlay {
    private static final int PLACEHOLDER_MAX_LENGTH = 256;
    private static final int COMMAND_TEMPLATE_MAX_LENGTH = 512;


    private boolean open;
    private McFont font;
    public SettingsCategory category = SettingsCategory.APPEARANCE;
    private ChatUpgradeConfig baseline;
    ChatUpgradeConfig draft;
    double scrollY;
    @Nullable ActiveSlider activeSlider;
    public final Map<String, McEditBox> textEditors = new HashMap<>();
    public final Map<String, McEditBox> colorEditors = new HashMap<>();
    @Nullable public SettingsOption.KeyOption capturingKeyOption;
    private boolean syncingTextEditor;
    @Nullable public String errorMessage;
    public int screenWidth = 1;
    public int screenHeight = 1;

    public boolean isOpen() {
        return open;
    }

    public void open(McFont font, int width, int height) {
        this.font = font;
        screenWidth = Math.max(1, width);
        screenHeight = Math.max(1, height);
        baseline = ChatClientConfigRuntime.draft();
        draft = ChatClientConfigRuntime.draft();
        category = SettingsCategory.APPEARANCE;
        scrollY = 0.0D;
        activeSlider = null;
        errorMessage = null;
        textEditors.clear();
        colorEditors.clear();
        UiMotion.begin(UiMotion.SETTINGS);
        open = true;
        ChatSurfaceController.setOverlay(ChatSurfaceState.Overlay.SETTINGS);
        ChatSurfaceController.setFocusOwner(ChatSurfaceState.FocusOwner.OVERLAY);
        previewDraft();
    }

    public void cancel() {
        if (!open) {
            return;
        }
        ChatClientConfigRuntime.restorePreviewBaseline(baseline);
        ChatSurfaceController.previewPanelGeometry(baseline, screenWidth, screenHeight);
        finishClose();
    }

    public boolean save() {
        if (!open || draft == null) {
            return false;
        }
        if (!ChatUpgradeConfig.validPrivateMessageCommand(draft.privateMessageCommand)) {
            errorMessage = McI18n.get("chatupgrade.settings.error.private_message_command");
            return false;
        }
        try {
            ChatClientConfigRuntime.save(draft);
            ChatSurfaceController.previewPanelGeometry(ChatUpgradeConfig.get(), screenWidth, screenHeight);
            finishClose();
            return true;
        } catch (IOException exception) {
            errorMessage = McI18n.get("chatupgrade.settings.error.save", exception.getMessage());
            return false;
        }
    }

    public boolean keyPressed(McKeyEvent event) {
        if (!open) {
            return false;
        }
        if (capturingKeyOption != null) {
            if (event.isEscape()) {
                capturingKeyOption = null;
                return true;
            }
            if (event.key() == McInput.KEY_BACKSPACE
                    || event.key() == McInput.KEY_DELETE) {
                capturingKeyOption.setter().accept(VoiceShortcutKey.UNBOUND);
                capturingKeyOption = null;
                previewDraft();
                return true;
            }
            if (VoiceShortcutKey.isBindable(event.key())) {
                capturingKeyOption.setter().accept(event.key());
                capturingKeyOption = null;
                previewDraft();
            }
            return true;
        }
        if (event.isEscape()) {
            cancel();
            return true;
        }
        for (McEditBox editor : textEditors.values()) {
            if (editor.isVisible() && editor.isFocused()) {
                editor.keyPressed(event);
            }
        }
        for (McEditBox colorEditor : colorEditors.values()) {
            if (colorEditor.isVisible() && colorEditor.isFocused()) {
                colorEditor.keyPressed(event);
            }
        }
        return true;
    }

    public boolean charTyped(McCharEvent event) {
        if (!open) {
            return false;
        }
        for (McEditBox editor : textEditors.values()) {
            if (editor.isVisible() && editor.isFocused()) {
                editor.charTyped(event);
            }
        }
        for (McEditBox colorEditor : colorEditors.values()) {
            if (colorEditor.isVisible() && colorEditor.isFocused()) {
                colorEditor.charTyped(event);
            }
        }
        return true;
    }

    public boolean preeditUpdated(McPreeditEvent event) {
        if (!open) {
            return false;
        }
        for (McEditBox editor : textEditors.values()) {
            if (editor.isVisible() && editor.isFocused()) {
                editor.preeditUpdated(event);
            }
        }
        for (McEditBox colorEditor : colorEditors.values()) {
            if (colorEditor.isVisible() && colorEditor.isFocused()) {
                colorEditor.preeditUpdated(event);
            }
        }
        return true;
    }

    public boolean mouseClicked(McMouseEvent event, boolean doubleClick, int width, int height) {
        if (!open) {
            return false;
        }
        if (UiMotion.isEntering(UiMotion.SETTINGS)) {
            return true;
        }
        updateScreenSize(width, height);
        if (event.button() != McInput.MOUSE_BUTTON_LEFT) {
            return true;
        }
        prepareEditors();
        for (McEditBox editor : textEditors.values()) {
            if (editor.isVisible() && editor.isMouseOver(event.x(), event.y())) {
                for (McEditBox other : textEditors.values()) {
                    other.setFocused(other == editor);
                }
                for (McEditBox colorEditor : colorEditors.values()) {
                    colorEditor.setFocused(false);
                }
                editor.mouseClicked(event, doubleClick);
                return true;
            }
        }
        for (McEditBox editor : textEditors.values()) {
            editor.setFocused(false);
        }
        for (McEditBox colorEditor : colorEditors.values()) {
            colorEditor.setFocused(false);
        }
        for (McEditBox colorEditor : colorEditors.values()) {
            if (colorEditor.isVisible() && colorEditor.isMouseOver(event.x(), event.y())) {
                colorEditor.setFocused(true);
                colorEditor.mouseClicked(event, doubleClick);
                return true;
            }
        }
        UiRuntime.dispatchPointer(
                UiDocuments.SETTINGS_OVERLAY,
                null,
                font,
                width,
                height,
                round(event.x()),
                round(event.y()),
                event.button(),
                runtimeVariables(),
                Map.of(
                        "overlay", this,
                        "mouseX", round(event.x()),
                        "mouseY", round(event.y()),
                        "width", width,
                        "height", height));
        return true;
    }

    public boolean mouseDragged(McMouseEvent event, double dx, double dy) {
        if (!open || event.button() != McInput.MOUSE_BUTTON_LEFT) {
            return false;
        }
        for (McEditBox editor : textEditors.values()) {
            if (editor.isVisible() && editor.isFocused()) {
                editor.mouseDragged(event, dx, dy);
            }
        }
        for (McEditBox colorEditor : colorEditors.values()) {
            if (colorEditor.isVisible() && colorEditor.isFocused()) {
                colorEditor.mouseDragged(event, dx, dy);
            }
        }
        if (activeSlider != null) {
            updateSlider(event.x());
        }
        return true;
    }

    public boolean mouseReleased(McMouseEvent event) {
        if (!open) {
            return false;
        }
        for (McEditBox editor : textEditors.values()) {
            if (editor.isVisible() && editor.isFocused()) {
                editor.mouseReleased(event);
            }
        }
        for (McEditBox colorEditor : colorEditors.values()) {
            if (colorEditor.isVisible() && colorEditor.isFocused()) {
                colorEditor.mouseReleased(event);
            }
        }
        if (event.button() == McInput.MOUSE_BUTTON_LEFT) {
            activeSlider = null;
        }
        return true;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollAmount, int width, int height) {
        if (!open) {
            return false;
        }
        updateScreenSize(width, height);
        UiRuntime.dispatchScroll(
                UiDocuments.SETTINGS_OVERLAY,
                null,
                font,
                width,
                height,
                round(mouseX),
                round(mouseY),
                scrollAmount,
                runtimeVariables(),
                Map.of(
                        "overlay", this,
                        "mouseX", round(mouseX),
                        "mouseY", round(mouseY),
                        "width", width,
                        "height", height));
        return true;
    }

    public void activateOption(SettingsOption option) {
        if (option instanceof SettingsOption.TextOption textOption) {
            McEditBox editor = textEditor(textOption);
            if (editor != null) {
                for (McEditBox other : textEditors.values()) {
                    other.setFocused(other == editor);
                }
                for (McEditBox colorEditor : colorEditors.values()) {
                    colorEditor.setFocused(false);
                }
                editor.setFocused(true);
                editor.setCursorPosition(editor.getValue().length());
            }
            return;
        }
        if (option instanceof SettingsOption.BooleanOption booleanOption) {
            booleanOption.setter().accept(!booleanOption.getter().getAsBoolean());
            previewDraft();
            return;
        }
        if (option instanceof SettingsOption.EnumOption enumOption) {
            int size = enumOption.valueLabelKeys().size();
            enumOption.selectIndex().accept(Math.floorMod(enumOption.selectedIndex().getAsInt() + 1, size));
            previewDraft();
            return;
        }
        if (option instanceof SettingsOption.ChoiceOption choiceOption) {
            choiceOption.selectNext().run();
            previewDraft();
        }
    }

    public void activateControl(SettingsOption option) {
        if (option instanceof SettingsOption.KeyOption keyOption) {
            capturingKeyOption = keyOption;
            setTextEditorFocused(false);
            return;
        }
        activateOption(option);
    }

    public void openColorPicker(SettingsOption.ColorOption colorOption) {
        StandardColorPicker.open(
                McI18n.get(colorOption.labelKey()),
                colorOption.getter().getAsInt(),
                value -> {
                    colorOption.setter().accept(value);
                    syncColorEditorValue(colorOption);
                    previewDraft();
                });
    }

    public void beginSlider(SettingsOption.IntOption option, UiLayoutBox track, double mouseX) {
        activeSlider = new ActiveSlider(option, track);
        updateSlider(mouseX);
    }

    public void updateSlider(double mouseX) {
        if (activeSlider == null) {
            return;
        }
        UiLayoutBox track = activeSlider.track();
        double progress = track.width() <= 1.0F
                ? 0.0D
                : Math.clamp((mouseX - track.x()) / track.width(), 0.0D, 1.0D);
        SettingsOption.IntOption option = activeSlider.option();
        int value = option.min() + (int) Math.round(progress * (option.max() - option.min()));
        option.setter().accept(value);
        previewDraft();
    }

    public void endSlider() {
        activeSlider = null;
    }

    public List<SettingsOption> options() {
        if (draft == null) {
            return List.of();
        }
        return switch (category) {
            case APPEARANCE -> appearanceOptions();
            case CHAT_BEHAVIOR -> behaviorOptions();
            case MEDIA -> mediaOptions();
            case UPLOAD_COMPATIBILITY -> uploadCompatibilityOptions();
        };
    }

    private List<SettingsOption> appearanceOptions() {
        ChatUpgradeConfig.AppearanceConfig appearance = draft.appearance;
        ChatUpgradeConfig.ChatPanelConfig panel = draft.chatPanel;
        int horizontalMargins = panel.usesScreenMargins() ? ChatPanelGeometry.SCREEN_MARGIN * 2 : 0;
        int availableWidth = Math.max(1, screenWidth - horizontalMargins);
        int availableHeight = Math.max(1, screenHeight - ChatPanelGeometry.SCREEN_MARGIN * 2);
        int minWidth = Math.min(ChatPanelGeometry.MIN_WIDTH, availableWidth);
        int minHeight = Math.min(ChatPanelGeometry.MIN_HEIGHT, availableHeight);
        List<SettingsOption> options = new ArrayList<>(List.of(
                heading("chatupgrade.settings.group.panel"),
                color("chatupgrade.settings.option.panel_background", () -> appearance.panelBackgroundColor,
                        value -> appearance.panelBackgroundColor = value),
                integer("chatupgrade.settings.option.panel_opacity", () -> appearance.panelBackgroundOpacityPercent,
                        value -> appearance.panelBackgroundOpacityPercent = value, 0, 100, SettingsOption.ValueFormat.PERCENT),
                bool("chatupgrade.settings.option.panel_border", () -> appearance.panelBorderEnabled,
                        value -> appearance.panelBorderEnabled = value),
                integer("chatupgrade.settings.option.panel_border_width", () -> appearance.panelBorderWidth,
                        value -> appearance.panelBorderWidth = value, 1, 4, SettingsOption.ValueFormat.PIXELS),
                color("chatupgrade.settings.option.panel_border_color", () -> appearance.panelBorderColor,
                        value -> appearance.panelBorderColor = value),
                color("chatupgrade.settings.option.surface_separator", () -> appearance.surfaceSeparatorColor,
                        value -> appearance.surfaceSeparatorColor = value),
                color("chatupgrade.settings.option.surface_title", () -> appearance.surfaceTitleColor,
                        value -> appearance.surfaceTitleColor = value),
                color("chatupgrade.settings.option.surface_muted", () -> appearance.surfaceMutedColor,
                        value -> appearance.surfaceMutedColor = value),
                color("chatupgrade.settings.option.surface_restricted", () -> appearance.surfaceRestrictedColor,
                        value -> appearance.surfaceRestrictedColor = value),
                color("chatupgrade.settings.option.surface_restricted_hud_background",
                        () -> appearance.surfaceRestrictedHudBackgroundColor,
                        value -> appearance.surfaceRestrictedHudBackgroundColor = value),
                color("chatupgrade.settings.option.surface_restricted_hud_border",
                        () -> appearance.surfaceRestrictedHudBorderColor,
                        value -> appearance.surfaceRestrictedHudBorderColor = value),
                color("chatupgrade.settings.option.surface_resize_grip", () -> appearance.surfaceResizeGripColor,
                        value -> appearance.surfaceResizeGripColor = value),
                integer("chatupgrade.settings.option.corner_radius", () -> appearance.cornerRadius,
                        value -> appearance.cornerRadius = value, 0, 16, SettingsOption.ValueFormat.PIXELS),
                heading("chatupgrade.settings.group.animation"),
                bool(
                        "chatupgrade.settings.option.animations",
                        "chatupgrade.settings.option.animations.description",
                        () -> appearance.animationsEnabled,
                        value -> appearance.animationsEnabled = value),
                heading("chatupgrade.settings.group.messages"),
                color("chatupgrade.settings.option.message_background", () -> appearance.messageBackgroundColor,
                        value -> appearance.messageBackgroundColor = value),
                integer("chatupgrade.settings.option.message_background_opacity",
                        () -> appearance.messageBackgroundOpacityPercent,
                        value -> appearance.messageBackgroundOpacityPercent = value,
                        0,
                        100,
                        SettingsOption.ValueFormat.PERCENT),
                color("chatupgrade.settings.option.message_system_background", () -> appearance.messageSystemBackgroundColor,
                        value -> appearance.messageSystemBackgroundColor = value),
                color("chatupgrade.settings.option.message_system_border", () -> appearance.messageSystemBorderColor,
                        value -> appearance.messageSystemBorderColor = value),
                color("chatupgrade.settings.option.message_announcement_background",
                        () -> appearance.messageAnnouncementBackgroundColor,
                        value -> appearance.messageAnnouncementBackgroundColor = value),
                color("chatupgrade.settings.option.message_announcement_border",
                        () -> appearance.messageAnnouncementBorderColor,
                        value -> appearance.messageAnnouncementBorderColor = value),
                color("chatupgrade.settings.option.message_error_background", () -> appearance.messageErrorBackgroundColor,
                        value -> appearance.messageErrorBackgroundColor = value),
                color("chatupgrade.settings.option.message_error_border", () -> appearance.messageErrorBorderColor,
                        value -> appearance.messageErrorBorderColor = value),
                color("chatupgrade.settings.option.message_reply_background", () -> appearance.messageReplyBackgroundColor,
                        value -> appearance.messageReplyBackgroundColor = value),
                color("chatupgrade.settings.option.message_reply_border", () -> appearance.messageReplyBorderColor,
                        value -> appearance.messageReplyBorderColor = value),
                color("chatupgrade.settings.option.message_deleted_background",
                        () -> appearance.messageDeletedBackgroundColor,
                        value -> appearance.messageDeletedBackgroundColor = value),
                color("chatupgrade.settings.option.message_deleted_border", () -> appearance.messageDeletedBorderColor,
                        value -> appearance.messageDeletedBorderColor = value),
                color("chatupgrade.settings.option.message_text", () -> appearance.messageTextColor,
                        value -> appearance.messageTextColor = value),
                color("chatupgrade.settings.option.message_system_text", () -> appearance.messageSystemTextColor,
                        value -> appearance.messageSystemTextColor = value),
                color("chatupgrade.settings.option.message_reply_text", () -> appearance.messageReplyTextColor,
                        value -> appearance.messageReplyTextColor = value),
                color("chatupgrade.settings.option.message_deleted_text", () -> appearance.messageDeletedTextColor,
                        value -> appearance.messageDeletedTextColor = value),
                integer("chatupgrade.settings.option.message_gap", () -> appearance.messageGap,
                        value -> appearance.messageGap = value, 0, 16, SettingsOption.ValueFormat.PIXELS),
                integer("chatupgrade.settings.option.group_gap", () -> appearance.groupGap,
                        value -> appearance.groupGap = value, 0, 16, SettingsOption.ValueFormat.PIXELS),
                bool("chatupgrade.settings.option.vanilla_style_input", () -> appearance.vanillaStyleInput,
                        value -> appearance.vanillaStyleInput = value),
                bool("chatupgrade.settings.option.player_avatars", () -> appearance.showPlayerAvatars,
                        value -> appearance.showPlayerAvatars = value),
                bool("chatupgrade.settings.option.avatar_first_line_only", () -> appearance.avatarFirstLineOnly,
                        value -> appearance.avatarFirstLineOnly = value),
                color("chatupgrade.settings.option.identity_name", () -> appearance.identityNameColor,
                        value -> appearance.identityNameColor = value),
                color("chatupgrade.settings.option.identity_avatar_border", () -> appearance.identityAvatarBorderColor,
                        value -> appearance.identityAvatarBorderColor = value),
                bool("chatupgrade.settings.option.double_line", () -> appearance.doubleLineLayout,
                        value -> appearance.doubleLineLayout = value),
                bool("chatupgrade.settings.option.message_bubbles", () -> appearance.messageBubbles,
                        value -> appearance.messageBubbles = value),
                integer("chatupgrade.settings.option.bubble_padding", () -> appearance.bubblePadding,
                        value -> appearance.bubblePadding = value, 0, 16, SettingsOption.ValueFormat.PIXELS),
                color("chatupgrade.settings.option.bubble_color", () -> appearance.bubbleColor,
                        value -> appearance.bubbleColor = value),
                bool("chatupgrade.settings.option.bubble_border", () -> appearance.bubbleBorderEnabled,
                        value -> appearance.bubbleBorderEnabled = value),
                integer("chatupgrade.settings.option.bubble_border_width", () -> appearance.bubbleBorderWidth,
                        value -> appearance.bubbleBorderWidth = value, 1, 4, SettingsOption.ValueFormat.PIXELS),
                color("chatupgrade.settings.option.bubble_border_color", () -> appearance.bubbleBorderColor,
                        value -> appearance.bubbleBorderColor = value),
                color("chatupgrade.settings.option.media_card_background", () -> appearance.mediaCardBackgroundColor,
                        value -> appearance.mediaCardBackgroundColor = value),
                color("chatupgrade.settings.option.media_card_border", () -> appearance.mediaCardBorderColor,
                        value -> appearance.mediaCardBorderColor = value),
                color("chatupgrade.settings.option.media_background", () -> appearance.mediaBackgroundColor,
                        value -> appearance.mediaBackgroundColor = value),
                color("chatupgrade.settings.option.media_loading_background", () -> appearance.mediaLoadingBackgroundColor,
                        value -> appearance.mediaLoadingBackgroundColor = value),
                color("chatupgrade.settings.option.media_pending_background", () -> appearance.mediaPendingBackgroundColor,
                        value -> appearance.mediaPendingBackgroundColor = value),
                color("chatupgrade.settings.option.media_failure_background", () -> appearance.mediaFailureBackgroundColor,
                        value -> appearance.mediaFailureBackgroundColor = value),
                color("chatupgrade.settings.option.media_text", () -> appearance.mediaTextColor,
                        value -> appearance.mediaTextColor = value),
                color("chatupgrade.settings.option.media_muted", () -> appearance.mediaMutedColor,
                        value -> appearance.mediaMutedColor = value),
                color("chatupgrade.settings.option.media_failure_text", () -> appearance.mediaFailureTextColor,
                        value -> appearance.mediaFailureTextColor = value),
                color("chatupgrade.settings.option.media_control_background", () -> appearance.mediaControlBackgroundColor,
                        value -> appearance.mediaControlBackgroundColor = value),
                color("chatupgrade.settings.option.media_control_hover", () -> appearance.mediaControlHoverBackgroundColor,
                        value -> appearance.mediaControlHoverBackgroundColor = value),
                color("chatupgrade.settings.option.media_control_active", () -> appearance.mediaControlActiveBackgroundColor,
                        value -> appearance.mediaControlActiveBackgroundColor = value),
                color("chatupgrade.settings.option.media_progress_track", () -> appearance.mediaProgressTrackColor,
                        value -> appearance.mediaProgressTrackColor = value),
                color("chatupgrade.settings.option.media_progress_fill", () -> appearance.mediaProgressFillColor,
                        value -> appearance.mediaProgressFillColor = value),
                color("chatupgrade.settings.option.media_scrim", () -> appearance.mediaScrimColor,
                        value -> appearance.mediaScrimColor = value),
                color("chatupgrade.settings.option.media_emoji_loading", () -> appearance.mediaEmojiLoadingBackgroundColor,
                        value -> appearance.mediaEmojiLoadingBackgroundColor = value),
                color("chatupgrade.settings.option.scrollbar_thumb", () -> appearance.scrollbarThumbColor,
                        value -> appearance.scrollbarThumbColor = value),
                color("chatupgrade.settings.option.scrollbar_track", () -> appearance.scrollbarTrackColor,
                        value -> appearance.scrollbarTrackColor = value),
                color("chatupgrade.settings.option.scrollbar_new_message", () -> appearance.scrollbarNewMessageThumbColor,
                        value -> appearance.scrollbarNewMessageThumbColor = value),
                bool("chatupgrade.settings.option.split_own_messages", () -> appearance.splitOwnMessages,
                        value -> appearance.splitOwnMessages = value),
                enumeration(
                        "chatupgrade.settings.option.non_player_alignment",
                        () -> appearance.nonPlayerAlignment.ordinal(),
                        index -> appearance.nonPlayerAlignment = ChatUpgradeConfig.NonPlayerAlignment.values()[index],
                        "chatupgrade.settings.value.left",
                        "chatupgrade.settings.value.center",
                        "chatupgrade.settings.value.right"),
                heading("chatupgrade.settings.group.geometry"),
                bool("chatupgrade.settings.option.screen_margins", panel::usesScreenMargins,
                        value -> panel.screenMarginsEnabled = value),
                bool("chatupgrade.settings.option.panel_auto_height", panel::usesAutomaticHeight,
                        value -> panel.automaticHeight = value),
                integer("chatupgrade.settings.option.panel_left", () -> panel.left,
                        value -> panel.left = value, 0, Math.max(0, screenWidth - 1), SettingsOption.ValueFormat.PIXELS),
                integer("chatupgrade.settings.option.panel_bottom_offset", () -> panel.bottomOffset,
                        value -> {
                            panel.bottomOffset = value;
                            panel.automaticHeight = false;
                        }, 0, Math.max(0, screenHeight - 1), SettingsOption.ValueFormat.PIXELS),
                integer("chatupgrade.settings.option.panel_width", () -> panel.width,
                        value -> panel.width = value, minWidth, availableWidth, SettingsOption.ValueFormat.PIXELS),
                integer("chatupgrade.settings.option.panel_height", () -> panel.height,
                        value -> {
                            panel.height = value;
                            panel.automaticHeight = false;
                        }, minHeight, availableHeight, SettingsOption.ValueFormat.PIXELS),
                heading("chatupgrade.settings.group.context_menu"),
                integer("chatupgrade.settings.option.context_menu_scale", () -> appearance.contextMenuScalePercent,
                        value -> appearance.contextMenuScalePercent = value, 75, 150, SettingsOption.ValueFormat.PERCENT),
                color("chatupgrade.settings.option.context_menu_background", () -> appearance.contextMenuBackgroundColor,
                        value -> appearance.contextMenuBackgroundColor = value),
                bool("chatupgrade.settings.option.context_menu_border", () -> appearance.contextMenuBorderEnabled,
                        value -> appearance.contextMenuBorderEnabled = value),
                integer("chatupgrade.settings.option.context_menu_border_width", () -> appearance.contextMenuBorderWidth,
                        value -> appearance.contextMenuBorderWidth = value, 1, 4, SettingsOption.ValueFormat.PIXELS),
                color("chatupgrade.settings.option.context_menu_border_color", () -> appearance.contextMenuBorderColor,
                        value -> appearance.contextMenuBorderColor = value),
                integer("chatupgrade.settings.option.context_menu_corner_radius", () -> appearance.contextMenuCornerRadius,
                        value -> appearance.contextMenuCornerRadius = value, 0, 12, SettingsOption.ValueFormat.PIXELS)));
        if (!panel.usesScreenMargins()) {
            options.removeIf(option -> option.labelKey().equals("chatupgrade.settings.option.panel_auto_height")
                    || option.labelKey().equals("chatupgrade.settings.option.panel_left")
                    || option.labelKey().equals("chatupgrade.settings.option.panel_bottom_offset")
                    || option.labelKey().equals("chatupgrade.settings.option.panel_height"));
        }
        return options;
    }

    private List<SettingsOption> behaviorOptions() {
        return List.of(
                text(
                        "chatupgrade.settings.option.input_placeholder",
                        "chatupgrade.settings.option.input_placeholder.description",
                        () -> draft.chatInputPlaceholder,
                        value -> draft.chatInputPlaceholder = value,
                        PLACEHOLDER_MAX_LENGTH),
                bool(
                        "chatupgrade.settings.option.chat_screen_mask",
                        "chatupgrade.settings.option.chat_screen_mask.description",
                        draft::usesChatScreenMask,
                        value -> draft.chatScreenMaskEnabled = value),
                enumeration(
                        "chatupgrade.settings.option.mention_notification",
                        () -> draft.mentionNotificationMode.ordinal(),
                        index -> draft.mentionNotificationMode = ChatUpgradeConfig.MentionNotificationMode.values()[index],
                        "chatupgrade.settings.value.mention_none",
                        "chatupgrade.settings.value.mention_sound",
                        "chatupgrade.settings.value.mention_title"),
                bool(
                        "chatupgrade.settings.option.message_passthrough",
                        "chatupgrade.settings.option.message_passthrough.description",
                        () -> Boolean.TRUE.equals(draft.messagePassthroughEnabled),
                        value -> draft.messagePassthroughEnabled = value),
                bool(
                        "chatupgrade.settings.option.message_grouping",
                        "chatupgrade.settings.option.message_grouping.description",
                        () -> Boolean.TRUE.equals(draft.messageGroupingEnabled),
                        value -> draft.messageGroupingEnabled = value),
                bool(
                        "chatupgrade.settings.option.chat_history",
                        "chatupgrade.settings.option.chat_history.description",
                        () -> !Boolean.FALSE.equals(draft.chatHistoryEnabled),
                        value -> draft.chatHistoryEnabled = value),
                enumeration(
                        "chatupgrade.settings.option.message_group_position",
                        () -> draft.messageGroupPosition.ordinal(),
                        index -> draft.messageGroupPosition = ChatUpgradeConfig.MessageGroupPosition.values()[index],
                        "chatupgrade.settings.value.left",
                        "chatupgrade.settings.value.right"),
                bool("chatupgrade.settings.option.smooth_scroll", () -> Boolean.TRUE.equals(draft.smoothScrollEnabled),
                        value -> draft.smoothScrollEnabled = value),
                bool("chatupgrade.settings.option.debug_actions", () -> draft.debugChatActions,
                        value -> draft.debugChatActions = value));
    }

    private List<SettingsOption> mediaOptions() {
        return List.of(
                bool("chatupgrade.settings.option.compact_media_cards", () -> draft.compactMediaCards,
                        value -> draft.compactMediaCards = value),
                bool("chatupgrade.settings.option.manual_image", () -> draft.manualImageReveal,
                        value -> draft.manualImageReveal = value),
                bool("chatupgrade.settings.option.manual_audio", () -> draft.manualAudioReveal,
                        value -> draft.manualAudioReveal = value),
                bool("chatupgrade.settings.option.manual_video", () -> draft.manualVideoReveal,
                        value -> draft.manualVideoReveal = value),
                integer("chatupgrade.settings.option.max_receive", () -> toMebibytes(draft.maxReceiveBytes),
                        value -> draft.maxReceiveBytes = fromMebibytes(value), 1, 10, SettingsOption.ValueFormat.MEBIBYTES),
                integer("chatupgrade.settings.option.audio_volume", () -> draft.audioVolumePercent,
                        value -> draft.audioVolumePercent = value, 1, 100, SettingsOption.ValueFormat.PERCENT),
                integer("chatupgrade.settings.option.video_volume", () -> draft.videoVolumePercent,
                        value -> draft.videoVolumePercent = value, 1, 100, SettingsOption.ValueFormat.PERCENT),
                heading("chatupgrade.settings.group.voice"),
                choice(
                        "chatupgrade.settings.option.voice_input_device",
                        () -> VoiceInputDevices.displayName(draft.voiceInputDevice),
                        () -> draft.voiceInputDevice = VoiceInputDevices.nextDeviceId(draft.voiceInputDevice)),
                key("chatupgrade.settings.option.voice_shortcut", () -> draft.voiceShortcutKey,
                        value -> draft.voiceShortcutKey = value));
    }

    private List<SettingsOption> uploadCompatibilityOptions() {
        return List.of(
                enumeration(
                        "chatupgrade.settings.option.upload_mode",
                        () -> draft.uploadMode.ordinal(),
                        index -> draft.uploadMode = ChatUpgradeConfig.UploadMode.values()[index],
                        "chatupgrade.settings.value.upload_auto",
                        "chatupgrade.settings.value.upload_server",
                        "chatupgrade.settings.value.upload_third_party"),
                integer("chatupgrade.settings.option.max_upload", () -> toMebibytes(draft.maxUploadBytes),
                        value -> draft.maxUploadBytes = fromMebibytes(value), 1, 10, SettingsOption.ValueFormat.MEBIBYTES),
                bool("chatupgrade.settings.option.ci_compatibility", () -> draft.ciCompatibility,
                        value -> draft.ciCompatibility = value),
                text(
                        "chatupgrade.settings.option.private_message_command",
                        "chatupgrade.settings.option.private_message_command.description",
                        () -> draft.privateMessageCommand,
                        value -> draft.privateMessageCommand = value,
                        COMMAND_TEMPLATE_MAX_LENGTH),
                enumeration(
                        "chatupgrade.settings.option.chat_input_mode",
                        () -> draft.chatInputMode.ordinal(),
                        index -> draft.chatInputMode = ChatUpgradeConfig.ChatInputMode.values()[index],
                        "chatupgrade.settings.value.input_takeover",
                        "chatupgrade.settings.value.input_compat"));
    }

    private void createTextEditor(McFont font, SettingsOption.TextOption option) {
        if (font == null || draft == null || textEditors.containsKey(option.labelKey())) {
            return;
        }
        McEditBox editor = McEditBox.create(
                font,
                0,
                0,
                100,
                18,
                McText.translatable(option.labelKey()));
        editor.setMaxLength(option.maxLength());
        editor.setHint(McText.translatable("chatupgrade.input.placeholder.default"));
        editor.setVisible(false);
        editor.setResponder(value -> {
            if (syncingTextEditor) {
                return;
            }
            option.setter().accept(value);
            if ("chatupgrade.settings.option.private_message_command".equals(option.labelKey())) {
                errorMessage = null;
                return;
            }
            previewDraft();
        });
        textEditors.put(option.labelKey(), editor);
        syncTextEditorValue(editor, option.getter().get(), true);
    }

    public void prepareEditors() {
        if (!open || draft == null) {
            return;
        }
        for (McEditBox editor : textEditors.values()) {
            editor.setVisible(false);
        }
        for (McEditBox editor : colorEditors.values()) {
            editor.setVisible(false);
        }
        for (SettingsOption option : options()) {
            if (option instanceof SettingsOption.TextOption textOption) {
                createTextEditor(font, textOption);
                McEditBox editor = textEditors.get(textOption.labelKey());
                if (editor != null) {
                    editor.setVisible(true);
                    editor.setMaxLength(textOption.maxLength());
                    syncTextEditorValue(editor, textOption.getter().get(), false);
                }
            } else if (option instanceof SettingsOption.ColorOption colorOption) {
                createColorEditor(font, colorOption);
                McEditBox editor = colorEditors.get(colorOption.labelKey());
                if (editor != null) {
                    editor.setVisible(true);
                }
            }
        }
        for (McEditBox editor : textEditors.values()) {
            if (!editor.isVisible()) {
                editor.setFocused(false);
            }
        }
        for (McEditBox editor : colorEditors.values()) {
            if (!editor.isVisible()) {
                editor.setFocused(false);
            }
        }
        for (SettingsOption option : options()) {
            if (option instanceof SettingsOption.ColorOption colorOption) {
                syncColorEditorValue(colorOption);
            }
        }
    }

    private void syncTextEditorValue(McEditBox editor, String value, boolean force) {
        if (editor == null || (!force && editor.isFocused())) {
            return;
        }
        String next = value == null ? "" : value;
        if (next.equals(editor.getValue())) {
            return;
        }
        syncingTextEditor = true;
        try {
            editor.setValue(next);
        } finally {
            syncingTextEditor = false;
        }
    }

    private void syncTextEditors(boolean force) {
        for (SettingsOption option : options()) {
            if (option instanceof SettingsOption.TextOption textOption) {
                McEditBox editor = textEditors.get(textOption.labelKey());
                if (editor != null) {
                    syncTextEditorValue(editor, textOption.getter().get(), force);
                }
            }
        }
    }

    private void createColorEditor(McFont font, SettingsOption.ColorOption option) {
        if (font == null || colorEditors.containsKey(option.labelKey())) {
            return;
        }
        McEditBox editor = McEditBox.create(
                font,
                0,
                0,
                124,
                18,
                McText.translatable(option.labelKey()));
        editor.setMaxLength(7);
        editor.setValue(formatColor(option.getter().getAsInt()));
        editor.setResponder(value -> {
            Integer parsed = parseColor(value);
            if (parsed != null) {
                option.setter().accept(parsed);
                previewDraft();
            }
        });
        editor.setVisible(false);
        colorEditors.put(option.labelKey(), editor);
    }

    private void syncColorEditorValue(SettingsOption.ColorOption option) {
        McEditBox editor = colorEditors.get(option.labelKey());
        if (editor == null || editor.isFocused()) {
            return;
        }
        String formatted = formatColor(option.getter().getAsInt());
        if (formatted.equals(editor.getValue())) {
            return;
        }
        editor.setValue(formatted);
    }

    private static final char[] HEX_DIGITS = "0123456789ABCDEF".toCharArray();

    private static String formatColor(int color) {
        int rgb = color & 0x00FFFFFF;
        char[] chars = new char[7];
        chars[0] = '#';
        chars[1] = HEX_DIGITS[(rgb >>> 20) & 0xF];
        chars[2] = HEX_DIGITS[(rgb >>> 16) & 0xF];
        chars[3] = HEX_DIGITS[(rgb >>> 12) & 0xF];
        chars[4] = HEX_DIGITS[(rgb >>> 8) & 0xF];
        chars[5] = HEX_DIGITS[(rgb >>> 4) & 0xF];
        chars[6] = HEX_DIGITS[rgb & 0xF];
        return new String(chars);
    }

    private static @Nullable Integer parseColor(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.startsWith("#")) {
            normalized = normalized.substring(1);
        }
        if (normalized.length() != 6) {
            return null;
        }
        try {
            return Integer.parseInt(normalized, 16) & 0x00FFFFFF;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public void setTextEditorFocused(boolean focused) {
        for (McEditBox editor : textEditors.values()) {
            editor.setFocused(focused);
        }
    }

    public void resetCurrentCategory() {
        if (draft == null) {
            return;
        }
        switch (category) {
            case APPEARANCE -> {
                draft.appearance = ChatUpgradeConfig.defaultAppearance();
                draft.chatPanel = new ChatUpgradeConfig.ChatPanelConfig();
            }
            case CHAT_BEHAVIOR -> {
                draft.chatInputPlaceholder = "";
                draft.chatScreenMaskEnabled = true;
                draft.mentionNotificationMode = ChatUpgradeConfig.MentionNotificationMode.SOUND;
                draft.messagePassthroughEnabled = false;
                draft.messageGroupingEnabled = false;
                draft.messageGroupPosition = ChatUpgradeConfig.MessageGroupPosition.LEFT;
                draft.smoothScrollEnabled = true;
                draft.debugChatActions = false;
            }
            case MEDIA -> {
                draft.compactMediaCards = false;
                draft.manualImageReveal = true;
                draft.manualAudioReveal = true;
                draft.manualVideoReveal = true;
                draft.maxReceiveBytes = ChatUpgradeConfig.DEFAULT_MAX_RECEIVE_BYTES;
                draft.audioVolumePercent = 100;
                draft.videoVolumePercent = 100;
                draft.voiceInputDevice = VoiceInputDevices.DEFAULT_DEVICE;
                draft.voiceShortcutKey = VoiceShortcutKey.UNBOUND;
            }
            case UPLOAD_COMPATIBILITY -> {
                draft.uploadMode = ChatUpgradeConfig.UploadMode.AUTO;
                draft.maxUploadBytes = ChatUpgradeConfig.DEFAULT_MAX_UPLOAD_BYTES;
                draft.ciCompatibility = false;
                draft.privateMessageCommand = ChatUpgradeConfig.DEFAULT_PRIVATE_MESSAGE_COMMAND;
                draft.chatInputMode = ChatUpgradeConfig.ChatInputMode.TAKEOVER;
            }
        }
        activeSlider = null;
        errorMessage = null;
        syncTextEditors(true);
        previewDraft();
    }

    private void previewDraft() {
        if (draft == null) {
            return;
        }
        draft.normalizeLimits();
        ChatClientConfigRuntime.preview(draft);
        ChatSurfaceController.previewPanelGeometry(draft, screenWidth, screenHeight);
        errorMessage = null;
    }

    private void finishClose() {
        open = false;
        UiMotion.end(UiMotion.SETTINGS);
        baseline = null;
        draft = null;
        activeSlider = null;
        capturingKeyOption = null;
        for (McEditBox editor : textEditors.values()) {
            editor.setFocused(false);
            editor.setVisible(false);
        }
        textEditors.clear();
        for (McEditBox editor : colorEditors.values()) {
            editor.setFocused(false);
            editor.setVisible(false);
        }
        colorEditors.clear();
        scrollY = 0.0D;
        ChatSurfaceController.finishPanelGeometryPreview();
        ChatSurfaceController.setOverlay(ChatSurfaceState.Overlay.NONE);
    }

    public void updateScreenSize(int width, int height) {
        screenWidth = Math.max(1, width);
        screenHeight = Math.max(1, height);
    }

    public void selectCategory(SettingsCategory next) {
        category = next;
        scrollY = 0.0D;
        activeSlider = null;
        capturingKeyOption = null;
        setTextEditorFocused(false);
        errorMessage = null;
    }

    public void scrollBy(double scrollAmount, float viewportHeight) {
        double maxScroll = Math.max(0.0D, contentHeight() - viewportHeight);
        scrollY = Math.clamp(scrollY - scrollAmount * 20.0D, 0.0D, maxScroll);
    }

    public double scrollOffset() {
        return scrollY;
    }

    public int contentHeight() {
        UiLayoutBox box = UiRuntime.boundsOfExpanded(
                UiDocuments.SETTINGS_OVERLAY,
                null,
                font,
                screenWidth,
                screenHeight,
                "options-content",
                runtimeVariables(),
                Map.of(
                        "overlay", this,
                        "width", screenWidth,
                        "height", screenHeight));
        return box == null ? 0 : Math.round(box.height());
    }

    private Map<String, String> runtimeVariables() {
        Map<String, String> runtime = new LinkedHashMap<>();
        runtime.put("--settings-enter-offset", "0");
        runtime.put("--settings-scroll-offset", String.valueOf(scrollY));
        return runtime;
    }

    public @Nullable McEditBox textEditor(SettingsOption.TextOption option) {
        return option == null ? null : textEditors.get(option.labelKey());
    }

    public @Nullable McEditBox colorEditor(SettingsOption.ColorOption option) {
        return colorEditors.get(option.labelKey());
    }

    public boolean isCapturingKey(SettingsOption.KeyOption option) {
        return capturingKeyOption == option;
    }

    private static SettingsOption.HeadingOption heading(String labelKey) {
        return new SettingsOption.HeadingOption(labelKey);
    }

    private static SettingsOption.TextOption text(
            String labelKey,
            String descriptionKey,
            java.util.function.Supplier<String> getter,
            java.util.function.Consumer<String> setter,
            int maxLength) {
        return new SettingsOption.TextOption(labelKey, descriptionKey, getter, setter, maxLength);
    }

    private static SettingsOption.BooleanOption bool(
            String labelKey,
            String descriptionKey,
            java.util.function.BooleanSupplier getter,
            java.util.function.Consumer<Boolean> setter) {
        return new SettingsOption.BooleanOption(labelKey, descriptionKey, getter, setter);
    }

    private static SettingsOption.BooleanOption bool(
            String labelKey,
            java.util.function.BooleanSupplier getter,
            java.util.function.Consumer<Boolean> setter) {
        return new SettingsOption.BooleanOption(labelKey, getter, setter);
    }

    private static SettingsOption.IntOption integer(
            String labelKey,
            java.util.function.IntSupplier getter,
            java.util.function.IntConsumer setter,
            int min,
            int max,
            SettingsOption.ValueFormat format) {
        return new SettingsOption.IntOption(labelKey, getter, setter, min, max, format);
    }

    private static SettingsOption.EnumOption enumeration(
            String labelKey,
            java.util.function.IntSupplier getter,
            java.util.function.IntConsumer setter,
            String... valueLabelKeys) {
        return new SettingsOption.EnumOption(labelKey, getter, setter, List.of(valueLabelKeys));
    }

    private static SettingsOption.ChoiceOption choice(
            String labelKey,
            java.util.function.Supplier<String> value,
            Runnable selectNext) {
        return new SettingsOption.ChoiceOption(labelKey, value, selectNext);
    }

    private static SettingsOption.KeyOption key(
            String labelKey,
            java.util.function.IntSupplier getter,
            java.util.function.IntConsumer setter) {
        return new SettingsOption.KeyOption(labelKey, getter, setter);
    }

    private static SettingsOption.ColorOption color(
            String labelKey,
            java.util.function.IntSupplier getter,
            java.util.function.IntConsumer setter) {
        return new SettingsOption.ColorOption(labelKey, getter, setter);
    }

    private static int toMebibytes(int bytes) {
        return Math.max(1, Math.round(bytes / (1024.0F * 1024.0F)));
    }

    private static int fromMebibytes(int value) {
        return Math.clamp(value, 1, 10) * 1024 * 1024;
    }

    private static int channelValue(int color, int channel) {
        return color >> ((2 - channel) * 8) & 0xFF;
    }

    public static String formatValue(int value, SettingsOption.ValueFormat format) {
        return switch (format) {
            case INTEGER -> Integer.toString(value);
            case PERCENT -> value + "%";
            case PIXELS -> value + " px";
            case MEBIBYTES -> value + " MiB";
        };
    }

    private static int round(double value) {
        return (int) Math.round(value);
    }

    private record ActiveSlider(SettingsOption.IntOption option, UiLayoutBox track) {
    }
}