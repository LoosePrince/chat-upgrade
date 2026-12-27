package com.chat.upgrade.feature.chat.viewport;

import com.chat.upgrade.ui.layout.UiBounds;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.layout.UiLayoutBox;
import com.chat.upgrade.ui.api.UiRuntime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.chat.upgrade.feature.media.model.InlineResourceType;
import com.chat.upgrade.feature.media.model.RichAttachment;
import com.chat.upgrade.feature.chat.InlineEmojiCoordinator;
import com.chat.upgrade.feature.chat.InlineEmojiLayout;
import com.chat.upgrade.feature.chat.InlineEmojiSlot;
import com.chat.upgrade.feature.chat.interaction.ChatHitTarget;
import com.chat.upgrade.feature.chat.state.ChatMessageGroupStore;
import com.chat.upgrade.feature.chat.state.ChatMessageMetadata;
import com.chat.upgrade.feature.chat.state.ChatReplySummary;
import com.chat.upgrade.feature.chat.state.ChatTimelineProjection;
import com.chat.upgrade.feature.chat.state.ChatTimelineProjector;
import com.chat.upgrade.feature.chat.state.RichChatMessage;
import com.chat.upgrade.feature.chat.state.RichChatMessageStatus;
import com.chat.upgrade.feature.chat.state.RichChatStateStore;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceRuntime;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceSnapshot;
import com.chat.upgrade.feature.chat.surface.ChatPresentationMode;

import com.chat.upgrade.api.mc.text.McFormatting;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.text.McText;
import com.chat.upgrade.api.mc.text.McStyle;
import com.chat.upgrade.api.mc.text.McFormattedText;

public final class RichChatLayoutEngine {
    private static final McText DELETED_MARKER = McText.translatable("chatupgrade.message.deleted")
            .withStyle(new McFormatting[] { McFormatting.GRAY, McFormatting.ITALIC });

    private RichChatLayout cachedLayout;
    private long cachedStoreVersion;
    private long cachedInvalidationVersion = -1L;
    private RichChatViewportMetrics cachedMetrics;
    private ChatAppearanceSnapshot cachedAppearance;
    private ChatPresentationMode cachedPresentationMode;
    private Object cachedFontHandle;

    public RichChatLayout layoutFromStore(
            McFont font,
            RichChatViewportMetrics metrics,
            ChatAppearanceSnapshot appearance) {
        return layoutFromStore(font, metrics, appearance, ChatPresentationMode.OPEN_PANEL);
    }

    public RichChatLayout layoutFromStore(
            McFont font,
            RichChatViewportMetrics metrics,
            ChatAppearanceSnapshot appearance,
            ChatPresentationMode presentationMode) {
        ChatAppearanceSnapshot policy = appearance == null
                ? ChatAppearanceRuntime.current()
                : appearance;
        ChatPresentationMode mode = presentationMode == null
                ? ChatPresentationMode.CLOSED_HUD
                : presentationMode;
        long version = combinedStoreVersion();
        long invalidationVersion = RichChatViewport.invalidationVersion();
        Object fontHandle = font == null ? null : font.unwrap();
        if (cachedLayout != null
                && cachedStoreVersion == version
                && cachedInvalidationVersion == invalidationVersion
                && cachedMetrics.equals(metrics)
                && cachedAppearance.equals(policy)
                && cachedPresentationMode == mode
                && cachedFontHandle == fontHandle) {
            return cachedLayout;
        }
        RichChatLayout result = layout(
                font,
                metrics,
                ChatMessageGroupStore.filterNewestFirst(RichChatStateStore.snapshotNewestFirst()),
                version,
                policy,
                mode);
        cachedLayout = result;
        cachedStoreVersion = version;
        cachedInvalidationVersion = invalidationVersion;
        cachedMetrics = metrics;
        cachedAppearance = policy;
        cachedPresentationMode = mode;
        cachedFontHandle = fontHandle;
        return result;
    }

