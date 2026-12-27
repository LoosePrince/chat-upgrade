package com.chat.upgrade.mixin.client;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.LinkedHashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.chat.upgrade.bootstrap.MinecraftGuiBridge;
import com.chat.upgrade.mixin.access.ChatCommandSuggestionAreaAccess;
import com.chat.upgrade.mixin.access.ChatComposerAttachmentDragAccess;
import com.chat.upgrade.mixin.access.ChatSettingsOverlayAccess;
import com.chat.upgrade.mixin.access.VoiceRecordingInputAccess;
import com.chat.upgrade.feature.media.audio.VoiceMessageController;
import com.chat.upgrade.feature.media.audio.VoiceRecordingSession;
import com.chat.upgrade.feature.media.audio.VoiceShortcutKey;
import com.chat.upgrade.feature.media.audio.VoiceShortcutService;
import com.chat.upgrade.ui.action.UiActionHit;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.feature.ui.view.ChatComposerView;
import com.chat.upgrade.ui.layout.UiLayoutBox;
import com.chat.upgrade.ui.api.UiRuntime;
import com.chat.upgrade.feature.chat.AudioFloatingWindow;
import com.chat.upgrade.feature.chat.ChatUpgradeChatPipelineGate;
import com.chat.upgrade.feature.chat.CompactAudioOptionsMenu;
import com.chat.upgrade.bootstrap.ChatClientConfigRuntime;
import com.chat.upgrade.bootstrap.ChatUpgradeConfig;
import com.chat.upgrade.feature.chat.input.ChatComposerActions;
import com.chat.upgrade.feature.chat.input.ChatComposerLayout;
import com.chat.upgrade.feature.chat.input.ChatComposerState;
import com.chat.upgrade.feature.chat.input.ChatComposerToolbar;
import com.chat.upgrade.feature.chat.input.ChatCommandBridge;
import com.chat.upgrade.feature.chat.input.AttachmentDraft;
import com.chat.upgrade.feature.chat.input.AttachmentDraftResolver;
import com.chat.upgrade.feature.chat.input.AttachmentSendController;
import com.chat.upgrade.feature.chat.input.EmojiPickerPopover;
import com.chat.upgrade.feature.chat.input.MentionCompletionPopover;
import com.chat.upgrade.feature.chat.input.NativeFileDialogModal;
import com.chat.upgrade.feature.chat.input.PrivateMessageCommandService;
import com.chat.upgrade.feature.chat.interaction.ChatContextMenu;
import com.chat.upgrade.feature.chat.interaction.ChatGesture;
import com.chat.upgrade.feature.chat.interaction.ChatGestureArena;
import com.chat.upgrade.feature.chat.interaction.ChatGestureTarget;
import com.chat.upgrade.feature.chat.interaction.ChatMessageActionExecutor;
import com.chat.upgrade.feature.chat.interaction.ChatTextSelectionState;
import com.chat.upgrade.feature.chat.notification.MentionNotificationService;
import com.chat.upgrade.feature.chat.state.ChatReplySummary;
import com.chat.upgrade.feature.chat.surface.ChatSurfaceController;
import com.chat.upgrade.feature.chat.surface.ChatSurfaceFrame;
import com.chat.upgrade.feature.chat.surface.ChatSurfaceState;
import com.chat.upgrade.feature.settings.ChatSettingsOverlay;
import com.chat.upgrade.feature.chat.viewport.RichChatInteractionRouter;
import com.chat.upgrade.feature.media.model.InlineResourceType;

import com.chat.upgrade.api.mc.input.McCharEvent;
import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.client.McEditBox;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.text.McFormatting;
import com.chat.upgrade.api.mc.render.McGraphics;
import com.chat.upgrade.api.mc.input.McKeyEvent;
import com.chat.upgrade.api.mc.input.McMouseEvent;
import com.chat.upgrade.api.mc.input.McPreeditEvent;
import com.chat.upgrade.api.mc.text.McText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.Component;

