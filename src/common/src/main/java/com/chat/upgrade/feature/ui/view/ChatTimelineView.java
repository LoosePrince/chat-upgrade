package com.chat.upgrade.feature.ui.view;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.chat.upgrade.bootstrap.ChatClientConfigRuntime;
import com.chat.upgrade.bootstrap.ChatUpgradeFormatters;
import com.chat.upgrade.feature.media.audio.AudioEntry;
import com.chat.upgrade.feature.media.audio.AudioLoader;
import com.chat.upgrade.feature.media.audio.AudioPlayerService;
import com.chat.upgrade.feature.media.image.ImageEntry;
import com.chat.upgrade.feature.media.image.ImageLoader;
import com.chat.upgrade.feature.media.model.MediaFailureKind;
import com.chat.upgrade.feature.media.model.RichAttachment;
import com.chat.upgrade.feature.media.video.VideoEntry;
import com.chat.upgrade.feature.media.video.VideoLoader;
import com.chat.upgrade.feature.media.video.VideoPlayerService;
import com.chat.upgrade.ui.api.UiMotion;
import com.chat.upgrade.ui.binding.UiBindingContext;
import com.chat.upgrade.ui.style.UiColorParser;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.feature.ui.UiAppearanceVariables;
import com.chat.upgrade.feature.chat.InlineEmojiLayout;
import com.chat.upgrade.feature.chat.InlineEmojiSlot;
import com.chat.upgrade.feature.chat.interaction.ChatTextSelectionState;
import com.chat.upgrade.feature.chat.scene.ChatScene;
import com.chat.upgrade.feature.chat.state.ChatMessageMetadata;
import com.chat.upgrade.feature.chat.state.RichChatMessageStatus;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceSnapshot;
import com.chat.upgrade.feature.chat.viewport.RichChatLayout;
import com.chat.upgrade.feature.chat.viewport.RichChatMediaHoverState;
import com.chat.upgrade.feature.chat.viewport.RichChatMediaLayout;
import com.chat.upgrade.feature.chat.viewport.RichChatMessageLayout;
import com.chat.upgrade.feature.chat.viewport.RichChatRenderNode;
import com.chat.upgrade.feature.chat.viewport.RichChatRenderNodeKind;
import com.chat.upgrade.feature.chat.viewport.RichChatViewportMetrics;
import com.chat.upgrade.feature.chat.viewport.RichChatViewportState;
import com.chat.upgrade.ui.render.UiPrimitives;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.text.McFormattedText;
import com.chat.upgrade.api.mc.client.McI18n;
import com.chat.upgrade.api.mc.client.McResourceId;
import com.chat.upgrade.api.mc.util.McUtil;

/** Config-driven chat timeline rendering. */
public final class ChatTimelineView {
    private ChatTimelineView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.binding("timelineMessages", (context, args) -> messages(context));
        registrar.binding("timelineScrollbar", (context, args) -> scrollbar(context));
        registrar.binding("mediaLeftTimeText", (context, args) -> ChatUpgradeFormatters.formatMs(
                context.variable("positionMs") instanceof Number number ? Math.max(0L, number.longValue()) : 0L));
        registrar.binding("mediaRightTimeText", (context, args) -> ChatUpgradeFormatters.formatMs(
                context.variable("durationMs") instanceof Number number ? Math.max(0L, number.longValue()) : 0L));
        registrar.binding("timelineHasScrollbar", (context, args) -> scrollbar(context) != null);
        registrar.surface(UiDocuments.CHAT_TIMELINE, ChatTimelineView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        Object sceneValue = context.variable("scene");
        Object stateValue = context.variable("state");
        if (context.graphics() == null || context.font() == null
                || !(sceneValue instanceof ChatScene scene)
                || !(stateValue instanceof RichChatViewportState state)) {
            return false;
        }
        int contentToLocalY = context.variable("contentToLocalY") instanceof Number number ? number.intValue() : 0;
        int ticks = context.variable("ticks") instanceof Number number ? number.intValue() : 0;
        boolean foreground = Boolean.TRUE.equals(context.variable("foreground"));
        boolean newMessageSinceScroll = Boolean.TRUE.equals(context.variable("newMessageSinceScroll"));
        ChatAppearanceSnapshot appearance = scene.surface().appearance();
        Map<String, String> runtime = UiAppearanceVariables.of(appearance);
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("scene", scene);
        variables.put("state", state);
        variables.put("contentToLocalY", contentToLocalY);
        variables.put("ticks", ticks);
        variables.put("foreground", foreground);
        variables.put("newMessageSinceScroll", newMessageSinceScroll);
        return UiRegistry.INSTANCE.render(
                UiDocuments.CHAT_TIMELINE,
                context.graphics(),
                context.font(),
                context.mouseX(),
                context.mouseY(),
                context.partialTick(),
                runtime,
                variables);
    }

