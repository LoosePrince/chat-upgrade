package com.chat.upgrade.feature.media.audio;

import java.util.Optional;

import com.chat.upgrade.ChatUpgrade;
import com.chat.upgrade.bootstrap.ChatUpgradeConfig;
import com.chat.upgrade.bootstrap.MinecraftGuiBridge;
import com.chat.upgrade.feature.media.model.InlineResourceType;
import com.chat.upgrade.feature.chat.input.AttachmentDraft;
import com.chat.upgrade.feature.chat.input.AttachmentSendController;
import java.util.Map;

import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRuntime;
import com.chat.upgrade.feature.chat.input.ChatComposerState;

import com.chat.upgrade.api.mc.text.McFormatting;
import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.render.McGraphics;
import com.chat.upgrade.api.mc.text.McText;

/**
 * Owns the keyboard-initiated voice state independently of the active screen.
 * A completed global recording is sent as a standalone attachment, because there
 * is no chat composer to attach to while the player is in the world.
 */
public final class VoiceShortcutService {
    private static final long CONFIRMATION_WINDOW_NANOS = 10_000_000_000L;

    private static final VoiceMessageController RECORDING = new VoiceMessageController();
    private static final ChatComposerState SEND_STATE = new ChatComposerState();

    private static boolean shortcutHeld;
    private static VoiceRecordingSession.Result pending;
    private static long pendingDeadlineNanos;

    private VoiceShortcutService() {
    }

    public static boolean handleKeyPressed(int key, boolean shiftDown) {
        if (!isGameInputAvailable()) {
            return false;
        }
        int shortcut = ChatUpgradeConfig.get().voiceShortcutKey;
        if (!VoiceShortcutKey.isBindable(shortcut) || key != shortcut) {
            return false;
        }
        if (shortcutHeld) {
            return true;
        }
        shortcutHeld = true;
        if (pending != null) {
            if (shiftDown) {
                sendPending();
            } else {
                clearPending();
                systemMessage(McText.translatable("chatupgrade.voice.cancelled").withStyle(McFormatting.GRAY));
            }
            return true;
        }
        if (!RECORDING.start(VoiceMessageController.Origin.SHORTCUT)) {
            systemMessage(McText.translatable("chatupgrade.voice.busy").withStyle(McFormatting.GRAY));
            return true;
        }
        systemMessage(McText.translatable("chatupgrade.voice.started").withStyle(McFormatting.GRAY));
        return true;
    }

    public static boolean handleKeyReleased(int key) {
        int shortcut = ChatUpgradeConfig.get().voiceShortcutKey;
        if (key != shortcut || !shortcutHeld) {
            return false;
        }
        shortcutHeld = false;
        RECORDING.release(VoiceMessageController.Origin.SHORTCUT);
        return true;
    }

    /** Runs on the client tick so completion and upload state stay on the client thread. */
    public static void tick() {
        RECORDING.takeCompletion().ifPresent(VoiceShortcutService::handleCompletion);
        if (pending != null && System.nanoTime() >= pendingDeadlineNanos) {
            clearPending();
            systemMessage(McText.translatable("chatupgrade.voice.timeout").withStyle(McFormatting.GRAY));
        }
    }

    public static boolean isRecording() {
        return RECORDING.recording(VoiceMessageController.Origin.SHORTCUT);
    }

    public static long elapsedMillis() {
        return RECORDING.elapsedMillis();
    }

    public static String prompt() {
        if (isRecording()) {
            long seconds = Math.max(0L, (elapsedMillis() + 999L) / 1_000L);
            return McText.translatable("chatupgrade.voice.recording", seconds).getString();
        }
        if (pending != null) {
            return McText.translatable(
                    "chatupgrade.voice.pending",
                    VoiceShortcutKey.label(ChatUpgradeConfig.get().voiceShortcutKey),
                    VoiceShortcutKey.label(ChatUpgradeConfig.get().voiceShortcutKey)).getString();
        }
        return "";
    }

    public static void clear() {
        RECORDING.cancel();
        shortcutHeld = false;
        clearPending();
        SEND_STATE.clearForScreenClose();
    }