@Mixin(ChatScreen.class)
public abstract class ChatScreenRichInputMixin extends Screen
        implements ChatCommandSuggestionAreaAccess, ChatComposerAttachmentDragAccess, ChatSettingsOverlayAccess,
        VoiceRecordingInputAccess {
    @Shadow
    protected EditBox input;

    @Shadow
    protected String initial;

    @Shadow
    protected boolean isDraft;

    @Shadow
    private boolean closeOnSubmit;

    @Shadow
    private CommandSuggestions commandSuggestions;

    @Shadow
    public abstract String normalizeChatMessage(String message);

    @Shadow
    protected abstract void handleChatInput(String message, boolean addToHistory);

    @Unique
    private void chatupgrade$handleVanillaChatInput(String message) {
        PrivateMessageCommandService.observeSubmittedCommand(message);
        handleChatInput(message, true);
    }

    @Unique
    private void chatupgrade$handlePrivateCommand(String command) {
        handleChatInput(command, true);
    }

    @Unique
    private final ChatComposerState chatupgrade$composerState = new ChatComposerState();

    @Unique
    private final ChatContextMenu chatupgrade$contextMenu = new ChatContextMenu();

    @Unique
    private final ChatSettingsOverlay chatupgrade$settingsOverlay = new ChatSettingsOverlay();

    @Unique
    private ChatComposerToolbar.State chatupgrade$toolbarState = ChatComposerToolbar.State.idle();

    @Unique
    private final VoiceMessageController chatupgrade$voiceMessages = new VoiceMessageController();

    @Unique
    private @org.jetbrains.annotations.Nullable VoiceRecordingSession.Result chatupgrade$pendingVoice;

    @Unique
    private long chatupgrade$pendingVoiceDeadlineNanos;

    @Unique
    private boolean chatupgrade$voiceShortcutHeld;

    @Unique
    private final EmojiPickerPopover chatupgrade$emojiPopover = new EmojiPickerPopover();

    @Unique
    private final MentionCompletionPopover chatupgrade$mentionCompletion = new MentionCompletionPopover();

    @Unique
    private @org.jetbrains.annotations.Nullable AttachmentDraft chatupgrade$draggedAttachment;

    @Unique
    private McEditBox chatupgrade$emojiSearchBox;

    @Unique
    private boolean chatupgrade$emojiSearchVisibleBeforeRender;

    protected ChatScreenRichInputMixin(Component title) {
        super(title);
    }

    @Inject(method = "init()V", at = @At("TAIL"))
    private void chatupgrade$initAttachmentControls(CallbackInfo ci) {
        ChatSurfaceController.onChatScreenOpened(this.width, this.height);
        chatupgrade$emojiSearchBox = McEditBox.create(
                McFont.of(this.font),
                0,
                0,
                100,
                16,
                McText.translatable("chatupgrade.emoji.picker.search_hint"));
        chatupgrade$emojiSearchBox.setBordered(false);
        chatupgrade$emojiSearchBox.setHint(McText.translatable("chatupgrade.emoji.picker.search_hint"));
        chatupgrade$emojiSearchBox.setVisible(false);
        chatupgrade$emojiSearchBox.setResponder(chatupgrade$emojiPopover::setSearchQuery);
        this.addRenderableWidget(chatupgrade$emojiSearchBox.unwrap());
        chatupgrade$restoreComposerFocus();
        chatupgrade$refreshControls();
        chatupgrade$layoutComposerControls();
    }

    @Inject(method = "keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z", at = @At("HEAD"), cancellable = true)
    private void chatupgrade$handleVoiceShortcut(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        int shortcut = ChatUpgradeConfig.get().voiceShortcutKey;
        if (!VoiceShortcutKey.isBindable(shortcut) || event.key() != shortcut || !chatupgrade$canUseVoiceShortcut()) {
            return;
        }
        if (chatupgrade$voiceShortcutHeld) {
            cir.setReturnValue(true);
            return;
        }
        chatupgrade$voiceShortcutHeld = true;
        if (chatupgrade$pendingVoice != null) {
            if (event.hasShiftDown()) {
                chatupgrade$attachVoice(chatupgrade$pendingVoice);
            } else {
                chatupgrade$clearPendingVoice();
                chatupgrade$systemMessage(McText.translatable("chatupgrade.voice.cancelled").withStyle(McFormatting.GRAY));
            }
            cir.setReturnValue(true);
            return;
        }
        if (chatupgrade$voiceMessages.start(VoiceMessageController.Origin.SHORTCUT)) {
            chatupgrade$refreshControls();
        }
        cir.setReturnValue(true);
    }

    @Inject(method = "keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z", at = @At("HEAD"), cancellable = true)
    private void chatupgrade$completeMention(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (chatupgrade$settingsOverlay.isOpen()
                || chatupgrade$emojiPopover.isVisible()
                || chatupgrade$contextMenu.isOpen()
                || input == null) {
            chatupgrade$mentionCompletion.close();
            return;
        }
        chatupgrade$mentionCompletion.refresh(McClient.of(this.minecraft), McEditBox.of(input));
        if (chatupgrade$mentionCompletion.keyPressed(McKeyEvent.of(event), McEditBox.of(input))) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z", at = @At("HEAD"), cancellable = true)
    private void chatupgrade$closeOverlayOnEscape(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (CompactAudioOptionsMenu.isVisible()) {
            CompactAudioOptionsMenu.close();
            if (event.isEscape()) {
                cir.setReturnValue(true);
                return;
            }
        }
        if (chatupgrade$settingsOverlay.isOpen()) {
            boolean wasOpen = true;
            chatupgrade$settingsOverlay.keyPressed(McKeyEvent.of(event));
            if (wasOpen && !chatupgrade$settingsOverlay.isOpen()) {
                chatupgrade$restoreComposerFocus();
                chatupgrade$refreshControls();
            }
            cir.setReturnValue(true);
            return;
        }
        if (!event.isEscape()) {
            if (ChatUpgradeChatPipelineGate.isTakeoverMode()
                    && event.isCopy()
                    && ChatTextSelectionState.hasSelection()
                    && ChatSurfaceController.state().focusOwner() == ChatSurfaceState.FocusOwner.TIMELINE) {
                ChatTextSelectionState.copySelection(McClient.of(this.minecraft));
                cir.setReturnValue(true);
            } else if (ChatUpgradeChatPipelineGate.isTakeoverMode()
                    && chatupgrade$contextMenu.isOpen()) {
                cir.setReturnValue(true);
            }
            return;
        }
        RichChatInteractionRouter.cancelAllPointerCapture();
        if (chatupgrade$contextMenu.isOpen()) {
            chatupgrade$contextMenu.close();
            ChatSurfaceController.setOverlay(ChatSurfaceState.Overlay.NONE);
            chatupgrade$restoreComposerFocus();
            cir.setReturnValue(true);
            return;
        }
        if (chatupgrade$emojiPopover.isVisible()) {
            chatupgrade$emojiPopover.close();
            chatupgrade$hideEmojiSearchBox();
            ChatSurfaceController.setOverlay(ChatSurfaceState.Overlay.NONE);
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z", at = @At("HEAD"), cancellable = true)
    private void chatupgrade$handleEmojiPopoverMouseClick(
            MouseButtonEvent event,
            boolean doubleClick,
            CallbackInfoReturnable<Boolean> cir) {
        chatupgrade$mentionCompletion.refresh(McClient.of(this.minecraft), McEditBox.of(input));
        if (chatupgrade$mentionCompletion.mouseClicked(McMouseEvent.of(event), McEditBox.of(input))) {
            cir.setReturnValue(true);
            return;
        }
        if (CompactAudioOptionsMenu.mouseClicked(McMouseEvent.of(event), McFont.of(this.font), this.width, this.height)) {
            cir.setReturnValue(true);
            return;
        }
        if (chatupgrade$settingsOverlay.isOpen()) {
            boolean wasOpen = true;
            chatupgrade$settingsOverlay.mouseClicked(McMouseEvent.of(event), doubleClick, this.width, this.height);
            if (wasOpen && !chatupgrade$settingsOverlay.isOpen()) {
                chatupgrade$restoreComposerFocus();
                chatupgrade$refreshControls();
            }
            cir.setReturnValue(true);
            return;
        }
        if (ChatUpgradeChatPipelineGate.isTakeoverMode()
                && ChatSurfaceController.toggleMessageGroupSidebarAt(event.x(), event.y(), event.button())) {
            RichChatInteractionRouter.cancelAllPointerCapture();
            chatupgrade$closeContextMenu();
            chatupgrade$restoreComposerFocus();
            chatupgrade$refreshControls();
            cir.setReturnValue(true);
            return;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT
                && chatupgrade$settingsButtonFrame().settingsButtonBounds()
                        .contains((int) Math.round(event.x()), (int) Math.round(event.y()))) {
            chatupgrade$openSettingsOverlay();
            cir.setReturnValue(true);
            return;
        }
        if (ChatUpgradeChatPipelineGate.isTakeoverMode()
                && ChatSurfaceController.selectMessageGroupAt(event.x(), event.y(), event.button())) {
            chatupgrade$closeContextMenu();
            chatupgrade$restoreComposerFocus();
            chatupgrade$refreshControls();
            cir.setReturnValue(true);
            return;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT
                && chatupgrade$dispatchComposerPointer(event.x(), event.y(), event.button())) {
            cir.setReturnValue(true);
            return;
        }
        if (ChatUpgradeChatPipelineGate.isTakeoverMode()) {
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT
                    && !chatupgrade$contextMenu.isOpen()
                    && chatupgrade$composerBounds()
                            .contains((int) Math.round(event.x()), (int) Math.round(event.y()))) {
                ChatTextSelectionState.clear();
                chatupgrade$restoreComposerFocus();
            }
            if (chatupgrade$emojiPopover.isVisible() && !chatupgrade$isEmojiButtonClick(event.x(), event.y())) {
                if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
                    chatupgrade$emojiPopover.close();
                    chatupgrade$hideEmojiSearchBox();
                    ChatSurfaceController.setOverlay(ChatSurfaceState.Overlay.NONE);
                    cir.setReturnValue(true);
                    return;
                }
                if (chatupgrade$emojiPopover.isSearchFocused(
                        event.x(),
                        event.y(),
                        this.width,
                        this.height,
                        chatupgrade$emojiButtonX(),
                        chatupgrade$emojiButtonY(),
                        chatupgrade$emojiButtonWidth())) {
                    if (chatupgrade$emojiSearchBox != null) {
                        chatupgrade$focusEmojiSearchBox();
                    }
                    cir.setReturnValue(true);
                    return;
                }
                EmojiPickerPopover.ClickResult emojiResult = chatupgrade$emojiPopover.mouseClicked(
                        McMouseEvent.of(event),
                        this.width,
                        this.height,
                        chatupgrade$emojiButtonX(),
                        chatupgrade$emojiButtonY(),
                        chatupgrade$emojiButtonWidth());
                if (emojiResult.insertionText() != null) {
                    chatupgrade$insertInputText(emojiResult.insertionText());
                }
                if (emojiResult.close()) {
                    chatupgrade$emojiPopover.close();
                    chatupgrade$hideEmojiSearchBox();
                    ChatSurfaceController.setOverlay(ChatSurfaceState.Overlay.NONE);
                }
                if (emojiResult.handled() || emojiResult.close()) {
                    cir.setReturnValue(true);
                    return;
                }
            }
            if (chatupgrade$contextMenu.isOpen() && event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
                chatupgrade$closeContextMenu();
                cir.setReturnValue(true);
                return;
            }
            ChatContextMenu.ClickResult contextResult = chatupgrade$contextMenu.mouseClicked(
                    event.x(), event.y(), event.button(), McFont.of(this.font), this.width, this.height);
            if (contextResult.handled()) {
                if (contextResult.selection() != null) {
                    chatupgrade$applyContextSelection(contextResult.selection());
                } else {
                    ChatSurfaceController.setOverlay(ChatSurfaceState.Overlay.NONE);
                    chatupgrade$restoreComposerFocus();
                }
                cir.setReturnValue(true);
                return;
            }
            if (AudioFloatingWindow.contains(
                    event.x(), event.y(), this.width, this.height)) {
                return;
            }
            if (ChatGestureArena.hasCapture()) {
                cir.setReturnValue(true);
                return;
            }
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT
                    && ChatUpgradeChatPipelineGate.isTakeoverMode()
                    && chatupgrade$beginAttachmentDragAt(event.x(), event.y())) {
                cir.setReturnValue(true);
                return;
            }
            if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                chatupgrade$contextMenu.close();
                ChatGestureTarget target = RichChatInteractionRouter.targetForScreenGesture(
                        (int) Math.round(event.x()),
                        (int) Math.round(event.y()),
                        ChatGesture.SECONDARY);
                if (target != null && chatupgrade$openContextMenu(target, event.x(), event.y())) {
                    cir.setReturnValue(true);
                    return;
                }
                ChatSurfaceController.setOverlay(ChatSurfaceState.Overlay.NONE);
            }
            if (ChatSurfaceController.pointerPressed(event.x(), event.y(), event.button())) {
                RichChatInteractionRouter.cancelPointerCapture();
                chatupgrade$closeContextMenu();
                cir.setReturnValue(true);
                return;
            }
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT
                    && RichChatInteractionRouter.beginPointerAtScreen(
                            (int) Math.round(event.x()),
                            (int) Math.round(event.y()))) {
                ChatSurfaceController.setFocusOwner(ChatSurfaceState.FocusOwner.TIMELINE);
                cir.setReturnValue(true);
                return;
            }
        }
        if (!chatupgrade$emojiPopover.isVisible() || chatupgrade$isEmojiButtonClick(event.x(), event.y())) {
            return;
        }
        EmojiPickerPopover.ClickResult result = chatupgrade$emojiPopover.mouseClicked(
                McMouseEvent.of(event),
                this.width,
                this.height,
                chatupgrade$emojiButtonX(),
                chatupgrade$emojiButtonY(),
                chatupgrade$emojiButtonWidth());
        if (result.insertionText() != null) {
            chatupgrade$insertInputText(result.insertionText());
        }
        if (result.close()) {
            chatupgrade$emojiPopover.close();
            chatupgrade$hideEmojiSearchBox();
            ChatSurfaceController.setOverlay(ChatSurfaceState.Overlay.NONE);
        }
        if (result.handled()) {
            cir.setReturnValue(true);
        }
    }

    @Override
    public UiBounds chatupgrade$commandSuggestionArea() {
        if (input == null) {
            return new UiBounds(4, 0, Math.max(5, this.width - 4), Math.max(1, this.height - 12));
        }
        int left = input.getScreenX(0);
        return new UiBounds(
                left,
                0,
                left + Math.max(1, input.getInnerWidth()),
                Math.max(1, input.getY()));
    }

    @Override
    public boolean chatupgrade$isSettingsOverlayOpen() {
        return chatupgrade$settingsOverlay.isOpen();
    }

    @Override
    public boolean chatupgrade$updateSettingsDrag(MouseButtonEvent event, double dx, double dy) {
        return chatupgrade$settingsOverlay.mouseDragged(McMouseEvent.of(event), dx, dy);
    }

    @Override
    public boolean chatupgrade$releaseSettingsDrag(MouseButtonEvent event) {
        return chatupgrade$settingsOverlay.mouseReleased(McMouseEvent.of(event));
    }

    @Override
    public boolean chatupgrade$settingsCharTyped(CharacterEvent event) {
        return chatupgrade$settingsOverlay.charTyped(McCharEvent.of(event));
    }

    @Override
    public boolean chatupgrade$settingsPreeditUpdated(PreeditEvent event) {
        return chatupgrade$settingsOverlay.preeditUpdated(McPreeditEvent.of(event));
    }

    @Override
    public boolean chatupgrade$releaseVoiceMouse(int button) {
        if (button != InputConstants.MOUSE_BUTTON_LEFT || !chatupgrade$voiceMessages.recording(VoiceMessageController.Origin.BUTTON)) {
            return false;
        }
        chatupgrade$voiceMessages.release(VoiceMessageController.Origin.BUTTON);
        chatupgrade$refreshControls();
        return true;
    }

    @Override
    public boolean chatupgrade$releaseVoiceShortcut(int key) {
        int shortcut = ChatUpgradeConfig.get().voiceShortcutKey;
        if (key != shortcut || !chatupgrade$voiceShortcutHeld) {
            return false;
        }
        chatupgrade$voiceShortcutHeld = false;
        if (chatupgrade$voiceMessages.recording(VoiceMessageController.Origin.SHORTCUT)) {
            chatupgrade$voiceMessages.release(VoiceMessageController.Origin.SHORTCUT);
        }
        chatupgrade$refreshControls();
        return true;
    }

    @Unique
    private boolean chatupgrade$canUseVoiceShortcut() {
        return input != null
                && !chatupgrade$settingsOverlay.isOpen()
                && !chatupgrade$emojiPopover.isVisible()
                && !chatupgrade$contextMenu.isOpen()
                && !NativeFileDialogModal.isActive();
    }

    @Unique
    private void chatupgrade$startButtonVoice() {
        if (!chatupgrade$toolbarState.voiceEnabled() || chatupgrade$settingsOverlay.isOpen()) {
            return;
        }
        if (chatupgrade$voiceMessages.start(VoiceMessageController.Origin.BUTTON)) {
            chatupgrade$refreshControls();
        }
    }

    @Unique
    private void chatupgrade$consumeVoiceCompletion() {
        chatupgrade$voiceMessages.takeCompletion().ifPresent(completion -> {
            VoiceRecordingSession.Result result = completion.result();
            switch (result.kind()) {
                case READY -> {
                    if (completion.origin() == VoiceMessageController.Origin.BUTTON) {
                        chatupgrade$attachVoice(result);
                    } else {
                        chatupgrade$pendingVoice = result;
                        chatupgrade$pendingVoiceDeadlineNanos = System.nanoTime() + 10_000_000_000L;
                    }
                }
                case TOO_SHORT -> chatupgrade$systemMessage(McText.translatable("chatupgrade.voice.too_short")
                        .withStyle(McFormatting.RED));
                case SILENT -> chatupgrade$systemMessage(McText.translatable(
                        "chatupgrade.voice.silent",
                        result.inputDevice()).withStyle(McFormatting.RED));
                case FAILED -> chatupgrade$systemMessage(McText.translatable("chatupgrade.voice.failed")
                        .withStyle(McFormatting.RED));
                case CANCELLED -> {
                }
            }
        });
    }

    @Unique
    private void chatupgrade$attachVoice(VoiceRecordingSession.Result result) {
        if (result.wavBytes().length > ChatUpgradeConfig.get().maxUploadBytes) {
            chatupgrade$systemMessage(McText.translatable(
                    "chatupgrade.upload.too_large",
                    ChatUpgradeConfig.formatBytesHuman(ChatUpgradeConfig.get().maxUploadBytes),
                    ChatUpgradeConfig.formatBytesHuman(result.wavBytes().length)).withStyle(McFormatting.RED));
            chatupgrade$clearPendingVoice();
            return;
        }
        String displayName = result.fileName().endsWith(".wav")
                ? result.fileName().substring(0, result.fileName().length() - 4)
                : result.fileName();
        AttachmentDraft draft = AttachmentDraft.fromBytes(
                InlineResourceType.AUDIO,
                result.wavBytes(),
                result.fileName(),
                displayName,
                AttachmentDraft.Source.RECORDING,
                "audio/wav");
        chatupgrade$clearPendingVoice();
        chatupgrade$setDraft(draft);
    }

    @Unique
    private void chatupgrade$expirePendingVoice() {
        if (chatupgrade$pendingVoice != null && System.nanoTime() >= chatupgrade$pendingVoiceDeadlineNanos) {
            chatupgrade$clearPendingVoice();
            chatupgrade$systemMessage(McText.translatable("chatupgrade.voice.timeout").withStyle(McFormatting.GRAY));
        }
    }

    @Unique
    private void chatupgrade$clearPendingVoice() {
        chatupgrade$pendingVoice = null;
        chatupgrade$pendingVoiceDeadlineNanos = 0L;
    }

    @Unique
    private void chatupgrade$renderVoiceShortcutPrompt(GuiGraphicsExtractor graphics) {
        if (!chatupgrade$settingsOverlay.isOpen()) {
            VoiceShortcutService.renderPrompt(McGraphics.of(graphics), McFont.of(this.font), this.width, this.height);
        }
    }

    @Override
    public boolean chatupgrade$updateAttachmentDrag(double mouseX, double mouseY, int button) {
        if (button != InputConstants.MOUSE_BUTTON_LEFT || chatupgrade$draggedAttachment == null
                || !ChatGestureArena.isCapturedBy(ChatGestureArena.Owner.ATTACHMENT_TRAY)
                || !ChatUpgradeChatPipelineGate.isTakeoverMode()) {
            return false;
        }
        UiActionHit hit = chatupgrade$composerActionAt(mouseX, mouseY);
        if (hit != null && ("composer.chip".equals(hit.action()) || "composer.remove-chip".equals(hit.action()))) {
            int index = chatupgrade$parseIndex(hit.args());
            java.util.List<AttachmentDraft> drafts = chatupgrade$composerState.drafts();
            if (index >= 0 && index < drafts.size()) {
                chatupgrade$composerState.moveDraftBefore(chatupgrade$draggedAttachment, drafts.get(index));
            }
        }
        UiLayoutBox tray = chatupgrade$composerBoundsOf("attachments");
        if (tray != null && mouseX > tray.right()) {
            chatupgrade$composerState.moveDraftToEnd(chatupgrade$draggedAttachment);
        }
        return true;
    }

    @Inject(method = "mouseScrolled(DDDD)Z", at = @At("HEAD"), cancellable = true)
    private void chatupgrade$handleEmojiPopoverMouseScroll(
            double mouseX,
            double mouseY,
            double scrollX,
            double scrollY,
            CallbackInfoReturnable<Boolean> cir) {
        if (CompactAudioOptionsMenu.isVisible()) {
            CompactAudioOptionsMenu.close();
            cir.setReturnValue(true);
            return;
        }
        if (chatupgrade$settingsOverlay.isOpen()) {
            chatupgrade$settingsOverlay.mouseScrolled(
                    mouseX,
                    mouseY,
                    scrollY,
                    this.width,
                    this.height);
            cir.setReturnValue(true);
            return;
        }
        if (ChatUpgradeChatPipelineGate.isTakeoverMode()
                && ChatSurfaceController.scrollMessageGroupsAt(mouseX, mouseY, scrollY)) {
            cir.setReturnValue(true);
            return;
        }
        if (ChatUpgradeChatPipelineGate.isTakeoverMode() && chatupgrade$contextMenu.isOpen()) {
            cir.setReturnValue(true);
            return;
        }
        if (!chatupgrade$emojiPopover.isVisible()) {
            return;
        }
        if (chatupgrade$emojiPopover.mouseScrolled(
                mouseX,
                mouseY,
                scrollY,
                this.width,
                this.height,
                chatupgrade$emojiButtonX(),
                chatupgrade$emojiButtonY(),
                chatupgrade$emojiButtonWidth())) {
            cir.setReturnValue(true);
            return;
        }
        // An open popover owns the wheel even when the pointer is outside its panel.
        cir.setReturnValue(true);
    }

    @Inject(method = "removed()V", at = @At("HEAD"))
    private void chatupgrade$closeOverlaysOnRemoved(CallbackInfo ci) {
        chatupgrade$voiceMessages.cancel();
        chatupgrade$clearPendingVoice();
        chatupgrade$voiceShortcutHeld = false;
        chatupgrade$settingsOverlay.cancel();
        CompactAudioOptionsMenu.close();
        chatupgrade$emojiPopover.close();
        chatupgrade$mentionCompletion.close();
        chatupgrade$contextMenu.close();
        RichChatInteractionRouter.cancelAllPointerCapture();
        ChatTextSelectionState.clear();
        chatupgrade$composerState.clearForScreenClose();
        ChatSurfaceController.onChatScreenClosed();
    }

    @Inject(method = "keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z", at = @At("HEAD"), cancellable = true)
    private void chatupgrade$pasteAttachment(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (!event.isPaste()) {
            return;
        }
        if (chatupgrade$emojiPopover.isVisible()
                && chatupgrade$emojiSearchBox != null
                && chatupgrade$emojiSearchBox.isFocused()) {
            return;
        }
        AttachmentDraftResolver.ResolveResult result = AttachmentDraftResolver.fromClipboard();
        if (result.draft().isPresent()) {
            chatupgrade$setDraft(result.draft().get());
            cir.setReturnValue(true);
            return;
        }
        if (result.consumesInput()) {
            result.message().ifPresent(this::chatupgrade$systemMessage);
            cir.setReturnValue(true);
            return;
        }
        if (chatupgrade$emojiPopover.isVisible()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(
            method = "keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/input/KeyEvent;isConfirmation()Z"),
            cancellable = true)
    private void chatupgrade$sendAttachmentOnEnter(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (!event.isConfirmation()) {
            return;
        }
        if (chatupgrade$emojiPopover.isVisible()
                && chatupgrade$emojiSearchBox != null
                && chatupgrade$emojiSearchBox.isFocused()) {
            cir.setReturnValue(true);
            return;
        }
        if (chatupgrade$composerState.isUploading()) {
            cir.setReturnValue(true);
            return;
        }
        if (ChatUpgradeChatPipelineGate.isTakeoverMode()
                && ChatCommandBridge.isCommand(input == null ? "" : input.getValue())
                && (input == null || input.getValue().trim().length() <= 1)) {
            cir.setReturnValue(true);
            return;
        }
        if (chatupgrade$submitPrivateMessageIfActive(input == null ? "" : input.getValue())) {
            cir.setReturnValue(true);
            return;
        }
        if (chatupgrade$shouldSendPlainTextTakeover()) {
            ChatTextSelectionState.clear();
            if (commandSuggestions == null || !commandSuggestions.hasAllowedInput()) {
                cir.setReturnValue(true);
                return;
            }
            String normalizedMessage = normalizeChatMessage(input.getValue());
            ChatReplySummary replyTarget = chatupgrade$composerState.replyTarget().orElse(null);
            String replyMessageId = replyTarget == null ? "" : replyTarget.messageId();
            if (AttachmentSendController.sendTextOnlyTakeover(normalizedMessage, replyMessageId)) {
                chatupgrade$composerState.clearReplyIfCurrent(replyTarget);
                chatupgrade$finishSuccessfulSubmit(normalizedMessage);
            } else {
                chatupgrade$systemMessage(McText.translatable("chatupgrade.error.not_connected").withStyle(McFormatting.RED));
            }
            cir.setReturnValue(true);
            return;
        }
        if (!chatupgrade$shouldHandleSubmitInCurrentMode()) {
            return;
        }
        ChatTextSelectionState.clear();
        String submittedMessage = input.getValue();
        AttachmentSendController.SendStartResult result = AttachmentSendController.sendCurrentDraft(
                chatupgrade$composerState,
                submittedMessage,
                chatupgrade$privateAttachmentSubmitter(),
                (finish, message) -> {
                    message.ifPresent(this::chatupgrade$systemMessage);
                    chatupgrade$refreshControls();
                    if (finish == AttachmentSendController.SendFinishResult.SENT) {
                        chatupgrade$finishSuccessfulAttachmentSubmit(submittedMessage);
                    }
                });
        chatupgrade$handleSendStartResult(result);
        chatupgrade$refreshControls();
        cir.setReturnValue(true);
    }

    //? if >=26.4 {
    @Inject(method = "extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", at = @At("TAIL"))
    private void chatupgrade$paintChatScreenMask(
            GuiGraphicsExtractor graphics,
            CallbackInfo ci) {
        chatupgrade$paintChatScreenMaskImpl(graphics);
    }
    //? } else {
    /* @Inject(method = "extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", at = @At("TAIL")) */
    /* private void chatupgrade$paintChatScreenMask( */
            /* GuiGraphicsExtractor graphics, */
            /* int mouseX, */
            /* int mouseY, */
            /* float partialTick, */
            /* CallbackInfo ci) { */
        /* chatupgrade$paintChatScreenMaskImpl(graphics); */
    /* } */
    //? }

    private void chatupgrade$paintChatScreenMaskImpl(GuiGraphicsExtractor graphics) {
        if (ChatClientConfigRuntime.uiPreferences().screenMaskEnabled()) {
            UiRuntime.renderSurface(
                    UiDocuments.SCREEN_SCRIM,
                    McGraphics.of(graphics),
                    McFont.of(this.font),
                    Map.of("width", this.width, "height", this.height, "color", 0x66000000));
        }
    }

    @Redirect(
            //? if >=26.4 {
            method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
            //? } else {
            /* method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", */
            //? }
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V",
                    ordinal = 0))
    private void chatupgrade$renderVanillaInputBackground(
            GuiGraphicsExtractor graphics,
            int left,
            int top,
            int right,
            int bottom,
            int color) {
        if (!ChatUpgradeChatPipelineGate.isTakeoverMode() || chatupgrade$usesVanillaStyleInput()) {
            graphics.fill(left, top, right, bottom, color);
        }
    }

    //? if >=26.4 {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", at = @At("HEAD"))
    private void chatupgrade$prepareComposerRender(
            GuiGraphicsExtractor graphics,
            CallbackInfo ci) {
        chatupgrade$prepareComposerRenderImpl(graphics);
    }
    //? } else {
    /* @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", at = @At("HEAD")) */
    /* private void chatupgrade$prepareComposerRender( */
            /* GuiGraphicsExtractor graphics, */
            /* int mouseX, */
            /* int mouseY, */
            /* float partialTick, */
            /* CallbackInfo ci) { */
        /* chatupgrade$prepareComposerRenderImpl(graphics); */
    /* } */
    //? }

    private void chatupgrade$prepareComposerRenderImpl(GuiGraphicsExtractor graphics) {
        chatupgrade$consumeVoiceCompletion();
        chatupgrade$expirePendingVoice();
        chatupgrade$refreshControls();
        chatupgrade$layoutComposerControls();
        if (chatupgrade$settingsOverlay.isOpen()
                || chatupgrade$emojiPopover.isVisible()
                || chatupgrade$contextMenu.isOpen()) {
            chatupgrade$mentionCompletion.close();
        } else {
            chatupgrade$mentionCompletion.refresh(McClient.of(this.minecraft), McEditBox.of(input));
        }
        chatupgrade$layoutEmojiSearchBox();
        if (chatupgrade$emojiSearchBox != null) {
            chatupgrade$emojiSearchVisibleBeforeRender = chatupgrade$emojiSearchBox.isVisible();
            chatupgrade$emojiSearchBox.setVisible(false);
        }
    }

    //? if >=26.4 {
    @Inject(
            method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
                    shift = At.Shift.BEFORE))
    private void chatupgrade$renderInputPlaceholder(
            GuiGraphicsExtractor graphics,
            CallbackInfo ci) {
        chatupgrade$renderInputPlaceholderImpl(graphics);
    }
    //? } else {
    /* @Inject( */
            /* method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", */
            /* at = @At( */
                    /* value = "INVOKE", */
                    /* target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", */
                    /* shift = At.Shift.BEFORE)) */
    /* private void chatupgrade$renderInputPlaceholder( */
            /* GuiGraphicsExtractor graphics, */
            /* int mouseX, */
            /* int mouseY, */
            /* float partialTick, */
            /* CallbackInfo ci) { */
        /* chatupgrade$renderInputPlaceholderImpl(graphics); */
    /* } */
    //? }

    private void chatupgrade$renderInputPlaceholderImpl(GuiGraphicsExtractor graphics) {
        if (input == null || !input.isVisible()) {
            return;
        }
        UiRuntime.renderSurface(
                UiDocuments.CHAT_COMPOSER_PLACEHOLDER,
                McGraphics.of(graphics),
                McFont.of(this.font),
                Map.of(
                        "appearance", ChatSurfaceController.state().appearance(),
                        "inputBounds", UiBounds.ofSize(
                                input.getX(),
                                input.getY(),
                                input.getWidth(),
                                McFont.of(this.font).lineHeight()),
                        "currentValue", input.getValue(),
                        "placeholder", ChatClientConfigRuntime.uiPreferences().resolvedInputPlaceholder()));
    }

    //? if >=26.4 {
    @Inject(
            method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/CommandSuggestions;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
                    shift = At.Shift.BEFORE))
    private void chatupgrade$renderComposerBelowSuggestions(
            GuiGraphicsExtractor graphics,
            CallbackInfo ci) {
        chatupgrade$renderComposerBelowSuggestionsImpl(graphics, graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
    }
    //? } else {
    /* @Inject( */
            /* method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", */
            /* at = @At( */
                    /* value = "INVOKE", */
                    /* target = "Lnet/minecraft/client/gui/components/CommandSuggestions;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;II)V", */
                    /* shift = At.Shift.BEFORE)) */
    /* private void chatupgrade$renderComposerBelowSuggestions( */
            /* GuiGraphicsExtractor graphics, */
            /* int mouseX, */
            /* int mouseY, */
            /* float partialTick, */
            /* CallbackInfo ci) { */
        /* chatupgrade$renderComposerBelowSuggestionsImpl(graphics, mouseX, mouseY, partialTick); */
    /* } */
    //? }

    private void chatupgrade$renderComposerBelowSuggestionsImpl(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick) {
        boolean takeover = ChatUpgradeChatPipelineGate.isTakeoverMode();
        if (!takeover) {
            UiRuntime.renderSurface(
                    UiDocuments.CHAT_SETTINGS_BUTTON,
                    McGraphics.of(graphics),
                    McFont.of(this.font),
                    Map.of("frame", chatupgrade$settingsButtonFrame()));
        }
        Map<String, Object> composerVariables = chatupgrade$composerVariables(null);
        composerVariables.put("mouseX", mouseX);
        composerVariables.put("mouseY", mouseY);
        UiRuntime.renderSurface(
                UiDocuments.CHAT_COMPOSER,
                McGraphics.of(graphics),
                McFont.of(this.font),
                mouseX,
                mouseY,
                partialTick,
                composerVariables);
    }

    //? if >=26.4 {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", at = @At("TAIL"))
    private void chatupgrade$renderComposerOverlays(
            GuiGraphicsExtractor graphics,
            CallbackInfo ci) {
        chatupgrade$renderComposerOverlaysImpl(graphics, graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
    }
    //? } else {
    /* @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", at = @At("TAIL")) */
    /* private void chatupgrade$renderComposerOverlays( */
            /* GuiGraphicsExtractor graphics, */
            /* int mouseX, */
            /* int mouseY, */
            /* float partialTick, */
            /* CallbackInfo ci) { */
        /* chatupgrade$renderComposerOverlaysImpl(graphics, mouseX, mouseY, partialTick); */
    /* } */
    //? }

    private void chatupgrade$renderComposerOverlaysImpl(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick) {
        if (chatupgrade$emojiSearchBox != null) {
            chatupgrade$emojiSearchBox.setVisible(chatupgrade$emojiSearchVisibleBeforeRender);
        }
        UiRuntime.renderSurface(
                UiDocuments.EMOJI_PICKER,
                McGraphics.of(graphics),
                McFont.of(this.font),
                mouseX,
                mouseY,
                partialTick,
                Map.of(
                        "picker", chatupgrade$emojiPopover,
                        "mouseX", mouseX,
                        "mouseY", mouseY,
                        "screenWidth", this.width,
                        "screenHeight", this.height,
                        "anchorX", chatupgrade$emojiButtonX(),
                        "anchorY", chatupgrade$emojiButtonY(),
                        "anchorWidth", chatupgrade$emojiButtonWidth()));
        if (chatupgrade$emojiSearchBox != null && chatupgrade$emojiSearchBox.isVisible()) {
            chatupgrade$emojiSearchBox.extractWidgetRenderState(McGraphics.of(graphics), mouseX, mouseY, partialTick);
        }
        UiRuntime.renderSurface(
                UiDocuments.MENTION_COMPLETION,
                McGraphics.of(graphics),
                McFont.of(this.font),
                mouseX,
                mouseY,
                partialTick,
                Map.of(
                        "popover", chatupgrade$mentionCompletion,
                        "input", McEditBox.of(input),
                        "mouseX", mouseX,
                        "mouseY", mouseY,
                        "screenWidth", this.width,
                        "screenHeight", this.height));
        UiRuntime.renderSurface(
                UiDocuments.COMPACT_AUDIO_OPTIONS,
                McGraphics.of(graphics),
                McFont.of(this.font),
                mouseX,
                mouseY,
                partialTick,
                Map.of(
                        "mouseX", mouseX,
                        "mouseY", mouseY,
                        "screenWidth", this.width,
                        "screenHeight", this.height));
        UiRuntime.renderSurface(
                UiDocuments.CHAT_CONTEXT_MENU,
                McGraphics.of(graphics),
                McFont.of(this.font),
                mouseX,
                mouseY,
                partialTick,
                Map.of(
                        "menu", chatupgrade$contextMenu,
                        "appearance", ChatSurfaceController.state().appearance(),
                        "mouseX", mouseX,
                        "mouseY", mouseY));
        UiRuntime.renderSurface(
                UiDocuments.SETTINGS_OVERLAY,
                McGraphics.of(graphics),
                McFont.of(this.font),
                mouseX,
                mouseY,
                partialTick,
                Map.of(
                        "overlay", chatupgrade$settingsOverlay,
                        "mouseX", mouseX,
                        "mouseY", mouseY,
                        "width", this.width,
                        "height", this.height));
        chatupgrade$renderVoiceShortcutPrompt(graphics);
        UiRuntime.renderSurface(
                UiDocuments.MENTION_NOTIFICATION,
                McGraphics.of(graphics),
                McFont.of(this.font),
                Map.of(
                        "width", this.width,
                        "height", this.height,
                        "mode", chatupgrade$settingsOverlay.isOpen() ? "passthrough" : "chat"));
    }

    @Unique
    private @org.jetbrains.annotations.Nullable AttachmentSendController.PrivateAttachmentSubmitter
            chatupgrade$privateAttachmentSubmitter() {
        java.util.UUID peerId = PrivateMessageCommandService.activePeerId();
        if (peerId == null) {
            return null;
        }
        String peerPlayerId = PrivateMessageCommandService.activePeerPlayerId();
        return message -> PrivateMessageCommandService.sendToPeer(
                peerId,
                peerPlayerId,
                message,
                this::chatupgrade$handlePrivateCommand);
    }

    @Unique
    private boolean chatupgrade$submitPrivateMessageIfActive(String submittedMessage) {
        if (!ChatUpgradeChatPipelineGate.isTakeoverMode()
                || !PrivateMessageCommandService.privateConversationActive()
                || ChatCommandBridge.isCommand(submittedMessage)) {
            return false;
        }
        if (chatupgrade$composerState.hasDraft()) {
            return false;
        }
        String normalizedMessage = normalizeChatMessage(submittedMessage == null ? "" : submittedMessage);
        if (normalizedMessage.isBlank()) {
            return true;
        }
        if (!PrivateMessageCommandService.sendToActivePeer(
                normalizedMessage,
                this::chatupgrade$handlePrivateCommand)) {
            return true;
        }
        chatupgrade$composerState.clearReplyTarget();
        chatupgrade$finishSuccessfulSubmit(submittedMessage);
        return true;
    }

    @Unique
    private boolean chatupgrade$shouldSendPlainTextTakeover() {
        if (chatupgrade$composerState.hasDraft()) {
            return false;
        }
        if (ChatUpgradeConfig.get().chatInputMode != ChatUpgradeConfig.ChatInputMode.TAKEOVER) {
            return false;
        }
        String value = input == null ? "" : input.getValue().trim();
        return !value.isEmpty() && !value.startsWith("/");
    }

    @Unique
    private boolean chatupgrade$shouldHandleSubmitInCurrentMode() {
        if (!chatupgrade$composerState.hasDraft()) {
            return false;
        }
        String value = input == null ? "" : input.getValue().trim();
        return !value.startsWith("/");
    }

    @Unique
    private void chatupgrade$submitFromOwnedButton() {
        if (!ChatUpgradeChatPipelineGate.isTakeoverMode()
                || input == null
                || chatupgrade$composerState.isUploading()) {
            return;
        }
        String submittedMessage = input.getValue();
        boolean privatePlainText = PrivateMessageCommandService.privateConversationActive()
                && !ChatCommandBridge.isCommand(submittedMessage);
        if (!privatePlainText
                && (commandSuggestions == null || !commandSuggestions.hasAllowedInput())) {
            return;
        }
        if (submittedMessage.trim().isEmpty() && !chatupgrade$composerState.hasDraft()) {
            return;
        }
        ChatTextSelectionState.clear();
        if (ChatCommandBridge.isCommand(submittedMessage)) {
            if (ChatCommandBridge.execute(submittedMessage, this::chatupgrade$handleVanillaChatInput)) {
                chatupgrade$finishSuccessfulCommandSubmit();
            }
            return;
        }
        if (chatupgrade$submitPrivateMessageIfActive(submittedMessage)) {
            return;
        }
        if (chatupgrade$composerState.hasDraft()) {
            AttachmentSendController.SendStartResult result = AttachmentSendController.sendCurrentDraft(
                    chatupgrade$composerState,
                    submittedMessage,
                    chatupgrade$privateAttachmentSubmitter(),
                    (finish, message) -> this.minecraft.execute(() -> {
                        message.ifPresent(this::chatupgrade$systemMessage);
                        chatupgrade$refreshControls();
                        if (finish == AttachmentSendController.SendFinishResult.SENT) {
                            chatupgrade$finishSuccessfulAttachmentSubmit(submittedMessage);
                        }
                    }));
            chatupgrade$handleSendStartResult(result);
            chatupgrade$refreshControls();
            return;
        }
        ChatReplySummary replyTarget = chatupgrade$composerState.replyTarget().orElse(null);
        String replyMessageId = replyTarget == null ? "" : replyTarget.messageId();
        if (AttachmentSendController.sendTextOnlyTakeover(
                normalizeChatMessage(submittedMessage),
                replyMessageId)) {
            chatupgrade$composerState.clearReplyIfCurrent(replyTarget);
            chatupgrade$finishSuccessfulSubmit(submittedMessage);
        } else {
            chatupgrade$systemMessage(McText.translatable("chatupgrade.error.not_connected")
                    .withStyle(McFormatting.RED));
        }
    }

    @Unique
    private void chatupgrade$pickAttachment() {
        chatupgrade$systemMessage(McText.translatable("chatupgrade.upload.open_attachment_picker")
                .withStyle(McFormatting.GRAY));
        NativeFileDialogModal.supplyAsync(
                this.minecraft.getWindow().handle(),
                AttachmentDraftResolver::pickFile)
                .ifPresent(future -> future.thenAccept(result -> this.minecraft.execute(
                        () -> chatupgrade$applyResolveResult(result))));
    }

    @Unique
    private void chatupgrade$applyResolveResult(AttachmentDraftResolver.ResolveResult result) {
        result.draft().ifPresent(this::chatupgrade$setDraft);
        result.message().ifPresent(this::chatupgrade$systemMessage);
    }

    @Unique
    private void chatupgrade$setDraft(AttachmentDraft draft) {
        if (!chatupgrade$composerState.addDraft(draft)) {
            chatupgrade$systemMessage(McText.translatable(
                    "chatupgrade.input.error.too_many_attachments",
                    ChatComposerState.MAX_DRAFTS).withStyle(McFormatting.RED));
            return;
        }
        chatupgrade$systemMessage(McText.translatable(
                "chatupgrade.input.attached",
                ChatComposerLayout.typeName(draft.type()),
                draft.displayName()).withStyle(McFormatting.GRAY));
        chatupgrade$refreshControls();
    }

    @Unique
    private void chatupgrade$cancelAttachmentDrag() {
        chatupgrade$draggedAttachment = null;
        chatupgrade$refreshControls();
    }

    @Unique
    private void chatupgrade$clearDraft() {
        chatupgrade$composerState.clearDraft();
        chatupgrade$refreshControls();
    }

    @Unique
    private Map<String, Object> chatupgrade$composerVariables(ChatComposerActions actions) {
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("appearance", ChatSurfaceController.state().appearance());
        variables.put("composerBounds", chatupgrade$composerBounds());
        variables.put("replyTarget", ChatUpgradeChatPipelineGate.isTakeoverMode()
                ? chatupgrade$composerState.replyTarget().orElse(null)
                : null);
        variables.put("toolbarState", chatupgrade$toolbarState);
        variables.put("drafts", chatupgrade$composerState.drafts());
        variables.put("merged", ChatUpgradeChatPipelineGate.isTakeoverMode() && !chatupgrade$usesVanillaStyleInput());
        if (actions != null) {
            variables.put("composerActions", actions);
        }
        return variables;
    }

    @Unique
    private ChatComposerActions chatupgrade$composerActions() {
        return new ChatComposerActions() {
            @Override
            public void toolbar(ChatComposerToolbar.Action action) {
                if (action == ChatComposerToolbar.Action.VOICE) {
                    chatupgrade$startButtonVoice();
                } else {
                    chatupgrade$activateToolbarAction(action);
                }
            }

            @Override
            public void replyCancel() {
                chatupgrade$composerState.clearReplyTarget();
                chatupgrade$refreshControls();
            }

            @Override
            public void chip(int index) {
                chatupgrade$beginAttachmentDrag(index);
            }

            @Override
            public void removeChip(int index) {
                java.util.List<AttachmentDraft> drafts = chatupgrade$composerState.drafts();
                if (index >= 0 && index < drafts.size()
                        && chatupgrade$composerState.removeDraft(drafts.get(index))) {
                    chatupgrade$refreshControls();
                }
            }
        };
    }

    @Unique
    private Map<String, String> chatupgrade$composerRuntimeVariables() {
        return ChatComposerView.runtimeVariables(
                ChatSurfaceController.state().appearance(),
                chatupgrade$composerBounds());
    }

    @Unique
    private boolean chatupgrade$dispatchComposerPointer(double mouseX, double mouseY, int button) {
        int x = (int) Math.round(mouseX);
        int y = (int) Math.round(mouseY);
        Map<String, Object> variables = chatupgrade$composerVariables(chatupgrade$composerActions());
        variables.put("mouseX", x);
        variables.put("mouseY", y);
        return UiRuntime.dispatchPointer(
                UiDocuments.CHAT_COMPOSER,
                null,
                McFont.of(this.font),
                this.width,
                this.height,
                x,
                y,
                button,
                chatupgrade$composerRuntimeVariables(),
                variables);
    }

    @Unique
    private UiActionHit chatupgrade$composerActionAt(double mouseX, double mouseY) {
        return UiRuntime.actionAt(
                UiDocuments.CHAT_COMPOSER,
                null,
                McFont.of(this.font),
                this.width,
                this.height,
                (int) Math.round(mouseX),
                (int) Math.round(mouseY),
                chatupgrade$composerRuntimeVariables(),
                chatupgrade$composerVariables(null));
    }

    @Unique
    private UiLayoutBox chatupgrade$composerBoundsOf(String id) {
        return UiRuntime.boundsOf(
                UiDocuments.CHAT_COMPOSER,
                null,
                McFont.of(this.font),
                this.width,
                this.height,
                id,
                chatupgrade$composerRuntimeVariables(),
                chatupgrade$composerVariables(null));
    }

    @Unique
    private boolean chatupgrade$beginAttachmentDragAt(double mouseX, double mouseY) {
        UiActionHit hit = chatupgrade$composerActionAt(mouseX, mouseY);
        if (hit == null) {
            return false;
        }
        if ("composer.chip".equals(hit.action()) || "composer.remove-chip".equals(hit.action())) {
            return chatupgrade$beginAttachmentDrag(chatupgrade$parseIndex(hit.args()));
        }
        return false;
    }

    @Unique
    private boolean chatupgrade$beginAttachmentDrag(int index) {
        java.util.List<AttachmentDraft> drafts = chatupgrade$composerState.drafts();
        if (index < 0 || index >= drafts.size()
                || !ChatUpgradeChatPipelineGate.isTakeoverMode()
                || !ChatGestureArena.tryCapture(
                        ChatGestureArena.Owner.ATTACHMENT_TRAY,
                        this::chatupgrade$cancelAttachmentDrag)) {
            return false;
        }
        chatupgrade$draggedAttachment = drafts.get(index);
        return true;
    }

    @Unique
    private int chatupgrade$parseIndex(String args) {
        try {
            return Integer.parseInt(args == null ? "" : args.trim());
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    @Unique
    private void chatupgrade$handleSendStartResult(AttachmentSendController.SendStartResult result) {
        switch (result) {
            case STARTED -> chatupgrade$systemMessage(AttachmentSendController.uploadHint().copy().withStyle(McFormatting.GRAY));
            case NOT_CONNECTED -> chatupgrade$systemMessage(McText.translatable("chatupgrade.error.not_connected")
                    .withStyle(McFormatting.RED));
            case UPLOAD_IN_PROGRESS -> chatupgrade$systemMessage(McText.translatable("chatupgrade.input.error.uploading")
                    .withStyle(McFormatting.GRAY));
            case NOT_SENDABLE -> chatupgrade$systemMessage(McText.translatable("chatupgrade.input.error.not_sendable")
                    .withStyle(McFormatting.RED));
            case TOO_LARGE -> chatupgrade$composerState.drafts().stream()
                    .filter(draft -> draft.status() == AttachmentDraft.Status.FAILED)
                    .map(AttachmentDraft::failureMessage)
                    .flatMap(java.util.Optional::stream)
                    .findFirst()
                    .map(message -> McText.literal(message).withStyle(McFormatting.RED))
                    .ifPresent(this::chatupgrade$systemMessage);
            case NO_ATTACHMENT -> {
            }
        }
    }

    @Unique
    private void chatupgrade$finishSuccessfulAttachmentSubmit(String submittedMessage) {
        if (this.input != null && !this.input.getValue().equals(submittedMessage)) {
            chatupgrade$addRecentMessage(submittedMessage);
            return;
        }
        boolean canClose = !chatupgrade$composerState.hasDraft()
                && !chatupgrade$composerState.hasReplyTarget();
        chatupgrade$finishSuccessfulSubmit(submittedMessage, canClose);
    }

    @Unique
    private void chatupgrade$finishSuccessfulCommandSubmit() {
        this.initial = "";
        this.input.setValue("");
        this.isDraft = false;
        if (this.closeOnSubmit) {
            if (MinecraftGuiBridge.isCurrentScreen(this.minecraft, (Screen) (Object) this)) {
                MinecraftGuiBridge.setScreen(this.minecraft, null);
            }
            return;
        }
        ChatComponent chat = MinecraftGuiBridge.chat(this.minecraft);
        if (chat != null) {
            chat.resetChatScroll();
        }
    }

    @Unique
    private void chatupgrade$finishSuccessfulSubmit(String recentMessage) {
        chatupgrade$finishSuccessfulSubmit(recentMessage, true);
    }

    @Unique
    private void chatupgrade$finishSuccessfulSubmit(String recentMessage, boolean allowClose) {
        chatupgrade$addRecentMessage(recentMessage);
        this.initial = "";
        this.input.setValue("");
        this.isDraft = false;
        if (allowClose && this.closeOnSubmit) {
            if (MinecraftGuiBridge.isCurrentScreen(this.minecraft, (Screen) (Object) this)) {
                MinecraftGuiBridge.setScreen(this.minecraft, null);
            }
            return;
        }
        ChatComponent chat = MinecraftGuiBridge.chat(this.minecraft);
        if (chat != null) {
            chat.resetChatScroll();
        }
    }

    @Unique
    private void chatupgrade$addRecentMessage(String recentMessage) {
        String normalized = recentMessage == null ? "" : normalizeChatMessage(recentMessage);
        if (normalized.isEmpty()) {
            return;
        }
        ChatComponent chat = MinecraftGuiBridge.chat(this.minecraft);
        if (chat != null) {
            chat.addRecentChat(normalized);
        }
    }

    @Unique
    private ChatSurfaceFrame chatupgrade$settingsButtonFrame() {
        if (ChatUpgradeChatPipelineGate.isTakeoverMode()) {
            return ChatSurfaceController.state().frame();
        }
        return ChatSurfaceController.synchronize(this.width, this.height, true, false);
    }

    @Unique
    private boolean chatupgrade$usesVanillaStyleInput() {
        return ChatSurfaceController.state().appearance().vanillaStyleInput();
    }

    @Unique
    private UiBounds chatupgrade$composerBounds() {
        if (ChatUpgradeChatPipelineGate.isTakeoverMode() && !chatupgrade$usesVanillaStyleInput()) {
            return ChatSurfaceController.state().frame().composerBounds();
        }
        int height = chatupgrade$composerState.hasReplyTarget() ? 58 : 38;
        return UiBounds.ofSize(0, Math.max(0, this.height - height), this.width, height);
    }

    @Unique
    private UiBounds chatupgrade$emojiButtonBounds() {
        UiLayoutBox box = chatupgrade$composerBoundsOf("toolbar-emoji");
        return box == null ? UiBounds.ofSize(0, 0, 0, 0) : box.toBounds();
    }

    @Unique
    private void chatupgrade$layoutComposerControls() {
        if (input == null) {
            return;
        }
        input.setHint(McText.empty().unwrap());
        boolean mergedTakeoverInput = ChatUpgradeChatPipelineGate.isTakeoverMode()
                && !chatupgrade$usesVanillaStyleInput();
        if (mergedTakeoverInput) {
            UiBounds composer = chatupgrade$composerBounds();
            input.setBordered(false);
            input.setX(composer.left() + 6);
            input.setY(composer.bottom() - 20);
            input.setWidth(Math.max(40, composer.width() - 12));
            return;
        }
        UiBounds detachedComposer = chatupgrade$composerBounds();
        ChatSurfaceController.updateVanillaComposerTop(detachedComposer.top(), this.width, this.height);
        input.setBordered(false);
        input.setX(4);
        input.setY(Math.max(0, this.height - 12));
        input.setWidth(Math.max(40, this.width - 4));
    }

    @Unique
    private void chatupgrade$layoutEmojiSearchBox() {
        if (chatupgrade$emojiSearchBox == null) {
            return;
        }
        boolean visible = chatupgrade$emojiPopover.isVisible();
        chatupgrade$emojiSearchBox.setVisible(visible);
        if (!visible) {
            // `EditBox#setFocused(false)` updates Minecraft's process-wide text-input state.
            // Calling it every render pass for an already hidden widget disables the active
            // composer IME immediately after the operating system enables it.
            if (chatupgrade$emojiSearchBox.isFocused()) {
                chatupgrade$emojiSearchBox.setFocused(false);
            }
            return;
        }
        UiBounds bounds = chatupgrade$emojiPopover.searchBounds(
                this.width,
                this.height,
                chatupgrade$emojiButtonX(),
                chatupgrade$emojiButtonY(),
                chatupgrade$emojiButtonWidth());
        chatupgrade$emojiSearchBox.setX(bounds.left() + 2);
        chatupgrade$emojiSearchBox.setY(bounds.top() + 1);
        chatupgrade$emojiSearchBox.setWidth(Math.max(20, bounds.width() - 4));
    }

    @Unique
    private int chatupgrade$emojiButtonX() {
        return chatupgrade$emojiButtonBounds().left();
    }

    @Unique
    private int chatupgrade$emojiButtonY() {
        return chatupgrade$emojiButtonBounds().top();
    }

    @Unique
    private int chatupgrade$emojiButtonWidth() {
        return chatupgrade$emojiButtonBounds().width();
    }

    @Unique
    private void chatupgrade$activateToolbarAction(ChatComposerToolbar.Action action) {
        if (action != ChatComposerToolbar.Action.EMOJI && chatupgrade$emojiPopover.isVisible()) {
            chatupgrade$emojiPopover.close();
            chatupgrade$hideEmojiSearchBox();
            ChatSurfaceController.setOverlay(ChatSurfaceState.Overlay.NONE);
            chatupgrade$refreshControls();
        }
        switch (action) {
            case ATTACHMENT -> {
                if (chatupgrade$toolbarState.attachmentEnabled()) {
                    chatupgrade$pickAttachment();
                }
            }
            case EMOJI -> chatupgrade$toggleEmojiPopover();
            case CLEAR -> {
                if (chatupgrade$toolbarState.clearEnabled()) {
                    chatupgrade$clearDraft();
                }
            }
            case SEND -> {
                if (chatupgrade$toolbarState.sendEnabled()) {
                    chatupgrade$submitFromOwnedButton();
                }
            }
        }
    }

    @Unique
    private void chatupgrade$openSettingsOverlay() {
        CompactAudioOptionsMenu.close();
        chatupgrade$emojiPopover.close();
        chatupgrade$hideEmojiSearchBox();
        chatupgrade$contextMenu.close();
        RichChatInteractionRouter.cancelAllPointerCapture();
        ChatGestureArena.resetPointerState();
        this.setFocused(null);
        if (input != null) {
            input.setFocused(false);
        }
        chatupgrade$settingsOverlay.open(McFont.of(this.font), this.width, this.height);
    }

    @Unique
    private boolean chatupgrade$openContextMenu(ChatGestureTarget target, double mouseX, double mouseY) {
        CompactAudioOptionsMenu.close();
        chatupgrade$emojiPopover.close();
        chatupgrade$hideEmojiSearchBox();
        boolean opened = chatupgrade$contextMenu.open(
                target,
                (int) Math.round(mouseX),
                (int) Math.round(mouseY));
        if (opened) {
            ChatSurfaceController.setOverlay(ChatSurfaceState.Overlay.CONTEXT_MENU);
            ChatSurfaceController.setFocusOwner(ChatSurfaceState.FocusOwner.OVERLAY);
            this.setFocused(null);
            if (input != null) {
                input.setFocused(false);
            }
        }
        return opened;
    }

    @Unique
    private void chatupgrade$applyContextSelection(ChatContextMenu.Selection selection) {
        ChatMessageActionExecutor.execute(
                selection,
                chatupgrade$composerState,
                McClient.of(this.minecraft),
                this::chatupgrade$insertInputText)
                .ifPresent(this::chatupgrade$systemMessage);
        ChatSurfaceController.setOverlay(ChatSurfaceState.Overlay.NONE);
        chatupgrade$restoreComposerFocus();
    }

    @Unique
    private void chatupgrade$closeContextMenu() {
        boolean wasOpen = chatupgrade$contextMenu.isOpen();
        chatupgrade$contextMenu.close();
        if (ChatSurfaceController.state().overlay() == ChatSurfaceState.Overlay.CONTEXT_MENU) {
            ChatSurfaceController.setOverlay(ChatSurfaceState.Overlay.NONE);
        }
        if (wasOpen) {
            chatupgrade$restoreComposerFocus();
        }
    }

    @Unique
    private void chatupgrade$restoreComposerFocus() {
        if (input != null) {
            this.setInitialFocus(input);
        }
        ChatSurfaceController.setFocusOwner(ChatSurfaceState.FocusOwner.COMPOSER);
    }

    @Unique
    private void chatupgrade$toggleEmojiPopover() {
        chatupgrade$closeContextMenu();
        if (ChatUpgradeChatPipelineGate.isTakeoverMode()) {
            ChatSurfaceController.setOverlay(ChatSurfaceState.Overlay.EMOJI_PICKER);
        }
        chatupgrade$emojiPopover.toggle();
        if (chatupgrade$emojiSearchBox != null) {
            chatupgrade$emojiSearchBox.setVisible(chatupgrade$emojiPopover.isVisible());
            if (chatupgrade$emojiPopover.isVisible()) {
                chatupgrade$focusEmojiSearchBox();
            }
        }
        if (!chatupgrade$emojiPopover.isVisible()) {
            chatupgrade$hideEmojiSearchBox();
            ChatSurfaceController.setOverlay(ChatSurfaceState.Overlay.NONE);
        }
        chatupgrade$refreshControls();
    }

    @Unique
    private boolean chatupgrade$isEmojiButtonClick(double mouseX, double mouseY) {
        UiActionHit hit = chatupgrade$composerActionAt(mouseX, mouseY);
        return hit != null && "composer.emoji".equals(hit.action());
    }

    @Unique
    private void chatupgrade$hideEmojiSearchBox() {
        if (chatupgrade$emojiSearchBox != null) {
            chatupgrade$emojiSearchBox.setVisible(false);
            chatupgrade$emojiSearchBox.setFocused(false);
        }
        if (input != null && !chatupgrade$emojiPopover.isVisible()) {
            this.setInitialFocus(input);
            ChatSurfaceController.setFocusOwner(ChatSurfaceState.FocusOwner.COMPOSER);
        }
    }

    @Unique
    private void chatupgrade$focusEmojiSearchBox() {
        if (chatupgrade$emojiSearchBox == null) {
            return;
        }
        this.setFocused(chatupgrade$emojiSearchBox.unwrap());
        chatupgrade$emojiSearchBox.setFocused(true);
        if (input != null) {
            input.setFocused(false);
        }
        ChatSurfaceController.setFocusOwner(ChatSurfaceState.FocusOwner.OVERLAY);
    }

    @Unique
    private void chatupgrade$insertInputText(String text) {
        if (input == null || text == null || text.isEmpty()) {
            return;
        }
        input.insertText(text);
    }

    @Unique
    private void chatupgrade$refreshControls() {
        boolean takeover = ChatUpgradeChatPipelineGate.isTakeoverMode();
        boolean hasDraft = chatupgrade$composerState.hasDraft();
        String inputValue = input == null ? "" : input.getValue().trim();
        boolean hasText = !inputValue.isEmpty();
        boolean commandReady = !ChatCommandBridge.isCommand(inputValue)
                || inputValue.length() > 1;
        boolean uploading = chatupgrade$composerState.isUploading();
        boolean voiceRecording = chatupgrade$voiceMessages.recording(VoiceMessageController.Origin.BUTTON)
                || chatupgrade$voiceMessages.recording(VoiceMessageController.Origin.SHORTCUT);
        chatupgrade$toolbarState = new ChatComposerToolbar.State(
                chatupgrade$composerState.canAddDraft(),
                chatupgrade$composerState.canAddDraft() && !voiceRecording,
                chatupgrade$voiceMessages.recording(VoiceMessageController.Origin.BUTTON),
                chatupgrade$emojiPopover.isVisible(),
                hasDraft,
                hasDraft && !uploading,
                takeover,
                takeover && !uploading && commandReady && (hasDraft || hasText));
    }

    @Unique
    private void chatupgrade$systemMessage(McText message) {
        ChatComponent chat = MinecraftGuiBridge.chat(this.minecraft);
        if (chat != null) {
            chat.addClientSystemMessage(message.unwrap());
        }
    }
}