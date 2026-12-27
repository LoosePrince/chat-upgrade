package com.chat.upgrade.feature.chat.interaction;

import com.chat.upgrade.feature.chat.state.RichChatMessage;

import java.util.Optional;
import java.util.function.Consumer;

import com.chat.upgrade.feature.media.model.RichAttachment;
import com.chat.upgrade.feature.chat.input.AttachmentSendController;
import com.chat.upgrade.feature.chat.input.ChatComposerState;
import com.chat.upgrade.feature.chat.state.ChatMessageGroupStore;
import com.chat.upgrade.feature.screen.ChatDetailsScreen;

import com.chat.upgrade.api.mc.text.McClickEvent;
import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.text.McFormatting;
import com.chat.upgrade.api.mc.text.McStyle;
import com.chat.upgrade.api.mc.text.McText;

public final class ChatMessageActionExecutor {
    private ChatMessageActionExecutor() {
    }

    public static Optional<McText> execute(
            ChatContextMenu.Selection selection,
            ChatComposerState composerState,
            McClient minecraft) {
        return execute(selection, composerState, minecraft, ignored -> {
        });
    }

    public static Optional<McText> execute(
            ChatContextMenu.Selection selection,
            ChatComposerState composerState,
            McClient minecraft,
            Consumer<String> insertText) {
        if (selection == null || composerState == null || minecraft == null) {
            return Optional.empty();
        }
        ChatAction action = selection.action();
        if (action instanceof ChatAction.Reply) {
            composerState.setReplyTarget(ChatMessageActionCatalog.replyTarget(selection.message()));
            ChatTextSelectionState.clear();
            return Optional.empty();
        }
        if (action instanceof ChatAction.Mention mention) {
            if (!mention.authorName().isBlank()) {
                insertText.accept("@" + mention.authorName() + " ");
            }
            ChatTextSelectionState.clear();
            return Optional.empty();
        }
        if (action instanceof ChatAction.OpenPrivateConversation privateConversation) {
            ChatMessageGroupStore.openPrivate(
                    privateConversation.peerId(),
                    privateConversation.peerPlayerId());
            composerState.clearReplyTarget();
            ChatTextSelectionState.clear();
            return Optional.empty();
        }
        if (action instanceof ChatAction.ShowProfile) {
            ChatDetailsScreen.openProfile(minecraft, selection.message());
            ChatTextSelectionState.clear();
            return Optional.empty();
        }
        if (action instanceof ChatAction.ShowAttachmentDetails details) {
            RichAttachment attachment = selection.attachment();
            if (attachment == null) {
                attachment = selection.message().attachments().stream()
                        .filter(RichAttachment::hasRenderableUrl)
                        .filter(candidate -> details.url().equals(candidate.requireRenderableUrl()))
                        .findFirst()
                        .orElse(null);
            }
            if (attachment != null) {
                ChatDetailsScreen.openAttachment(minecraft, selection.message(), attachment);
            }
            ChatTextSelectionState.clear();
            return Optional.empty();
        }
        if (action instanceof ChatAction.HideMessage hide) {
            ChatMessageVisibilityStore.hideMessage(hide.messageId());
            ChatTextSelectionState.clearIfMessage(hide.messageId());
            return Optional.of(McText.translatable("chatupgrade.action.hide.done")
                    .withStyle(McFormatting.GRAY));
        }
        if (action instanceof ChatAction.ToggleBlockAuthor) {
            boolean blocked = ChatMessageVisibilityStore.toggleAuthor(selection.message().author());
            if (blocked) {
                ChatTextSelectionState.clearIfAuthor(selection.message().author().identityKey());
            }
            return Optional.of(blockResult(selection.message().author().identityKey(), blocked));
        }
        if (action instanceof ChatAction.CopyText copy) {
            minecraft.setClipboard(copy.text());
            ChatTextSelectionState.clear();
            return Optional.of(McText.translatable("chatupgrade.action.copy.done")
                    .withStyle(McFormatting.GRAY));
        }
        if (action instanceof ChatAction.DebugInfo) {
            String debug = debugMessage(selection.message());
            minecraft.setClipboard(debug);
            ChatTextSelectionState.clear();
            return Optional.of(McText.translatable("chatupgrade.action.debug.done")
                    .withStyle(McFormatting.GRAY));
        }
        if (action instanceof ChatAction.Retract retract) {
            if (!AttachmentSendController.retractMessage(retract.messageId())) {
                return Optional.of(McText.translatable("chatupgrade.retract.denied")
                        .withStyle(McFormatting.RED));
            }
            ChatTextSelectionState.clearIfMessage(retract.messageId());
        }
        return Optional.empty();
    }

    private static McText blockResult(String authorKey, boolean blocked) {
        if (!blocked || authorKey == null || authorKey.isBlank()) {
            return McText.translatable("chatupgrade.action.unblock.done")
                    .withStyle(McFormatting.GRAY);
        }
        McText undo = McText.translatable("chatupgrade.action.block.undo")
                .withStyle(McStyle.EMPTY
                        .withColor(McFormatting.AQUA)
                        .withUnderlined(true)
                        .withClickEvent(McClickEvent.suggestCommand(
                                "/chatupgrade visibility unblock " + authorKey)));
        return McText.translatable("chatupgrade.action.block.done")
                .withStyle(McFormatting.GRAY)
                .append(" ")
                .append(undo);
    }

    private static String debugMessage(com.chat.upgrade.feature.chat.state.RichChatMessage message) {
        return "messageId=" + message.messageId()
                + ", source=" + message.source()
                + ", kind=" + message.kind()
                + ", timestampMs=" + message.serverTimestampMs()
                + ", author=" + message.author().identityKey()
                + ", status=" + message.status();
    }
}