    public static void renderPrompt(McGraphics graphics, McFont font, int width, int height) {
        UiRuntime.renderSurface(
                UiDocuments.VOICE_SHORTCUT_PROMPT,
                graphics,
                font,
                Map.of("text", prompt(), "width", width, "height", height));
    }

    private static boolean isGameInputAvailable() {
        McClient minecraft = McClient.getInstance();
        return minecraft != null && minecraft.player() != null;
    }

    private static void handleCompletion(VoiceMessageController.Completion completion) {
        VoiceRecordingSession.Result result = completion.result();
        switch (result.kind()) {
            case READY -> {
                pending = result;
                pendingDeadlineNanos = System.nanoTime() + CONFIRMATION_WINDOW_NANOS;
                systemMessage(McText.translatable(
                        "chatupgrade.voice.pending",
                        VoiceShortcutKey.label(ChatUpgradeConfig.get().voiceShortcutKey),
                        VoiceShortcutKey.label(ChatUpgradeConfig.get().voiceShortcutKey)).withStyle(McFormatting.GRAY));
            }
            case TOO_SHORT -> systemMessage(McText.translatable("chatupgrade.voice.too_short").withStyle(McFormatting.RED));
            case SILENT -> systemMessage(McText.translatable(
                    "chatupgrade.voice.silent",
                    result.inputDevice()).withStyle(McFormatting.RED));
            case FAILED -> {
                ChatUpgrade.LOGGER.warn("chat-upgrade: shortcut voice recording failed: {}", result.failureReason());
                systemMessage(McText.translatable("chatupgrade.voice.failed").withStyle(McFormatting.RED));
            }
            case CANCELLED -> {
            }
        }
    }

    private static void sendPending() {
        VoiceRecordingSession.Result result = pending;
        clearPending();
        if (result == null) {
            return;
        }
        if (result.wavBytes().length > ChatUpgradeConfig.get().maxUploadBytes) {
            systemMessage(McText.translatable(
                    "chatupgrade.upload.too_large",
                    ChatUpgradeConfig.formatBytesHuman(ChatUpgradeConfig.get().maxUploadBytes),
                    ChatUpgradeConfig.formatBytesHuman(result.wavBytes().length)).withStyle(McFormatting.RED));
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
        if (!SEND_STATE.addDraft(draft)) {
            systemMessage(McText.translatable("chatupgrade.voice.busy").withStyle(McFormatting.RED));
            return;
        }
        AttachmentSendController.SendStartResult start = AttachmentSendController.sendCurrentDraft(
                SEND_STATE,
                "",
                (finish, message) -> {
                    message.ifPresent(VoiceShortcutService::systemMessage);
                    if (finish == AttachmentSendController.SendFinishResult.SENT) {
                        systemMessage(McText.translatable("chatupgrade.upload.audio_sent", displayName)
                                .withStyle(McFormatting.GRAY));
                    }
                });
        if (start != AttachmentSendController.SendStartResult.STARTED) {
            SEND_STATE.clearForScreenClose();
            systemMessage(sendStartFailure(start));
            return;
        }
        systemMessage(AttachmentSendController.uploadHint());
    }

    private static McText sendStartFailure(AttachmentSendController.SendStartResult result) {
        return switch (result) {
            case NOT_CONNECTED -> McText.translatable("chatupgrade.error.not_connected").withStyle(McFormatting.RED);
            case TOO_LARGE -> McText.translatable("chatupgrade.voice.failed").withStyle(McFormatting.RED);
            case UPLOAD_IN_PROGRESS -> McText.translatable("chatupgrade.voice.busy").withStyle(McFormatting.GRAY);
            case NO_ATTACHMENT, NOT_SENDABLE -> McText.translatable("chatupgrade.voice.failed").withStyle(McFormatting.RED);
            case STARTED -> McText.empty();
        };
    }

    private static void clearPending() {
        pending = null;
        pendingDeadlineNanos = 0L;
    }

    private static void systemMessage(McText message) {
        MinecraftGuiBridge.addClientSystemMessage(McClient.getInstance(), message);
    }
}