    private static List<Map<String, Object>> messages(UiBindingContext context) {
        ChatScene scene = scene(context);
        RichChatViewportState state = state(context);
        if (scene == null || state == null) {
            return List.of();
        }
        int contentToLocalY = context.variable("contentToLocalY") instanceof Number number ? number.intValue() : 0;
        int ticks = context.variable("ticks") instanceof Number number ? number.intValue() : 0;
        boolean foreground = Boolean.TRUE.equals(context.variable("foreground"));
        RichChatViewportMetrics metrics = scene.viewport();
        ChatAppearanceSnapshot appearance = scene.surface().appearance();
        List<Map<String, Object>> result = new ArrayList<>();
        for (RichChatMessageLayout message : scene.timeline().messages()) {
            float alpha = visibleMessageAlpha(message, state.visibleTop(), state.visibleBottom(), ticks, foreground)
                    * UiMotion.messageOpacity(message.message(), ticks);
            if (alpha <= 1.0e-5F) {
                continue;
            }
            int offsetY = contentToLocalY + UiMotion.messageEnterOffsetY(message.message(), ticks);
            result.add(message(context, message, appearance, metrics, offsetY, alpha));
        }
        return result;
    }

    private static Map<String, Object> message(
            UiBindingContext context,
            RichChatMessageLayout message,
            ChatAppearanceSnapshot appearance,
            RichChatViewportMetrics metrics,
            int offsetY,
            float alpha) {
        ChatAppearanceSnapshot.Message tokens = appearance.message();
        Map<String, Object> row = new LinkedHashMap<>();
        UiBounds visual = message.visualBounds().translateY(offsetY);
        row.put("left", visual.left());
        row.put("top", visual.top());
        row.put("width", visual.width());
        row.put("height", visual.height());
        row.put("hasBubble", appearance.messageBubbles());
        int fill;
        int border;
        if (message.message().status() == RichChatMessageStatus.DELETED) {
            fill = tokens.deletedBackground();
            border = tokens.deletedBorder();
        } else {
            fill = tokens.background(message.timeline().kind());
            border = tokens.border(message.timeline().kind());
        }
        float backgroundOpacity = alpha * metrics.backgroundOpacity();
        row.put("bubbleBackground", css(fill, backgroundOpacity));
        row.put("bubbleBorder", css(border, backgroundOpacity));
        row.put("bubbleBorderWidth", tokens.bubbleBorderWidth());
        row.put("bubbleRadius", appearance.cornerRadius());
        row.put("vanillaRows", vanillaRows(message, tokens, offsetY, backgroundOpacity));
        Map<String, Object> reply = reply(message, appearance, offsetY, backgroundOpacity);
        row.put("reply", reply);
        row.put("hasReply", reply != null);
        row.put("nodes", nodes(context, message, appearance, metrics, offsetY, alpha));
        Map<String, Object> identity = identity(message, appearance, metrics, offsetY, alpha);
        row.put("identity", identity);
        row.put("hasIdentity", identity != null);
        Map<String, Object> metadata = metadata(message, appearance, metrics, offsetY, alpha);
        row.put("metadata", metadata);
        row.put("hasMetadata", metadata != null);
        return row;
    }

    private static List<Map<String, Object>> vanillaRows(
            RichChatMessageLayout message,
            ChatAppearanceSnapshot.Message tokens,
            int offsetY,
            float opacity) {
        int background = UiPrimitives.withOpacity(tokens.lineBackground(), opacity);
        if (!UiPrimitives.visible(background)) {
            return List.of();
        }
        UiBounds messageBounds = message.bounds().translateY(offsetY);
        Set<Integer> paintedRows = new HashSet<>();
        List<Map<String, Object>> rows = new ArrayList<>();
        if (message.metadataBounds() != null) {
            addVanillaRow(rows, paintedRows, messageBounds, message.metadataBounds().translateY(offsetY), background);
        }
        for (RichChatRenderNode node : message.nodes()) {
            addVanillaRow(rows, paintedRows, messageBounds, node.bounds().translateY(offsetY), background);
        }
        return rows;
    }

    private static void addVanillaRow(
            List<Map<String, Object>> rows,
            Set<Integer> paintedRows,
            UiBounds messageBounds,
            UiBounds row,
            int background) {
        if (!paintedRows.add(row.top())) {
            return;
        }
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("left", messageBounds.left());
        item.put("top", row.top());
        item.put("width", messageBounds.width());
        item.put("height", row.height());
        item.put("color", UiColorParser.toCss(background));
        rows.add(item);
    }

    private static Map<String, Object> reply(
            RichChatMessageLayout message,
            ChatAppearanceSnapshot appearance,
            int offsetY,
            float opacity) {
        if (!appearance.messageBubbles()) {
            return null;
        }
        UiBounds visual = message.visualBounds();
        int left = Integer.MAX_VALUE;
        int top = Integer.MAX_VALUE;
        int right = Integer.MIN_VALUE;
        int bottom = Integer.MIN_VALUE;
        for (RichChatRenderNode node : message.nodes()) {
            if (node.kind() != RichChatRenderNodeKind.REPLY) {
                continue;
            }
            left = Math.min(left, node.bounds().left());
            top = Math.min(top, node.bounds().top());
            right = Math.max(right, node.bounds().right());
            bottom = Math.max(bottom, node.bounds().bottom());
        }
        if (left == Integer.MAX_VALUE) {
            return null;
        }
        UiBounds reply = new UiBounds(
                Math.max(visual.left(), left - 2),
                top,
                Math.min(visual.right(), right + 2),
                bottom).translateY(offsetY);
        ChatAppearanceSnapshot.Message tokens = appearance.message();
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("left", reply.left());
        item.put("top", reply.top());
        item.put("width", reply.width());
        item.put("height", reply.height());
        item.put("background", css(tokens.replyBackground(), opacity));
        item.put("border", css(tokens.replyBorder(), opacity));
        item.put("borderWidth", tokens.bubbleBorderWidth());
        item.put("radius", appearance.cornerRadius());
        return item;
    }

