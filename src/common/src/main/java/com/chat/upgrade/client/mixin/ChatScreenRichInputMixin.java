package com.chat.upgrade.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.chat.upgrade.client.MinecraftGuiBridge;
import com.chat.upgrade.client.mixininterface.ChatCommandSuggestionAreaAccess;
import com.chat.upgrade.client.mixininterface.ChatComposerAttachmentDragAccess;
import com.chat.upgrade.client.mixininterface.ChatSettingsOverlayAccess;
import com.chat.upgrade.client.mixininterface.VoiceRecordingInputAccess;
import com.chat.upgrade.client.media.audio.VoiceMessageController;
import com.chat.upgrade.client.media.audio.VoiceRecordingSession;
import com.chat.upgrade.client.media.audio.VoiceShortcutKey;
import com.chat.upgrade.client.media.audio.VoiceShortcutService;
import com.chat.upgrade.client.ui.chat.AudioFloatingWindow;
import com.chat.upgrade.client.ui.chat.ChatUpgradeChatPipelineGate;
import com.chat.upgrade.client.ui.chat.CompactAudioOptionsMenu;
import com.chat.upgrade.client.ChatClientConfigRuntime;
import com.chat.upgrade.client.ChatUpgradeConfig;
import com.chat.upgrade.client.ui.chat.input.ChatComposerRenderer;
import com.chat.upgrade.client.ui.chat.input.ChatComposerState;
import com.chat.upgrade.client.ui.chat.input.ChatComposerToolbar;
import com.chat.upgrade.client.ui.chat.input.ChatCommandBridge;
import com.chat.upgrade.client.ui.chat.input.AttachmentDraft;
import com.chat.upgrade.client.ui.chat.input.AttachmentDraftResolver;
import com.chat.upgrade.client.ui.chat.input.AttachmentSendController;
import com.chat.upgrade.client.ui.chat.input.EmojiPickerPopover;
import com.chat.upgrade.client.ui.chat.input.MentionCompletionPopover;
import com.chat.upgrade.client.ui.chat.input.NativeFileDialogModal;
import com.chat.upgrade.client.ui.chat.input.PrivateMessageCommandService;
import com.chat.upgrade.client.ui.chat.interaction.ChatContextMenu;
import com.chat.upgrade.client.ui.chat.interaction.ChatGesture;
import com.chat.upgrade.client.ui.chat.interaction.ChatGestureArena;
import com.chat.upgrade.client.ui.chat.interaction.ChatGestureTarget;
import com.chat.upgrade.client.ui.chat.interaction.ChatMessageActionExecutor;
import com.chat.upgrade.client.ui.chat.interaction.ChatTextSelectionState;
import com.chat.upgrade.client.ui.chat.notification.MentionNotificationService;
import com.chat.upgrade.client.ui.chat.state.ChatReplySummary;
import com.chat.upgrade.client.ui.chat.surface.ChatSurfaceController;
import com.chat.upgrade.client.ui.chat.surface.ChatSurfaceFrame;
import com.chat.upgrade.client.ui.chat.surface.ChatSurfaceRenderer;
import com.chat.upgrade.client.ui.chat.surface.ChatSurfaceState;
import com.chat.upgrade.client.ui.settings.ChatSettingsOverlay;
import com.chat.upgrade.client.ui.chat.viewport.RichChatBounds;
import com.chat.upgrade.client.ui.chat.viewport.RichChatInteractionRouter;
import com.chat.upgrade.client.media.model.InlineResourceType;

