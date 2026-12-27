package com.chat.upgrade.mixin.client;

import com.chat.upgrade.feature.chat.state.ChatMessageKind;

import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.chat.upgrade.bootstrap.ChatUpgradeConfig;
import com.chat.upgrade.bootstrap.MinecraftGuiBridge;
import com.chat.upgrade.feature.media.audio.AudioLoader;
import com.chat.upgrade.feature.media.audio.VoiceShortcutService;
import com.chat.upgrade.feature.media.image.ImageLoader;
import com.chat.upgrade.feature.media.model.InlineResourceType;
import com.chat.upgrade.feature.media.model.RichAttachment;
import com.chat.upgrade.feature.media.video.VideoLoader;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRuntime;
import com.chat.upgrade.feature.chat.ChatMessageClearService;
import com.chat.upgrade.feature.chat.ChatUpgradeChatPipelineGate;
import com.chat.upgrade.feature.chat.ChatUpgradeChatRenderState;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.render.McGraphics;
import com.chat.upgrade.feature.chat.InlineEmojiCodec;
import com.chat.upgrade.feature.chat.InlineEmojiCoordinator;
import com.chat.upgrade.feature.chat.notification.MentionNotificationService;
import com.chat.upgrade.feature.chat.UpgradeBracketCodec;
import com.chat.upgrade.feature.chat.UpgradeChatHudSync;
import com.chat.upgrade.feature.chat.UpgradePhantomCoordinator;
import com.chat.upgrade.feature.chat.UpgradePhantomHudLayout;
import com.chat.upgrade.feature.chat.state.ChatAuthor;
import com.chat.upgrade.feature.chat.state.ChatPrivateMessageResolver;
import com.chat.upgrade.feature.chat.state.RichChatIngress;
import com.chat.upgrade.feature.chat.state.RichChatMessageSource;
import com.chat.upgrade.feature.chat.state.RichChatProjection;
import com.chat.upgrade.feature.chat.state.RichChatProjectionCoordinator;
import com.chat.upgrade.feature.chat.viewport.RichChatViewport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import com.chat.upgrade.api.mc.text.McText;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.util.Mth;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin implements UpgradeChatHudSync {

    @Shadow
    @Final
    private List<GuiMessage.Line> trimmedMessages;
    @Shadow
    private int chatScrollbarPos;

    @Shadow
    protected abstract int getWidth();

    @Shadow
    protected abstract int getHeight();

    @Shadow
    protected abstract double getScale();

    @Shadow
    protected abstract int getLineHeight();

    @Shadow
    public abstract int getLinesPerPage();

    @Unique
    private int chatupgrade$sizeBeforeAdd;
    @Unique
    private int chatupgrade$scrollPosBeforeStep;

    @ModifyVariable(method = "addPlayerMessage", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Component chatupgrade$parsePlayerMessage(Component original) {
        return chatupgrade$processIncoming(original, com.chat.upgrade.feature.chat.state.ChatMessageKind.PLAYER);
    }

    @ModifyVariable(method = { "addClientSystemMessage", "addServerSystemMessage" }, at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Component chatupgrade$parseSystemMessage(Component original) {
        return chatupgrade$processIncoming(original, com.chat.upgrade.feature.chat.state.ChatMessageKind.SYSTEM);
    }

    @Unique
    private Component chatupgrade$processIncoming(
            Component original,
            com.chat.upgrade.feature.chat.state.ChatMessageKind kind) {
        if (RichChatProjectionCoordinator.hasPending()) {
            return original;
        }
        McText wrapped = McText.of(original);
        ChatPrivateMessageResolver.Resolution privateResolution = ChatPrivateMessageResolver.resolve(
                wrapped,
                ChatAuthor.legacy(""));
        InlineEmojiCodec.DecodedEmoji emojiDecoded = InlineEmojiCodec.decodeIncoming(wrapped);
        if (emojiDecoded.hasSlots()) {
            InlineEmojiCoordinator.setPendingSlots(emojiDecoded.slots());
        } else {
            InlineEmojiCoordinator.clearPendingSlots();
        }
        UpgradeBracketCodec.DecodedBracket decoded = UpgradeBracketCodec.decodeIncoming(emojiDecoded.modified());
        privateResolution = chatupgrade$decodePrivateBody(privateResolution);
        List<RichAttachment> attachments = decoded.attachments().stream()
                .filter(RichAttachment::hasRenderableUrl)
                .toList();
        RichChatIngress.recordLegacy(
                "",
                "",
                kind,
                decoded.modified(),
                decoded.modified().getString(),
                attachments,
                emojiDecoded.slots(),
                attachments.isEmpty()
                        ? RichChatMessageSource.VANILLA_TEXT
                        : RichChatMessageSource.BRACKET_PROTOCOL,
                privateResolution);
        if (!attachments.isEmpty()) {
            for (RichAttachment attachment : attachments) {
                chatupgrade$preloadMedia(attachment);
            }
            UpgradePhantomCoordinator.setPendingDecoded(attachments.getFirst());
        }
        return decoded.modified().unwrap();
    }

    @Unique
    private static @Nullable ChatPrivateMessageResolver.Resolution chatupgrade$decodePrivateBody(
            @Nullable ChatPrivateMessageResolver.Resolution resolution) {
        if (resolution == null || resolution.body() == null) {
            return resolution;
        }
        McText decodedBody = UpgradeBracketCodec.decodeIncoming(resolution.body()).modified();
        return new ChatPrivateMessageResolver.Resolution(
                resolution.peerId(),
                resolution.peerPlayerId(),
                resolution.author(),
                decodedBody);
    }

    @Unique
    private void chatupgrade$preloadMedia(RichAttachment attachment) {
        if (attachment == null || !attachment.hasRenderableUrl()) {
            return;
        }
        String url = attachment.requireRenderableUrl();
        if (attachment.type() == InlineResourceType.IMAGE) {
            if (!ChatUpgradeConfig.get().manualImageReveal) {
                ImageLoader.getOrLoad(url);
            }
        } else if (attachment.type() == InlineResourceType.AUDIO) {
            if (!ChatUpgradeConfig.get().manualAudioReveal) {
                AudioLoader.getOrLoad(url);
            }
        } else {
            if (!ChatUpgradeConfig.get().manualVideoReveal) {
                VideoLoader.getOrLoad(url);
            }
        }
    }

    @Inject(method = "addPlayerMessage", at = @At("HEAD"))
    private void chatupgrade$recordSizeBefore(
            Component message, @Nullable MessageSignature sig, @Nullable GuiMessageTag tag,
            CallbackInfo ci) {
        chatupgrade$sizeBeforeAdd = trimmedMessages.size();
    }

    @Inject(method = { "addClientSystemMessage", "addServerSystemMessage" }, at = @At("HEAD"))
    private void chatupgrade$recordSizeBeforeSystem(Component message, CallbackInfo ci) {
        chatupgrade$sizeBeforeAdd = trimmedMessages.size();
    }

    @Inject(method = "addPlayerMessage", at = @At("TAIL"))
    private void chatupgrade$insertPhantomLinesPlayer(
            Component message, @Nullable MessageSignature sig, @Nullable GuiMessageTag tag,
            CallbackInfo ci) {
        chatupgrade$insertPhantoms();
    }

    @Inject(method = { "addClientSystemMessage", "addServerSystemMessage" }, at = @At("TAIL"))
    private void chatupgrade$insertPhantomLinesSystem(Component message, CallbackInfo ci) {
        chatupgrade$insertPhantoms();
    }

    @Inject(method = "clearMessages", at = @At("TAIL"))
    private void chatupgrade$clearRichMessagesAndHistory(boolean clearRecentChat, CallbackInfo ci) {
        ChatMessageClearService.clearMessagesAndHistory();
    }

    @Inject(method = "scrollChat", at = @At("HEAD"), cancellable = true)
    private void chatupgrade$captureScrollBefore(int dir, CallbackInfo ci) {
        if (ChatUpgradeChatPipelineGate.isTakeoverMode()) {
            RichChatViewport.state().scrollByPixels(dir * Math.max(1, getLineHeight()));
            ChatUpgradeChatRenderState.cancelWheelOverscroll();
            ci.cancel();
            return;
        }
        chatupgrade$scrollPosBeforeStep = chatScrollbarPos;
    }

    @Inject(method = "scrollChat", at = @At("TAIL"))
    private void chatupgrade$animateScroll(int dir, CallbackInfo ci) {
        if (!ChatUpgradeChatPipelineGate.shouldUseScrollEnhancements()) {
            return;
        }
        int delta = chatScrollbarPos - chatupgrade$scrollPosBeforeStep;
        ChatUpgradeChatRenderState.onScrollDelta(delta, getLineHeight());
    }

    @Inject(method = "resetChatScroll", at = @At("TAIL"))
    private void chatupgrade$resetSmoothScroll(CallbackInfo ci) {
        if (ChatUpgradeChatPipelineGate.isTakeoverMode()) {
            RichChatViewport.state().scrollToBottom();
        }
        ChatUpgradeChatRenderState.resetScrollAnimation();
    }

    //? if >=26.4 {
    @Inject(
            method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;ILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
            at = @At("HEAD")
    )
    private void chatupgrade$beginSmoothScrollAndClip(
            net.minecraft.client.gui.GuiGraphicsExtractor graphics,
            net.minecraft.client.gui.Font font,
            int ticks,
            ChatComponent.DisplayMode displayMode,
            boolean changeCursorOnInsertions,
            CallbackInfo ci) {
        chatupgrade$beginSmoothScrollAndClipImpl(graphics);
    }
    //? } else {
    /* @Inject( */
            /* method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V", */
            /* at = @At("HEAD") */
    /* ) */
    /* private void chatupgrade$beginSmoothScrollAndClip( */
            /* net.minecraft.client.gui.GuiGraphicsExtractor graphics, */
            /* net.minecraft.client.gui.Font font, */
            /* int ticks, */
            /* int mouseX, */
            /* int mouseY, */
            /* ChatComponent.DisplayMode displayMode, */
            /* boolean changeCursorOnInsertions, */
            /* CallbackInfo ci) { */
        /* chatupgrade$beginSmoothScrollAndClipImpl(graphics); */
    /* } */
    //? }

    @Unique
    private void chatupgrade$beginSmoothScrollAndClipImpl(net.minecraft.client.gui.GuiGraphicsExtractor graphics) {
        int maxWidth = Mth.ceil(getWidth() / getScale());
        int visibleHeight = getLinesPerPage() * getLineHeight();
        if (ChatUpgradeChatPipelineGate.isTakeoverMode()) {
            ChatUpgradeChatRenderState.resetScrollAnimation();
            return;
        }
        if (!ChatUpgradeChatPipelineGate.shouldUseScrollEnhancements()) {
            ChatUpgradeChatRenderState.resetScrollAnimation();
            return;
        }
        ChatUpgradeChatRenderState.beginRenderPass(McGraphics.of(graphics), graphics.guiHeight(), getScale(), visibleHeight, maxWidth);
    }

    //? if >=26.4 {
    @Inject(
            method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;ILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
            at = @At("RETURN")
    )
    private void chatupgrade$endSmoothScrollAndClip(
            net.minecraft.client.gui.GuiGraphicsExtractor graphics,
            net.minecraft.client.gui.Font font,
            int ticks,
            ChatComponent.DisplayMode displayMode,
            boolean changeCursorOnInsertions,
            CallbackInfo ci) {
        chatupgrade$endSmoothScrollAndClipImpl(graphics, font);
    }
    //? } else {
    /* @Inject( */
            /* method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V", */
            /* at = @At("RETURN") */
    /* ) */
    /* private void chatupgrade$endSmoothScrollAndClip( */
            /* net.minecraft.client.gui.GuiGraphicsExtractor graphics, */
            /* net.minecraft.client.gui.Font font, */
            /* int ticks, */
            /* int mouseX, */
            /* int mouseY, */
            /* ChatComponent.DisplayMode displayMode, */
            /* boolean changeCursorOnInsertions, */
            /* CallbackInfo ci) { */
        /* chatupgrade$endSmoothScrollAndClipImpl(graphics, font); */
    /* } */
    //? }

    @Unique
    private void chatupgrade$endSmoothScrollAndClipImpl(
            net.minecraft.client.gui.GuiGraphicsExtractor graphics,
            net.minecraft.client.gui.Font font) {
        if (!ChatUpgradeChatPipelineGate.isTakeoverMode()
                && ChatUpgradeChatPipelineGate.shouldUseScrollEnhancements()) {
            ChatUpgradeChatRenderState.endRenderPass(McGraphics.of(graphics));
        }
        UiRuntime.renderSurface(
                UiDocuments.MENTION_NOTIFICATION,
                McGraphics.of(graphics),
                McFont.of(font),
                Map.of(
                        "width", graphics.guiWidth(),
                        "height", graphics.guiHeight(),
                        "mode", "hud"));
        if (MinecraftGuiBridge.currentScreen(Minecraft.getInstance()) == null) {
            VoiceShortcutService.renderPrompt(McGraphics.of(graphics), McFont.of(font), graphics.guiWidth(), graphics.guiHeight());
        }
    }

    @Redirect(
            method = "forEachLine",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/ChatComponent;getLinesPerPage()I"
            )
    )
    private int chatupgrade$expandPerPageWhenSubLineVisible(ChatComponent instance) {
        int perPage = getLinesPerPage();
        if (ChatUpgradeChatPipelineGate.isTakeoverMode()) {
            return perPage;
        }
        if (!ChatUpgradeChatPipelineGate.shouldUseScrollEnhancements()) {
            return perPage;
        }
        if (Math.abs(ChatUpgradeChatRenderState.smoothOffsetPx()) > 1.0e-3F) {
            return perPage + 1;
        }
        return perPage;
    }

    @Unique
    private void chatupgrade$insertPhantoms() {
        if (!RichChatProjectionCoordinator.hasPending()
                && !UpgradePhantomCoordinator.hasPendingDecoded()) {
            return;
        }
        RichChatProjection projection = RichChatProjectionCoordinator.consumeNext();
        if (projection != null) {
            if (projection.hasMediaBlock()) {
                chatupgrade$insertProjectedPhantom(projection.mediaAttachment());
            }
            return;
        }
        UpgradePhantomCoordinator.PendingDecoded pending = UpgradePhantomCoordinator.consumePendingDecoded();
        chatupgrade$insertAttachmentPhantom(pending.attachment());
    }

    @Unique
    private void chatupgrade$insertProjectedPhantom(RichAttachment attachment) {
        UpgradePhantomCoordinator.consumePendingDecoded();
        chatupgrade$insertAttachmentPhantom(attachment);
    }

    @Unique
    private void chatupgrade$insertAttachmentPhantom(RichAttachment attachment) {
        if (attachment == null || !attachment.hasRenderableUrl()) {
            return;
        }
        String url = attachment.requireRenderableUrl();
        InlineResourceType type = attachment.type();
        int linesAdded = trimmedMessages.size() - chatupgrade$sizeBeforeAdd;
        if (linesAdded <= 0) {
            return;
        }
        GuiMessage parentMessage = trimmedMessages.get(0).parent();
        switch (type) {
            case AUDIO -> UpgradePhantomHudLayout.onAudioMessageCommitted(url, attachment, parentMessage, trimmedMessages);
            case VIDEO -> UpgradePhantomHudLayout.onVideoMessageCommitted(url, attachment, parentMessage, trimmedMessages);
            case IMAGE -> UpgradePhantomHudLayout.onUrlMessageCommitted(url, attachment, parentMessage, trimmedMessages);
        }
    }

    @Override
    public void refreshInlineLayoutForUrl(String url) {
        if (url.startsWith("audio:")) {
            UpgradePhantomHudLayout.syncLayoutForAudio(url.substring("audio:".length()), trimmedMessages);
        } else if (url.startsWith("video:")) {
            UpgradePhantomHudLayout.syncLayoutForVideo(url.substring("video:".length()), trimmedMessages);
        } else {
            UpgradePhantomHudLayout.syncLayoutForUrl(url, trimmedMessages);
        }
    }

    @Override
    public void requestLayoutSyncForUrl(String url) {
        refreshInlineLayoutForUrl(url);
    }
}