    private static List<Map<String, Object>> nodes(
            UiBindingContext context,
            RichChatMessageLayout message,
            ChatAppearanceSnapshot appearance,
            RichChatViewportMetrics metrics,
            int offsetY,
            float alpha) {
        List<Map<String, Object>> result = new ArrayList<>();
        ChatAppearanceSnapshot.Message tokens = appearance.message();
        ChatAppearanceSnapshot.Media media = appearance.media();
        int visibleTop = state(context) == null ? Integer.MIN_VALUE : state(context).visibleTop();
        int visibleBottom = state(context) == null ? Integer.MAX_VALUE : state(context).visibleBottom();
        float textOpacity = alpha * metrics.textOpacity();
        for (RichChatRenderNode node : message.nodes()) {
            if (!node.bounds().intersectsVerticalRange(visibleTop, visibleBottom)) {
                continue;
            }
            if (node.text() != null) {
                UiBounds line = node.bounds().translateY(offsetY);
                ChatTextSelectionState.LineSelection selection = ChatTextSelectionState.selectionFor(
                        message.message().messageId(),
                        node.order());
                if (selection != null) {
                    String plain = plainText(node.text());
                    int start = Math.clamp(selection.startIndex(), 0, plain.length());
                    int end = Math.clamp(selection.endIndex(), start, plain.length());
                    if (end > start) {
                        int left = line.left() + selection.startPixel();
                        int right = line.left() + selection.endPixel();
                        Map<String, Object> item = nodeFlags();
                        item.put("kind", "SELECTION");
                        item.put("selection", true);
                        item.put("left", left);
                        item.put("top", line.top());
                        item.put("width", Math.max(1, right - left));
                        item.put("height", line.height());
                        item.put("color", css(0x805A8DFF, alpha));
                        result.add(item);
                    }
                }
                int textColor = switch (node.kind()) {
                    case DELETED -> tokens.deletedText();
                    case REPLY -> tokens.replyText();
                    case SYSTEM -> tokens.systemText();
                    default -> tokens.text();
                };
                Map<String, Object> item = nodeFlags();
                item.put("kind", "TEXT");
                item.put("textNode", true);
                item.put("left", line.left());
                item.put("top", line.top());
                item.put("width", line.width());
                item.put("height", line.height());
                item.put("text", node.text());
                item.put("color", css(textColor, textOpacity));
                result.add(item);
                int textY = line.bottom() - metrics.entryBottomToMessageY();
                for (InlineEmojiSlot slot : node.inlineEmojiSlots()) {
                    InlineEmojiLayout.Placement placement = InlineEmojiLayout.place(
                            context.render().font(),
                            node.text(),
                            slot.charIndex(),
                            line.left(),
                            textY);
                    ImageEntry entry = ImageLoader.getOrLoad(slot.iconUrl());
                    McResourceId texture = entry.isAnimated()
                            ? entry.textureIdAtMillis(McUtil.millis())
                            : entry.getTextureId();
                    Map<String, Object> emoji = nodeFlags();
                    emoji.put("kind", "INLINE_EMOJI");
                    emoji.put("inlineEmoji", true);
                    emoji.put("left", placement.x());
                    emoji.put("top", placement.y());
                    emoji.put("width", placement.size());
                    emoji.put("height", placement.size());
                    emoji.put("texture", texture);
                    emoji.put("loaded", entry.getState() == ImageEntry.State.LOADED && texture != null);
                    emoji.put("opacity", textOpacity);
                    result.add(emoji);
                }
            } else {
                UiBounds bounds = node.bounds().translateY(offsetY);
                Map<String, Object> item = nodeFlags();
                item.put("kind", "ATTACHMENT");
                item.put("attachmentNode", true);
                item.put("left", bounds.left());
                item.put("top", bounds.top());
                item.put("width", bounds.width());
                item.put("height", bounds.height());
                item.put("attachmentKind", node.kind());
                item.put("attachment", node.attachment());
                item.put("opacity", alpha);
                item.put("media", mediaCard(
                        node.kind(),
                        node.attachment(),
                        bounds,
                        alpha,
                        appearance,
                        context.render() == null ? null : context.render().font()));
                result.add(item);
            }
        }
        return result;
    }

    private static Map<String, Object> nodeFlags() {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("selection", false);
        item.put("textNode", false);
        item.put("inlineEmoji", false);
        item.put("attachmentNode", false);
        return item;
    }