    public RichChatLayout layoutFromStore(McFont font, RichChatViewportMetrics metrics) {
        return layoutFromStore(font, metrics, ChatAppearanceRuntime.current());
    }

    private static long combinedStoreVersion() {
        return (RichChatStateStore.version() << 32) ^ ChatMessageGroupStore.version();
    }

    public RichChatLayout layout(
            McFont font,
            RichChatViewportMetrics metrics,
            List<RichChatMessage> newestFirst,
            long storeVersion,
            ChatAppearanceSnapshot appearance) {
        return layout(font, metrics, newestFirst, storeVersion, appearance, ChatPresentationMode.OPEN_PANEL);
    }

    public RichChatLayout layout(
            McFont font,
            RichChatViewportMetrics metrics,
            List<RichChatMessage> newestFirst,
            long storeVersion,
            ChatAppearanceSnapshot appearance,
            ChatPresentationMode presentationMode) {
        if (font == null) {
            throw new IllegalArgumentException("font must not be null");
        }
        if (metrics == null) {
            throw new IllegalArgumentException("metrics must not be null");
        }
        ChatAppearanceSnapshot policy = appearance == null
                ? ChatAppearanceRuntime.current()
                : appearance;
        ChatPresentationMode mode = presentationMode == null
                ? ChatPresentationMode.CLOSED_HUD
                : presentationMode;
        if (newestFirst == null || newestFirst.isEmpty()) {
            return RichChatLayout.empty(storeVersion, metrics.textWidth());
        }

        List<RichChatMessage> oldestFirst = new ArrayList<>(newestFirst);
        Collections.reverse(oldestFirst);

        List<ChatTimelineProjection> timeline = ChatTimelineProjector.projectOldestFirst(oldestFirst);
        List<RichChatMessageLayout> messageLayouts = new ArrayList<>();
        List<RichChatRenderNode> allNodes = new ArrayList<>();
        List<RichChatHitBox> allHitBoxes = new ArrayList<>();
        int cursorY = 0;
        for (int index = 0; index < timeline.size(); index++) {
            ChatTimelineProjection projection = timeline.get(index);
            RichChatMessageLayout layout = layoutMessage(font, metrics, projection, cursorY, policy, mode);
            cursorY = layout.bounds().bottom();
            if (!layout.nodes().isEmpty()) {
                messageLayouts.add(layout);
                allNodes.addAll(layout.nodes());
                allHitBoxes.addAll(layout.hitBoxes());
            }
            if (index + 1 < timeline.size()) {
                ChatTimelineProjection next = timeline.get(index + 1);
                cursorY += next.groupPosition().startsGroup() ? policy.groupGap() : policy.messageGap();
            } else if (policy.messageBubbles() && projection.groupPosition().endsGroup()) {
                cursorY += policy.groupGap();
            }
        }

        return new RichChatLayout(
                messageLayouts,
                allNodes,
                allHitBoxes,
                cursorY,
                storeVersion,
                metrics.textWidth());
    }

    public RichChatLayout layout(
            McFont font,
            RichChatViewportMetrics metrics,
            List<RichChatMessage> newestFirst,
            long storeVersion) {
        return layout(font, metrics, newestFirst, storeVersion, ChatAppearanceRuntime.current());
    }