import com.chat.upgrade.mc.McCharEvent;
import com.chat.upgrade.mc.McClient;
import com.chat.upgrade.mc.McEditBox;
import com.chat.upgrade.mc.McFont;
import com.chat.upgrade.mc.McFormatting;
import com.chat.upgrade.mc.McGraphics;
import com.chat.upgrade.mc.McKeyEvent;
import com.chat.upgrade.mc.McMouseEvent;
import com.chat.upgrade.mc.McPreeditEvent;
import com.chat.upgrade.mc.McText;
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
                && ChatSurfaceRenderer.settingsButtonBounds(chatupgrade$settingsButtonFrame())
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
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            ChatComposerToolbar.Action toolbarAction = ChatComposerToolbar.actionAt(
                    chatupgrade$toolbarLayout(),
                    chatupgrade$toolbarState,
                    event.x(),
                    event.y());
            if (toolbarAction != null) {
                if (toolbarAction == ChatComposerToolbar.Action.VOICE) {
                    chatupgrade$startButtonVoice();
                } else {
                    chatupgrade$activateToolbarAction(toolbarAction);
                }
                cir.setReturnValue(true);
                return;
            }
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
                        chatupgrade$buttonRowY(),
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
                        chatupgrade$buttonRowY(),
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
                    event.x(), event.y(), event.button());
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
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && chatupgrade$removeAttachmentAt(event.x(), event.y())) {
                cir.setReturnValue(true);
                return;
            }
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && ChatUpgradeChatPipelineGate.isTakeoverMode()) {
                java.util.Optional<AttachmentDraft> chip = ChatComposerRenderer.attachmentChipAt(
                        McFont.of(this.font),
                        chatupgrade$composerState.drafts(),
                        chatupgrade$attachmentChipX(),
                        Math.max(chatupgrade$attachmentChipX() + 24, chatupgrade$attachmentChipRight()),
                        chatupgrade$buttonRowY(),
                        event.x(),
                        event.y());
                if (chip.isPresent()
                        && ChatGestureArena.tryCapture(
                                ChatGestureArena.Owner.ATTACHMENT_TRAY,
                                this::chatupgrade$cancelAttachmentDrag)) {
                    chatupgrade$draggedAttachment = chip.get();
                    cir.setReturnValue(true);
                    return;
                }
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
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && chatupgrade$isReplyCancelClick(event.x(), event.y())) {
                chatupgrade$composerState.clearReplyTarget();
                cir.setReturnValue(true);
                return;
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
        if (!ChatUpgradeChatPipelineGate.isTakeoverMode()
                && event.button() == InputConstants.MOUSE_BUTTON_LEFT
                && chatupgrade$removeAttachmentAt(event.x(), event.y())) {
            cir.setReturnValue(true);
            return;
        }
        if (!chatupgrade$emojiPopover.isVisible() || chatupgrade$isEmojiButtonClick(event.x(), event.y())) {
            return;
        }
        EmojiPickerPopover.ClickResult result = chatupgrade$emojiPopover.mouseClicked(
                McMouseEvent.of(event),
                this.width,
                this.height,
                chatupgrade$emojiButtonX(),
                chatupgrade$buttonRowY(),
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
    public RichChatBounds chatupgrade$commandSuggestionArea() {
        if (input == null) {
            return new RichChatBounds(4, 0, Math.max(5, this.width - 4), Math.max(1, this.height - 12));
        }
        int left = input.getScreenX(0);
        return new RichChatBounds(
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
        ChatComposerRenderer.attachmentChipAt(
                McFont.of(this.font),
                chatupgrade$composerState.drafts(),
                chatupgrade$attachmentChipX(),
                Math.max(chatupgrade$attachmentChipX() + 24, chatupgrade$attachmentChipRight()),
                chatupgrade$buttonRowY(),
                mouseX,
                mouseY)
                .ifPresent(target -> chatupgrade$composerState.moveDraftBefore(chatupgrade$draggedAttachment, target));
        if (mouseX > chatupgrade$attachmentChipRight()) {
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
                chatupgrade$buttonRowY(),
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
            graphics.fill(0, 0, this.width, this.height, 0x66000000);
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
        ChatComposerRenderer.paintInputPlaceholder(
                McGraphics.of(graphics),
                McFont.of(this.font),
                ChatSurfaceController.state().appearance(),
                RichChatBounds.ofSize(input.getX(), input.getY(), input.getWidth(), McFont.of(this.font).lineHeight()),
                input.getValue(),
                ChatClientConfigRuntime.uiPreferences().resolvedInputPlaceholder());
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
            ChatSurfaceRenderer.paintSettingsButton(McGraphics.of(graphics), chatupgrade$settingsButtonFrame());
        }
        if (takeover) {
            RichChatBounds composer = chatupgrade$composerBounds();
            chatupgrade$composerState.replyTarget().ifPresent(target -> ChatComposerRenderer.paintReplyPreview(
                    McGraphics.of(graphics),
                    McFont.of(this.font),
                    ChatSurfaceController.state().appearance(),
                    composer,
                    target));
        }
        int y = chatupgrade$buttonRowY();
        ChatComposerToolbar.render(
                McGraphics.of(graphics),
                McFont.of(this.font),
                ChatSurfaceController.state().appearance(),
                chatupgrade$toolbarLayout(),
                chatupgrade$toolbarState,
                mouseX,
                mouseY);
        ChatComposerRenderer.paintAttachmentChips(
                McGraphics.of(graphics),
                McFont.of(this.font),
                ChatSurfaceController.state().appearance(),
                chatupgrade$composerState.drafts(),
                chatupgrade$attachmentChipX(),
                Math.max(chatupgrade$attachmentChipX() + 24, chatupgrade$attachmentChipRight()),
                y);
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
        int y = chatupgrade$buttonRowY();
        chatupgrade$emojiPopover.render(
                McGraphics.of(graphics),
                McFont.of(this.font),
                mouseX,
                mouseY,
                this.width,
                this.height,
                chatupgrade$emojiButtonX(),
                y,
                chatupgrade$emojiButtonWidth());
        if (chatupgrade$emojiSearchBox != null && chatupgrade$emojiSearchBox.isVisible()) {
            chatupgrade$emojiSearchBox.extractWidgetRenderState(McGraphics.of(graphics), mouseX, mouseY, partialTick);
        }
        chatupgrade$mentionCompletion.render(
                McGraphics.of(graphics),
                McFont.of(this.font),
                McEditBox.of(input),
                mouseX,
                mouseY,
                this.width,
                this.height);
        CompactAudioOptionsMenu.render(
                McGraphics.of(graphics),
                McFont.of(this.font),
                mouseX,
                mouseY,
                this.width,
                this.height);
        chatupgrade$contextMenu.render(
                McGraphics.of(graphics),
                McFont.of(this.font),
                ChatSurfaceController.state().appearance(),
                mouseX,
                mouseY);
        chatupgrade$settingsOverlay.render(
                McGraphics.of(graphics),
                McFont.of(this.font),
                mouseX,
                mouseY,
                this.width,
                this.height);
        chatupgrade$renderVoiceShortcutPrompt(graphics);
        if (chatupgrade$settingsOverlay.isOpen()) {
            MentionNotificationService.renderPassthrough(
                    McGraphics.of(graphics),
                    McFont.of(this.font),
                    this.width,
                    this.height);
        } else {
            MentionNotificationService.renderChatScreen(
                    McGraphics.of(graphics),
                    McFont.of(this.font),
                    this.width,
                    this.height);
        }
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
                ChatComposerRenderer.typeName(draft.type()),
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
    private boolean chatupgrade$removeAttachmentAt(double mouseX, double mouseY) {
        return ChatComposerRenderer.attachmentAt(
                McFont.of(this.font),
                chatupgrade$composerState.drafts(),
                chatupgrade$attachmentChipX(),
                Math.max(chatupgrade$attachmentChipX() + 24, chatupgrade$attachmentChipRight()),
                chatupgrade$buttonRowY(),
                mouseX,
                mouseY)
                .filter(chatupgrade$composerState::removeDraft)
                .map(draft -> {
                    chatupgrade$refreshControls();
                    return true;
                })
                .orElse(false);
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
    private RichChatBounds chatupgrade$composerBounds() {
        if (ChatUpgradeChatPipelineGate.isTakeoverMode() && !chatupgrade$usesVanillaStyleInput()) {
            return ChatSurfaceController.state().frame().composerBounds();
        }
        int height = chatupgrade$composerState.hasReplyTarget() ? 58 : 38;
        return RichChatBounds.ofSize(0, Math.max(0, this.height - height), this.width, height);
    }

    @Unique
    private int chatupgrade$buttonRowY() {
        RichChatBounds composer = chatupgrade$composerBounds();
        return composer.top() + (chatupgrade$composerState.hasReplyTarget() ? 22 : 4);
    }

    @Unique
    private int chatupgrade$composerLeft() {
        if (ChatUpgradeChatPipelineGate.isTakeoverMode() && !chatupgrade$usesVanillaStyleInput()) {
            return chatupgrade$composerBounds().left() + 6;
        }
        return 4;
    }

    @Unique
    private int chatupgrade$composerRight() {
        if (ChatUpgradeChatPipelineGate.isTakeoverMode() && !chatupgrade$usesVanillaStyleInput()) {
            return chatupgrade$composerBounds().right() - 6;
        }
        return this.width - 4;
    }

    @Unique
    private ChatComposerToolbar.Layout chatupgrade$toolbarLayout() {
        return ChatComposerToolbar.layout(
                chatupgrade$composerLeft(),
                chatupgrade$composerRight(),
                chatupgrade$buttonRowY(),
                chatupgrade$toolbarState);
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
            RichChatBounds composer = chatupgrade$composerBounds();
            input.setBordered(false);
            input.setX(composer.left() + 6);
            input.setY(composer.bottom() - 20);
            input.setWidth(Math.max(40, composer.width() - 12));
            return;
        }
        RichChatBounds detachedComposer = chatupgrade$composerBounds();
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
        RichChatBounds bounds = chatupgrade$emojiPopover.searchBounds(
                this.width,
                this.height,
                chatupgrade$emojiButtonX(),
                chatupgrade$buttonRowY(),
                chatupgrade$emojiButtonWidth());
        chatupgrade$emojiSearchBox.setX(bounds.left() + 2);
        chatupgrade$emojiSearchBox.setY(bounds.top() + 1);
        chatupgrade$emojiSearchBox.setWidth(Math.max(20, bounds.width() - 4));
    }

    @Unique
    private int chatupgrade$emojiButtonX() {
        return chatupgrade$toolbarLayout().emoji().left();
    }

    @Unique
    private int chatupgrade$emojiButtonWidth() {
        return chatupgrade$toolbarLayout().emoji().width();
    }

    @Unique
    private int chatupgrade$attachmentChipX() {
        return chatupgrade$toolbarLayout().attachmentTray().left();
    }

    @Unique
    private int chatupgrade$attachmentChipRight() {
        return chatupgrade$toolbarLayout().attachmentTray().right();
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
                (int) Math.round(mouseY),
                this.width,
                this.height,
                McFont.of(this.font));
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
    private boolean chatupgrade$isReplyCancelClick(double mouseX, double mouseY) {
        if (!ChatUpgradeChatPipelineGate.isTakeoverMode() || !chatupgrade$composerState.hasReplyTarget()) {
            return false;
        }
        RichChatBounds composer = chatupgrade$composerBounds();
        return ChatComposerRenderer.isReplyCancelClick(McFont.of(this.font), composer, mouseX, mouseY);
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
        return chatupgrade$toolbarLayout().emoji().contains(
                (int) Math.round(mouseX),
                (int) Math.round(mouseY));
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