    public static Map<String, Object> mediaCard(
            RichChatRenderNodeKind kind,
            RichAttachment attachment,
            UiBounds bounds,
            float alpha,
            ChatAppearanceSnapshot appearance,
            McFont font) {
        ChatAppearanceSnapshot.Media tokens = appearance.media();
        Map<String, Object> media = new LinkedHashMap<>();
        media.put("left", bounds.left());
        media.put("top", bounds.top());
        media.put("width", bounds.width());
        media.put("height", bounds.height());
        media.put("cardBackground", css(tokens.cardBackground(), alpha));
        media.put("cardBorder", css(tokens.cardBorder(), alpha));
        media.put("radius", appearance.cornerRadius());
        boolean pending = attachment == null || kind == RichChatRenderNodeKind.ATTACHMENT_PENDING || !attachment.hasRenderableUrl();
        boolean failed = kind == RichChatRenderNodeKind.ATTACHMENT_FAILED;
        boolean image = kind == RichChatRenderNodeKind.IMAGE && !pending && !failed;
        boolean audio = kind == RichChatRenderNodeKind.AUDIO && !pending && !failed;
        boolean video = kind == RichChatRenderNodeKind.VIDEO && !pending && !failed;
        media.put("pending", pending);
        media.put("failed", failed);
        media.put("image", image);
        media.put("audio", audio);
        media.put("video", video);
        media.put("statusVisible", false);
        media.put("statusBackground", "transparent");
        media.put("statusText", "");
        media.put("statusTextColor", "transparent");
        media.put("statusLeft", bounds.left() + 6);
        media.put("statusTop", bounds.top() + 1);
        media.put("statusWidth", Math.max(1, bounds.width() - 6));
        media.put("statusHeight", Math.max(1, bounds.height() - 1));
        media.put("imageLoading", false);
        media.put("imageLoaded", false);
        media.put("imageTexture", null);
        media.put("imageWidth", bounds.width());
        media.put("imageHeight", bounds.height());
        media.put("imageTextureWidth", 16);
        media.put("imageTextureHeight", 16);
        media.put("imageLoadingBackground", css(tokens.loadingBackground(), alpha));
        media.put("imageLoadingText", "");
        media.put("imageLoadingTextColor", css(tokens.muted(), alpha));
        media.put("imageSweepLeft", bounds.left() + 8);
        media.put("imageSweepTop", bounds.bottom() - 7);
        media.put("imageSweepWidth", Math.min(48, Math.max(1, bounds.width() - 16)));
        media.put("imageSweepHeight", 4);
        media.put("imageSweepColor", css(tokens.progressFill(), alpha));
        media.put("audioLoading", false);
        media.put("audioLoaded", false);
        media.put("audioFailed", false);
        media.put("audioTitle", "");
        media.put("audioTitleLeft", bounds.left());
        media.put("audioTitleTop", bounds.top());
        media.put("audioTitleWidth", bounds.width());
        media.put("audioTitleHeight", 10);
        media.put("audioTitleColor", css(tokens.text(), alpha));
        media.put("audioMutedColor", css(tokens.muted(), alpha));
        media.put("audioCompact", false);
        media.put("audioPlayLeft", bounds.left());
        media.put("audioPlayTop", bounds.top());
        media.put("audioPlayWidth", 18);
        media.put("audioPlayHeight", 18);
        media.put("audioPlayIcon", "PLAY");
        media.put("audioPlayBackground", css(tokens.controlBackground(), alpha));
        media.put("audioLoopLeft", bounds.left());
        media.put("audioLoopTop", bounds.top());
        media.put("audioLoopWidth", 14);
        media.put("audioLoopHeight", 14);
        media.put("audioLoopBackground", css(tokens.controlBackground(), alpha));
        media.put("audioOpenLeft", bounds.left());
        media.put("audioOpenTop", bounds.top());
        media.put("audioOpenWidth", 14);
        media.put("audioOpenHeight", 14);
        media.put("audioOpenBackground", css(tokens.controlBackground(), alpha));
        media.put("audioPopoutLeft", bounds.left());
        media.put("audioPopoutTop", bounds.top());
        media.put("audioPopoutWidth", 14);
        media.put("audioPopoutHeight", 14);
        media.put("audioPopoutIcon", "POPOUT");
        media.put("audioPopoutBackground", css(tokens.controlBackground(), alpha));
        media.put("audioIconColor", css(tokens.text(), alpha));
        media.put("audioProgressLeft", bounds.left());
        media.put("audioProgressTop", bounds.top());
        media.put("audioProgressWidth", bounds.width());
        media.put("audioProgressHeight", 4);
        media.put("audioProgressRatio", 0.0D);
        media.put("audioProgressTrack", css(tokens.progressTrack(), alpha));
        media.put("audioProgressFill", css(tokens.progressFill(), alpha));
        media.put("audioCurrentLeft", bounds.left());
        media.put("audioCurrentTop", bounds.top());
        media.put("audioCurrentWidth", bounds.width());
        media.put("audioCurrentHeight", 10);
        media.put("audioCurrentText", "");
        media.put("audioDurationLeft", bounds.left());
        media.put("audioDurationTop", bounds.top());
        media.put("audioDurationWidth", bounds.width());
        media.put("audioDurationHeight", 10);
        media.put("audioDurationText", "");
        media.put("audioLoadingLabel", "");
        media.put("audioLoadingLeft", bounds.left());
        media.put("audioLoadingTop", bounds.top());
        media.put("audioLoadingWidth", bounds.width());
        media.put("audioLoadingHeight", 10);
        media.put("videoLoading", false);
        media.put("videoLoaded", false);
        media.put("videoFailed", false);
        media.put("videoCompact", false);
        media.put("videoPreviewLeft", bounds.left());
        media.put("videoPreviewTop", bounds.top());
        media.put("videoPreviewWidth", bounds.width());
        media.put("videoPreviewHeight", bounds.height());
        media.put("videoPreviewBackground", css(tokens.mediaBackground(), alpha));
        media.put("videoFrameLeft", bounds.left());
        media.put("videoFrameTop", bounds.top());
        media.put("videoFrameWidth", 0);
        media.put("videoFrameHeight", 0);
        media.put("videoFrameTexture", null);
        media.put("videoFrameLoaded", false);
        media.put("videoRawWidth", 16);
        media.put("videoRawHeight", 16);
        media.put("videoShowTitle", false);
        media.put("videoTitleScrimLeft", bounds.left());
        media.put("videoTitleScrimTop", bounds.top());
        media.put("videoTitleScrimWidth", bounds.width());
        media.put("videoTitleScrimHeight", 0);
        media.put("videoTitleScrimColor", css(tokens.scrim(), alpha));
        media.put("videoTitleLeft", bounds.left());
        media.put("videoTitleTop", bounds.top());
        media.put("videoTitleWidth", bounds.width());
        media.put("videoTitleHeight", 10);
        media.put("videoTitleText", "");
        media.put("videoTitleColor", css(tokens.text(), alpha));
        media.put("videoShowOpen", false);
        media.put("videoOpenLeft", bounds.left());
        media.put("videoOpenTop", bounds.top());
        media.put("videoOpenWidth", 14);
        media.put("videoOpenHeight", 14);
        media.put("videoOpenBackground", css(tokens.controlBackground(), alpha));
        media.put("videoShowPlay", false);
        media.put("videoPlayLeft", bounds.left());
        media.put("videoPlayTop", bounds.top());
        media.put("videoPlayWidth", 18);
        media.put("videoPlayHeight", 18);
        media.put("videoPlayIcon", "PLAY");
        media.put("videoPlayBackground", css(tokens.controlBackground(), alpha));
        media.put("videoShowControls", false);
        media.put("videoControlsScrimLeft", bounds.left());
        media.put("videoControlsScrimTop", bounds.top());
        media.put("videoControlsScrimWidth", bounds.width());
        media.put("videoControlsScrimHeight", 0);
        media.put("videoControlsScrimColor", css(tokens.scrim(), alpha));
        media.put("videoLeftTimeLeft", bounds.left());
        media.put("videoLeftTimeTop", bounds.top());
        media.put("videoLeftTimeWidth", 24);
        media.put("videoLeftTimeHeight", 10);
        media.put("videoLeftTimeText", "");
        media.put("videoRightTimeLeft", bounds.left());
        media.put("videoRightTimeTop", bounds.top());
        media.put("videoRightTimeWidth", 24);
        media.put("videoRightTimeHeight", 10);
        media.put("videoRightTimeText", "");
        media.put("videoTimeColor", css(tokens.muted(), alpha));
        media.put("videoProgressLeft", bounds.left());
        media.put("videoProgressTop", bounds.top());
        media.put("videoProgressWidth", bounds.width());
        media.put("videoProgressHeight", 4);
        media.put("videoProgressRatio", 0.0D);
        media.put("videoProgressTrack", css(tokens.progressTrack(), alpha));
        media.put("videoProgressFill", css(tokens.progressFill(), alpha));
        media.put("videoLoadingLabel", "");
        media.put("videoLoadingTextColor", css(tokens.muted(), alpha));
        media.put("videoIconColor", css(tokens.text(), alpha));
        media.put("audioTitleVisible", false);
        media.put("audioLoopVisible", false);
        media.put("audioOpenVisible", false);
        media.put("audioPopoutButtonVisible", false);
        media.put("audioPopoutIconVisible", false);
        media.put("audioCurrentVisible", false);
        media.put("audioDurationVisible", false);
        media.put("videoTitleVisible", false);
        if (pending) {
            media.put("statusVisible", true);
            media.put("statusBackground", css(tokens.pendingBackground(), alpha));
            media.put("statusText", McI18n.get("chatupgrade.hud.image.downloading"));
            media.put("statusTextColor", css(tokens.muted(), alpha));
            return media;
        }
        if (failed) {
            media.put("statusVisible", true);
            media.put("statusBackground", css(tokens.failureBackground(), alpha));
            media.put("statusText", failureLabel(attachment));
            media.put("statusTextColor", css(tokens.failureText(), alpha));
            return media;
        }
        if (image) {
            String url = attachment.requireRenderableUrl();
            ImageEntry entry = ImageLoader.getOrLoad(url);
            if (entry.getState() == ImageEntry.State.LOADED) {
                McResourceId texture = entry.isAnimated() ? entry.textureIdAtMillis(McUtil.millis()) : entry.getTextureId();
                media.put("imageLoaded", texture != null);
                media.put("imageTexture", texture);
                media.put("imageWidth", Math.min(Math.max(1, bounds.width()), entry.getWidth()));
                media.put("imageHeight", Math.min(Math.max(1, bounds.height()), entry.getHeight()));
                media.put("imageTextureWidth", Math.max(1, entry.getTextureWidth()));
                media.put("imageTextureHeight", Math.max(1, entry.getTextureHeight()));
            } else if (entry.getState() == ImageEntry.State.LOADING) {
                media.put("imageLoading", true);
                media.put("imageLoadingText", entry.getLoadPhase() == ImageEntry.LoadPhase.DECODE
                        ? McI18n.get("chatupgrade.hud.image.processing")
                        : McI18n.get("chatupgrade.hud.image.downloading"));
                int width = Math.max(1, bounds.width());
                int sweepWidth = Math.min(48, Math.max(1, width - 16));
                int travel = Math.max(1, width - 16 - sweepWidth);
                int sweepX = bounds.left() + 8 + (int) ((McUtil.millis() / 35L) % travel);
                media.put("imageSweepLeft", sweepX);
                media.put("imageSweepWidth", sweepWidth);
            } else {
                media.put("statusVisible", true);
                media.put("statusBackground", css(tokens.failureBackground(), alpha));
                media.put("statusText", McI18n.get("chatupgrade.inline.state.image_failed"));
                media.put("statusTextColor", css(tokens.failureText(), alpha));
            }
            return media;
        }
        if (audio) {
            String url = attachment.requireRenderableUrl();
            AudioEntry entry = AudioLoader.getOrLoad(url);
            boolean compact = ChatClientConfigRuntime.uiPreferences().compactMediaCards();
            RichChatMediaLayout.AudioGeometry geometry = RichChatMediaLayout.audio(bounds, compact);
            String name = RichChatMediaLayout.displayName(attachment.displayName(), url);
            media.put("audioCompact", compact);
            media.put("audioTitleVisible", true);
            media.put("audioTitle", name);
            putBounds(media, "audioTitle", geometry.title());
            media.put("audioPlayIcon", AudioPlayerService.isPlaying(url) ? "PAUSE" : "PLAY");
            media.put("audioPlayBackground", css(
                    AudioPlayerService.isPlaying(url) ? tokens.controlActiveBackground() : tokens.controlBackground(), alpha));
            putBounds(media, "audioPlay", geometry.play());
            media.put("audioLoopBackground", css(
                    AudioPlayerService.isLoopEnabled(url) ? tokens.controlActiveBackground() : tokens.controlBackground(), alpha));
            putBounds(media, "audioLoop", geometry.loop());
            putBounds(media, "audioOpen", geometry.open());
            putBounds(media, "audioPopout", geometry.popout());
            media.put("audioPopoutIcon", compact ? "MORE" : "POPOUT");
            media.put("audioPopoutBackground", css(tokens.controlBackground(), alpha));
            putBounds(media, "audioProgress", geometry.progress());
            putBounds(media, "audioCurrent", geometry.currentTime());
            putBounds(media, "audioDuration", geometry.durationTime());
            if (entry.getState() == AudioEntry.State.LOADING) {
                media.put("audioLoading", true);
                media.put("audioLoadingLabel", entry.getLoadPhase() == AudioEntry.LoadPhase.DECODE
                        ? McI18n.get("chatupgrade.hud.audio.processing")
                        : McI18n.get("chatupgrade.hud.audio.downloading"));
                media.put("audioLoadingLeft", geometry.progress().left());
                media.put("audioLoadingTop", geometry.progress().top() - 2);
                media.put("audioLoadingWidth", geometry.progress().width());
                media.put("audioLoadingHeight", 10);
                return media;
            }
            if (entry.getState() == AudioEntry.State.FAILED) {
                media.put("audioFailed", true);
                media.put("audioTitleVisible", false);
                media.put("statusVisible", true);
                media.put("statusBackground", css(tokens.failureBackground(), alpha));
                media.put("statusText", McI18n.get("chatupgrade.hud.audio.failed"));
                media.put("statusTextColor", css(tokens.failureText(), alpha));
                return media;
            }
            media.put("audioLoaded", true);
            media.put("audioLoopVisible", !compact);
            media.put("audioOpenVisible", !compact);
            media.put("audioPopoutButtonVisible", !compact);
            media.put("audioPopoutIconVisible", compact);
            media.put("audioCurrentVisible", !compact);
            media.put("audioDurationVisible", compact);
            long pos = Math.max(0L, AudioPlayerService.positionMs(url));
            long total = AudioPlayerService.durationMs(url);
            if (total <= 0L) {
                total = entry.getDurationMs();
            }
            total = Math.max(0L, total);
            media.put("audioProgressRatio", total <= 0L ? 0.0D : Math.clamp((double) pos / total, 0.0D, 1.0D));
            media.put("audioCurrentText", ChatUpgradeFormatters.formatMs(pos) + " / " + ChatUpgradeFormatters.formatMs(total));
            media.put("audioDurationText", ChatUpgradeFormatters.formatMs(total));
            return media;
        }
        if (video) {
            String url = attachment.requireRenderableUrl();
            VideoEntry entry = VideoLoader.getOrLoad(url);
            boolean compact = ChatClientConfigRuntime.uiPreferences().compactMediaCards();
            boolean hovered = RichChatMediaHoverState.contains(bounds);
            long pos = Math.max(0L, VideoPlayerService.positionMs(url));
            long total = VideoPlayerService.durationMs(url);
            if (total <= 0L) {
                total = entry.getDurationMs();
            }
            total = Math.max(0L, total);
            RichChatMediaLayout.VideoGeometry geometry = RichChatMediaLayout.video(
                    bounds,
                    font,
                    pos,
                    total,
                    entry.getRawWidth(),
                    entry.getRawHeight(),
                    compact);
            String name = RichChatMediaLayout.displayName(attachment.displayName(), url);
            media.put("videoCompact", compact);
            putBounds(media, "videoPreview", geometry.preview());
            putBounds(media, "videoFrame", geometry.frame());
            putBounds(media, "videoTitle", geometry.title());
            putBounds(media, "videoOpen", geometry.open());
            putBounds(media, "videoPlay", geometry.play());
            putBounds(media, "videoProgress", geometry.progress());
            putBounds(media, "videoLeftTime", geometry.leftTime());
            putBounds(media, "videoRightTime", geometry.rightTime());
            media.put("videoTitleText", name);
            media.put("videoRawWidth", Math.max(1, entry.getRawWidth()));
            media.put("videoRawHeight", Math.max(1, entry.getRawHeight()));
            media.put("videoLeftTimeText", ChatUpgradeFormatters.formatMs(pos));
            media.put("videoRightTimeText", ChatUpgradeFormatters.formatMs(total));
            media.put("videoProgressRatio", total <= 0L ? 0.0D : Math.clamp((double) pos / total, 0.0D, 1.0D));
            media.put("videoTimeColor", css(compact ? tokens.text() : tokens.muted(), alpha));
            if (entry.getState() == VideoEntry.State.LOADING) {
                media.put("videoLoading", true);
                media.put("videoTitleVisible", true);
                media.put("videoLoadingLabel", entry.getLoadPhase() == VideoEntry.LoadPhase.DECODE
                        ? McI18n.get("chatupgrade.hud.video.processing")
                        : McI18n.get("chatupgrade.hud.video.downloading"));
                return media;
            }
            if (entry.getState() == VideoEntry.State.FAILED) {
                media.put("videoFailed", true);
                media.put("statusVisible", true);
                media.put("statusBackground", css(tokens.failureBackground(), alpha));
                media.put("statusText", McI18n.get(videoFailureTranslationKey(entry.getFailureKind())));
                media.put("statusTextColor", css(tokens.failureText(), alpha));
                return media;
            }
            media.put("videoLoaded", true);
            McResourceId texture = VideoPlayerService.textureIdAtMillis(url, McUtil.millis());
            media.put("videoFrameTexture", texture);
            media.put("videoFrameLoaded", texture != null && geometry.frame().width() > 0 && geometry.frame().height() > 0);
            boolean playing = VideoPlayerService.isPlaying(url);
            boolean showTitle = !compact || !playing || hovered;
            media.put("videoShowTitle", showTitle);
            media.put("videoTitleVisible", showTitle);
            putBounds(media, "videoTitleScrim", geometry.titleScrim());
            media.put("videoShowOpen", !compact || hovered);
            media.put("videoShowPlay", !compact || !playing || hovered);
            media.put("videoPlayIcon", playing ? "PAUSE" : "PLAY");
            media.put("videoPlayBackground", css(
                    playing ? tokens.controlActiveBackground() : tokens.controlBackground(), alpha));
            media.put("videoShowControls", !compact || hovered);
            putBounds(media, "videoControlsScrim", geometry.controlsScrim());
        }
        return media;
    }