    private RichChatMessageLayout layoutMessage(
            McFont font,
            RichChatViewportMetrics metrics,
            ChatTimelineProjection timeline,
            int top,
            ChatAppearanceSnapshot policy,
            ChatPresentationMode presentationMode) {
        RichChatMessage message = timeline.message();
        McText textComponent = textComponent(message);
        boolean hasText = !textComponent.getString().isBlank() || message.attachments().isEmpty();
        boolean playerMessage = timeline.kind().playerAuthored();
        boolean alignRight = playerMessage
                && policy.splitOwnMessages()
                && message.authoredByLocalPlayer();
        boolean showIdentity = policy.showIdentity(timeline);
        boolean showMetadata = playerMessage;
        boolean reserveIdentitySpace = playerMessage && policy.showPlayerAvatars();
        int resolvedAvatarSize = policy.avatarSize(metrics.entryHeight());
        int identityGutter = reserveIdentitySpace
                ? policy.identityGutter(metrics.entryHeight())
                : 0;
        int identityGutterExtra = Math.max(0, identityGutter - resolvedAvatarSize);
        String metadataLabel = showMetadata ? ChatMessageMetadata.label(timeline) : "";
        int metadataLabelWidth = Math.max(1, font.width(metadataLabel));

        Map<String, String> runtime = new LinkedHashMap<>();
        runtime.put("--text-left", metrics.textLeft() + "px");
        runtime.put("--text-width", metrics.textWidth() + "px");
        runtime.put("--avatar-size", resolvedAvatarSize + "px");
        runtime.put("--identity-gutter-extra", identityGutterExtra + "px");
        runtime.put("--content-width-percent", String.valueOf(policy.contentWidthPercent()));
        runtime.put("--bubble-padding", policy.bubblePadding() + "px");
        runtime.put("--entry-height", metrics.entryHeight() + "px");
        runtime.put("--node-gap", policy.nodeGap() + "px");
        runtime.put("--message-top", top + "px");
        runtime.put("--metadata-label-width", metadataLabelWidth + "px");
        runtime.put("--background-inset-left", (metrics.textLeft() - metrics.backgroundLeft()) + "px");
        runtime.put("--background-inset-right", (metrics.backgroundRight() - (metrics.textLeft() + metrics.textWidth())) + "px");

        StringBuilder baseClass = new StringBuilder();
        if (alignRight) {
            baseClass.append("align-right ");
        }
        if (showIdentity) {
            baseClass.append("has-identity ");
        }
        if (showMetadata) {
            baseClass.append("has-metadata ");
        }

        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("messageClass", baseClass + "metadata-own-line");
        variables.put("metadataLabel", metadataLabel);
        variables.put("messageReplyLines", List.of());
        variables.put("messageTextFirstLine", List.of());
        variables.put("messageTextRestLines", List.of());
        variables.put("messageAttachments", List.of());
        Map<String, List<UiLayoutBox>> probe = UiRuntime.layoutBoxes(
                UiDocuments.CHAT_MESSAGE,
                null,
                font,
                0,
                0,
                Set.of("message-content"),
                runtime,
                variables);
        UiLayoutBox contentProbe = firstBox(probe, "message-content");
        float contentWidth = contentProbe == null ? 1.0F : Math.max(1.0F, contentProbe.width());
        boolean metadataOnOwnLine = showMetadata && (policy.doubleLineLayout()
                || message.replyTo() != null
                || !message.attachments().isEmpty()
                || font.width(metadataLabel) + 12 >= contentWidth);

        StringBuilder finalClass = new StringBuilder(baseClass);
        if (showMetadata) {
            finalClass.append(metadataOnOwnLine ? "metadata-own-line " : "metadata-inline ");
        }
        if (message.replyTo() != null) {
            finalClass.append("has-reply ");
        }
        if (hasText) {
            finalClass.append("has-text ");
        }
        if (!message.attachments().isEmpty()) {
            finalClass.append("has-attachments ");
        }
        variables.put("messageClass", finalClass.toString());
        float bodyWidth = contentWidth;
        if (showMetadata && !metadataOnOwnLine) {
            Map<String, List<UiLayoutBox>> bodyProbe = UiRuntime.layoutBoxes(
                    UiDocuments.CHAT_MESSAGE,
                    null,
                    font,
                    0,
                    0,
                    Set.of("message-body"),
                    runtime,
                    variables);
            UiLayoutBox bodyProbeBox = firstBox(bodyProbe, "message-body");
            if (bodyProbeBox != null) {
                bodyWidth = Math.max(1.0F, bodyProbeBox.width());
            }
        }
        int splitWidth = Math.max(1, Math.round(bodyWidth));

        List<LineData> replyLines = new ArrayList<>();
        List<Map<String, Object>> replyLineMaps = new ArrayList<>();
        if (message.replyTo() != null) {
            McText replyComponent = replyComponent(message.replyTo());
            for (McFormattedText line : font.split(replyComponent, splitWidth)) {
                int width = Math.max(1, font.width(line));
                replyLines.add(new LineData(line, replyComponent, width, metrics.entryHeight(), List.of()));
                replyLineMaps.add(lineMap(line, width, metrics.entryHeight()));
            }
        }

        List<LineData> textLines = new ArrayList<>();
        List<Map<String, Object>> textLineMaps = new ArrayList<>();
        if (hasText) {
            List<McFormattedText> lines = font.split(textComponent, splitWidth);
            if (lines.isEmpty()) {
                lines = List.of(McFormattedText.EMPTY);
            }
            ArrayDeque<InlineEmojiSlot> emojiQueue = new ArrayDeque<>(message.inlineEmojiSlots());
            for (McFormattedText line : lines) {
                List<InlineEmojiSlot> lineEmojiSlots = InlineEmojiCoordinator.consumeForLine(line, emojiQueue);
                int width = Math.max(1, font.width(line));
                textLines.add(new LineData(line, textComponent, width, metrics.entryHeight(), lineEmojiSlots));
                textLineMaps.add(lineMap(line, width, metrics.entryHeight()));
            }
        }

        List<AttachmentData> attachments = new ArrayList<>();
        List<Map<String, Object>> attachmentMaps = new ArrayList<>();
        for (RichAttachment attachment : message.attachments()) {
            RichChatMediaBox attachmentLayout = RichChatMediaSizing.measure(
                    Math.max(1, Math.round(contentWidth)),
                    metrics.entryHeight(),
                    attachment);
            attachments.add(new AttachmentData(attachment, attachmentLayout));
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("width", attachmentLayout.width());
            item.put("height", attachmentLayout.height());
            attachmentMaps.add(item);
        }

        variables.put("messageReplyLines", replyLineMaps);
        variables.put("messageTextFirstLine", textLineMaps.isEmpty() ? List.of() : List.of(textLineMaps.get(0)));
        variables.put("messageTextRestLines", textLineMaps.size() > 1 ? textLineMaps.subList(1, textLineMaps.size()) : List.of());
        variables.put("messageAttachments", attachmentMaps);
        Map<String, List<UiLayoutBox>> boxes = UiRuntime.layoutBoxes(
                UiDocuments.CHAT_MESSAGE,
                null,
                font,
                0,
                0,
                Set.of(
                        "message-background",
                        "message-identity",
                        "message-metadata",
                        "message-content",
                        "message-body",
                        "message-reply-line",
                        "message-text-line",
                        "message-attachment"),
                runtime,
                variables);

        List<RichChatRenderNode> nodes = new ArrayList<>();
        List<RichChatHitBox> hitBoxes = new ArrayList<>();
        int order = 0;
        List<UiLayoutBox> replyBoxes = boxes.getOrDefault("message-reply-line", List.of());
        for (int index = 0; index < replyLines.size(); index++) {
            LineData lineData = replyLines.get(index);
            UiBounds lineBounds = boxBounds(replyBoxes, index);
            nodes.add(RichChatRenderNode.reply(
                    message.messageId(),
                    lineBounds,
                    order,
                    lineData.line(),
                    lineData.component()));
            order++;
        }
        List<UiLayoutBox> textBoxes = boxes.getOrDefault("message-text-line", List.of());
        for (int index = 0; index < textLines.size(); index++) {
            LineData lineData = textLines.get(index);
            UiBounds lineBounds = boxBounds(textBoxes, index);
            RichChatRenderNode node;
            if (message.status() == RichChatMessageStatus.DELETED) {
                node = RichChatRenderNode.deleted(
                        message.messageId(),
                        lineBounds,
                        order,
                        lineData.line(),
                        lineData.component());
            } else if (timeline.kind().systemLike()) {
                node = RichChatRenderNode.system(
                        message.messageId(),
                        lineBounds,
                        order,
                        lineData.line(),
                        lineData.component(),
                        lineData.emojiSlots());
            } else {
                node = RichChatRenderNode.text(
                        message.messageId(),
                        lineBounds,
                        order,
                        lineData.line(),
                        lineData.component(),
                        lineData.emojiSlots());
            }
            nodes.add(node);
            hitBoxes.addAll(styledTextHitBoxes(font, message.messageId(), lineBounds, lineData.line()));
            hitBoxes.addAll(emojiHitBoxes(font, metrics, message.messageId(), lineBounds, lineData.line(), lineData.emojiSlots()));
            order++;
        }
        List<UiLayoutBox> attachmentBoxes = boxes.getOrDefault("message-attachment", List.of());
        for (int index = 0; index < attachments.size(); index++) {
            AttachmentData attachmentData = attachments.get(index);
            UiBounds attachmentBounds = boxBounds(attachmentBoxes, index);
            nodes.add(RichChatRenderNode.attachment(
                    attachmentData.layout().kind(),
                    message.messageId(),
                    attachmentBounds,
                    order,
                    attachmentData.attachment()));
            hitBoxes.add(new RichChatHitBox(
                    hitBoxKind(attachmentData.layout().kind()),
                    message.messageId(),
                    attachmentBounds,
                    new ChatHitTarget.Attachment(attachmentData.attachment())));
            order++;
        }

        UiLayoutBox backgroundBox = firstBox(boxes, "message-background");
        UiBounds messageBounds = backgroundBox == null
                ? UiBounds.ofSize(metrics.backgroundLeft(), top, metrics.backgroundRight() - metrics.backgroundLeft(), 1)
                : backgroundBox.toBounds();
        UiLayoutBox identityBox = firstBox(boxes, "message-identity");
        UiBounds identityBounds = showIdentity && identityBox != null ? identityBox.toBounds() : null;
        UiLayoutBox metadataBox = firstBox(boxes, "message-metadata");
        UiBounds metadataBounds = showMetadata && metadataBox != null ? metadataBox.toBounds() : null;
        UiLayoutBox contentBox = firstBox(boxes, "message-content");
        int contentLeft = contentBox == null ? metrics.textLeft() : Math.round(contentBox.x());
        int contentRight = contentBox == null ? metrics.textLeft() + metrics.textWidth() : Math.round(contentBox.right());
        int visualLeft = metadataBounds == null ? contentLeft : metadataBounds.left();
        int visualRight = metadataBounds == null ? contentLeft + 1 : metadataBounds.right();
        for (RichChatRenderNode node : nodes) {
            visualLeft = Math.min(visualLeft, node.bounds().left());
            visualRight = Math.max(visualRight, node.bounds().right());
        }
        int bubblePadding = policy.bubblePadding();
        int primaryLaneLeft = contentLeft - bubblePadding;
        int primaryLaneRight = contentRight + bubblePadding;
        int visualBottom = messageBounds.bottom();
        int paddedVisualLeft = Math.max(primaryLaneLeft, visualLeft - bubblePadding);
        int paddedVisualRight = Math.min(
                primaryLaneRight,
                Math.max(paddedVisualLeft + 1, visualRight + bubblePadding));
        UiBounds visualBounds = new UiBounds(
                paddedVisualLeft,
                top,
                paddedVisualRight,
                Math.max(top + 1, visualBottom));

        int alignmentShift = alignRight
                ? 0
                : nonPlayerAlignmentShift(timeline, policy, metrics, visualBounds, presentationMode);
        if (alignmentShift != 0) {
            visualBounds = visualBounds.translate(alignmentShift, 0);
            identityBounds = translate(identityBounds, alignmentShift, 0);
            metadataBounds = translate(metadataBounds, alignmentShift, 0);
            nodes = translateNodes(nodes, alignmentShift, 0);
            hitBoxes = translateHitBoxes(hitBoxes, alignmentShift, 0);
        }
        return new RichChatMessageLayout(
                message,
                timeline,
                messageBounds,
                visualBounds,
                identityBounds,
                metadataBounds,
                nodes,
                hitBoxes);
    }