    private static void putBounds(Map<String, Object> media, String prefix, UiBounds bounds) {
        media.put(prefix + "Left", bounds.left());
        media.put(prefix + "Top", bounds.top());
        media.put(prefix + "Width", bounds.width());
        media.put(prefix + "Height", bounds.height());
    }

    private static String failureLabel(RichAttachment attachment) {
        if (attachment == null) {
            return McI18n.get("chatupgrade.inline.state.image_failed");
        }
        return switch (attachment.type()) {
            case IMAGE -> McI18n.get("chatupgrade.inline.state.image_failed");
            case AUDIO -> McI18n.get("chatupgrade.hud.audio.failed");
            case VIDEO -> McI18n.get("chatupgrade.hud.video.failed");
        };
    }

    private static String videoFailureTranslationKey(MediaFailureKind failureKind) {
        return switch (failureKind) {
            case RESPONSE_BODY_TOO_LARGE -> "chatupgrade.hud.video.failed.too_large";
            case INVALID_FILE -> "chatupgrade.hud.video.failed.invalid";
            case EXPIRED_FILE -> "chatupgrade.hud.video.failed.expired";
            case MISSING_FILE -> "chatupgrade.hud.video.failed.missing";
            case UNAVAILABLE_FILE -> "chatupgrade.hud.video.failed.unavailable";
            case NETWORK_ERROR -> "chatupgrade.hud.video.failed.network_error";
            case DECODER_UNAVAILABLE -> "chatupgrade.hud.video.failed.decoder_unavailable";
            case UNSUPPORTED_FORMAT -> "chatupgrade.hud.video.failed.unsupported";
            case UNKNOWN -> "chatupgrade.hud.video.failed";
        };
    }

    private static Map<String, Object> identity(
            RichChatMessageLayout message,
            ChatAppearanceSnapshot appearance,
            RichChatViewportMetrics metrics,
            int offsetY,
            float alpha) {
        if (message.identityBounds() == null || !appearance.showIdentity(message.timeline())) {
            return null;
        }
        UiBounds avatar = message.identityBounds().translateY(offsetY);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("left", avatar.left());
        item.put("top", avatar.top());
        item.put("width", avatar.width());
        item.put("height", avatar.height());
        item.put("background", css(0xFF000000 | message.timeline().avatar().backgroundRgb(), alpha));
        item.put("foreground", css(0xFF000000 | message.timeline().avatar().foregroundRgb(), alpha * metrics.textOpacity()));
        item.put("border", css(appearance.identity().avatarBorder(), alpha));
        item.put("radius", appearance.avatarCornerRadius(Math.min(avatar.width(), avatar.height())));
        item.put("texture", message.timeline().avatar().skinTexture());
        item.put("hasSkin", message.timeline().avatar().skinTexture() != null);
        item.put("glyph", message.timeline().avatar().glyph());
        item.put("hasGlyph", message.timeline().avatar().skinTexture() == null);
        item.put("imageColor", css(0xFFFFFFFF, alpha));
        return item;
    }