    private static UiLayoutBox firstBox(Map<String, List<UiLayoutBox>> boxes, String id) {
        List<UiLayoutBox> list = boxes.get(id);
        return list == null || list.isEmpty() ? null : list.get(0);
    }

    private static UiBounds boxBounds(List<UiLayoutBox> boxes, int index) {
        if (boxes == null || index < 0 || index >= boxes.size()) {
            return UiBounds.ofSize(0, 0, 0, 0);
        }
        return boxes.get(index).toBounds();
    }

    private static Map<String, Object> lineMap(McFormattedText line, int width, int height) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("text", line);
        item.put("width", width);
        item.put("height", height);
        return item;
    }

    private record LineData(
            McFormattedText line,
            McText component,
            int width,
            int height,
            List<InlineEmojiSlot> emojiSlots) {
    }

    private record AttachmentData(RichAttachment attachment, RichChatMediaBox layout) {
    }

    private static int nonPlayerAlignmentShift(
            ChatTimelineProjection timeline,
            ChatAppearanceSnapshot policy,
            RichChatViewportMetrics metrics,
            UiBounds visualBounds,
            ChatPresentationMode presentationMode) {
        if (timeline.kind().playerAuthored() || presentationMode == ChatPresentationMode.CLOSED_HUD) {
            return 0;
        }
        int contentLeft = metrics.textLeft();
        int contentRight = metrics.textLeft() + metrics.textWidth();
        int targetLeft = switch (policy.nonPlayerAlignment()) {
            case LEFT -> visualBounds.left();
            case CENTER -> contentLeft + Math.max(0, (metrics.textWidth() - visualBounds.width()) / 2);
            case RIGHT -> contentRight - visualBounds.width();
        };
        return targetLeft - visualBounds.left();
    }

    private static UiBounds translate(UiBounds bounds, int deltaX, int deltaY) {
        return bounds == null ? null : bounds.translate(deltaX, deltaY);
    }

    private static List<RichChatRenderNode> translateNodes(
            List<RichChatRenderNode> nodes,
            int deltaX,
            int deltaY) {
        return nodes.stream()
                .map(node -> new RichChatRenderNode(
                        node.kind(),
                        node.messageId(),
                        node.bounds().translate(deltaX, deltaY),
                        node.order(),
                        node.text(),
                        node.component(),
                        node.attachment(),
                        node.inlineEmojiSlots()))
                .toList();
    }

    private static List<RichChatHitBox> translateHitBoxes(
            List<RichChatHitBox> hitBoxes,
            int deltaX,
            int deltaY) {
        return hitBoxes.stream()
                .map(hitBox -> new RichChatHitBox(
                        hitBox.kind(),
                        hitBox.messageId(),
                        hitBox.bounds().translate(deltaX, deltaY),
                        hitBox.target()))
                .toList();
    }

    private static List<RichChatHitBox> styledTextHitBoxes(
            McFont font,
            String messageId,
            UiBounds lineBounds,
            McFormattedText line) {
        List<StyledTextRun> runs = styledTextRuns(line);
        if (runs.isEmpty()) {
            return List.of();
        }
        List<RichChatHitBox> hitBoxes = new ArrayList<>();
        for (StyledTextRun run : runs) {
            int startX = lineBounds.left() + InlineEmojiLayout.prefixWidth(font, line, run.startIndex());
            int endX = lineBounds.left() + InlineEmojiLayout.prefixWidth(font, line, run.endIndex());
            int width = Math.max(0, endX - startX);
            if (width > 0 && hasInteractiveStyle(run.style())) {
                hitBoxes.add(new RichChatHitBox(
                        RichChatHitBoxKind.TEXT,
                        messageId,
                        UiBounds.ofSize(startX, lineBounds.top(), width, lineBounds.height()),
                        new ChatHitTarget.StyledText(run.style())));
            }
        }
        return hitBoxes;
    }

    private static List<StyledTextRun> styledTextRuns(McFormattedText line) {
        if (line == null) {
            return List.of();
        }
        List<StyledTextRun> runs = new ArrayList<>();
        McStyle[] currentStyle = new McStyle[1];
        int[] currentStartIndex = new int[] { 0 };
        int[] logicalIndex = new int[] { 0 };
        line.accept((index, style, codePoint) -> {
            McStyle safeStyle = style == null ? McStyle.EMPTY : style;
            if (currentStyle[0] != null && !currentStyle[0].equals(safeStyle)) {
                runs.add(new StyledTextRun(
                        currentStyle[0],
                        currentStartIndex[0],
                        logicalIndex[0]));
                currentStartIndex[0] = logicalIndex[0];
            }
            currentStyle[0] = safeStyle;
            logicalIndex[0] += Character.charCount(codePoint);
            return true;
        });
        if (currentStyle[0] != null && logicalIndex[0] > currentStartIndex[0]) {
            runs.add(new StyledTextRun(
                    currentStyle[0],
                    currentStartIndex[0],
                    logicalIndex[0]));
        }
        return runs;
    }

    private static boolean hasInteractiveStyle(McStyle style) {
        return style != null && (style.getClickEvent() != null || style.getHoverEvent() != null);
    }

    private record StyledTextRun(McStyle style, int startIndex, int endIndex) {
    }

    private static List<RichChatHitBox> emojiHitBoxes(
            McFont font,
            RichChatViewportMetrics metrics,
            String messageId,
            UiBounds lineBounds,
            McFormattedText line,
            List<InlineEmojiSlot> slots) {
        if (slots == null || slots.isEmpty()) {
            return List.of();
        }
        int textY = lineBounds.bottom() - metrics.entryBottomToMessageY();
        List<RichChatHitBox> hitBoxes = new ArrayList<>();
        for (InlineEmojiSlot slot : slots) {
            InlineEmojiLayout.Placement placement = InlineEmojiLayout.place(
                    font,
                    line,
                    slot.charIndex(),
                    lineBounds.left(),
                    textY);
            RichAttachment attachment = RichAttachment.structured(
                    InlineResourceType.IMAGE,
                    slot.token(),
                    slot.iconUrl(),
                    null,
                    null);
            hitBoxes.add(new RichChatHitBox(
                    RichChatHitBoxKind.IMAGE,
                    messageId,
                    UiBounds.ofSize(
                            placement.x(),
                            placement.y(),
                            placement.size(),
                            placement.size()),
                    new ChatHitTarget.Emoji(attachment)));
        }
        return hitBoxes;
    }

    private static McText replyComponent(ChatReplySummary reply) {
        String author = reply.author().visibleName();
        String excerpt = reply.excerpt().isBlank()
                ? McText.translatable("chatupgrade.reply.target_unavailable").getString()
                : reply.excerpt();
        String separator = author.isBlank() ? "" : author + ": ";
        return McText.literal("↩ " + separator + excerpt)
                .withStyle(new McFormatting[] { McFormatting.GRAY, McFormatting.ITALIC });
    }

    private static McText textComponent(RichChatMessage message) {
        if (message.status() == RichChatMessageStatus.DELETED) {
            return DELETED_MARKER;
        }
        return message.component();
    }

    private static RichChatHitBoxKind hitBoxKind(RichChatRenderNodeKind kind) {
        return switch (kind) {
            case IMAGE -> RichChatHitBoxKind.IMAGE;
            case AUDIO -> RichChatHitBoxKind.AUDIO;
            case VIDEO -> RichChatHitBoxKind.VIDEO;
            case ATTACHMENT_FAILED -> RichChatHitBoxKind.RETRY;
            case ATTACHMENT_PENDING, DELETED, REPLY, TEXT, SYSTEM -> RichChatHitBoxKind.ATTACHMENT;
        };
    }
}