    private static Map<String, Object> metadata(
            RichChatMessageLayout message,
            ChatAppearanceSnapshot appearance,
            RichChatViewportMetrics metrics,
            int offsetY,
            float alpha) {
        if (message.metadataBounds() == null) {
            return null;
        }
        String author = ChatMessageMetadata.author(message.timeline());
        String timestamp = ChatMessageMetadata.timestamp(message.timeline());
        if (author.isBlank() && timestamp.isBlank()) {
            return null;
        }
        UiBounds bounds = message.metadataBounds().translateY(offsetY);
        float textAlpha = alpha * metrics.textOpacity();
        int nameRgb = message.timeline().author().team().colorRgb() >= 0
                ? message.timeline().author().team().colorRgb()
                : appearance.identity().fallbackName() & 0x00FFFFFF;
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("left", bounds.left());
        item.put("top", bounds.top());
        item.put("width", bounds.width());
        item.put("height", bounds.height());
        item.put("author", author);
        item.put("timestamp", author.isBlank() ? timestamp : " · " + timestamp);
        item.put("nameColor", css(0xFF000000 | nameRgb, textAlpha));
        item.put("mutedColor", css(0xFF000000 | (appearance.surface().muted() & 0x00FFFFFF), textAlpha));
        return item;
    }

    private static Map<String, Object> scrollbar(UiBindingContext context) {
        ChatScene scene = scene(context);
        RichChatViewportState state = state(context);
        if (scene == null || state == null) {
            return null;
        }
        RichChatLayout layout = scene.timeline();
        RichChatViewportMetrics metrics = scene.viewport();
        if (layout.totalHeight() <= metrics.visibleHeight() || metrics.visibleHeight() <= 0) {
            return null;
        }
        boolean newMessageSinceScroll = Boolean.TRUE.equals(context.variable("newMessageSinceScroll"));
        ChatAppearanceSnapshot.Scrollbar tokens = scene.surface().appearance().scrollbar();
        int maxScroll = Math.max(1, layout.totalHeight() - metrics.visibleHeight());
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("left", metrics.scrollbarX());
        item.put("top", metrics.chatBottom() - metrics.visibleHeight());
        item.put("width", 3);
        item.put("height", metrics.visibleHeight());
        item.put("value", maxScroll - state.visualScrollPx());
        item.put("contentHeight", layout.totalHeight());
        item.put("trackColor", UiColorParser.toCss(tokens.track()));
        item.put("thumbColor", UiColorParser.toCss(newMessageSinceScroll ? tokens.newMessageThumb() : tokens.thumb()));
        item.put("opacity", state.scrollPx() > 0 ? 1.0F : 0.62F);
        return item;
    }

    private static ChatScene scene(UiBindingContext context) {
        return context.variable("scene") instanceof ChatScene scene ? scene : null;
    }

    private static RichChatViewportState state(UiBindingContext context) {
        return context.variable("state") instanceof RichChatViewportState state ? state : null;
    }

    private static float visibleMessageAlpha(
            RichChatMessageLayout message,
            int visibleTop,
            int visibleBottom,
            int ticks,
            boolean foreground) {
        return message.visibleIn(visibleTop, visibleBottom) ? messageAlpha(message, ticks, foreground) : 0.0F;
    }

    private static float messageAlpha(RichChatMessageLayout layout, int ticks, boolean foreground) {
        if (foreground) {
            return 1.0F;
        }
        int tickDelta = ticks - layout.message().addedTime();
        double value = 1.0D - tickDelta / 200.0D;
        value = Math.clamp(value * 10.0D, 0.0D, 1.0D);
        return (float) (value * value);
    }

    private static String css(int color, float opacity) {
        return UiColorParser.toCss(UiPrimitives.withOpacity(color, opacity));
    }

    private static String plainText(McFormattedText text) {
        StringBuilder plain = new StringBuilder();
        text.accept((index, style, codePoint) -> {
            plain.appendCodePoint(codePoint);
            return true;
        });
        return plain.toString();
    }
}
