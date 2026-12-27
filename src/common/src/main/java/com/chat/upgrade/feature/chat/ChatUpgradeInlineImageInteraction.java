package com.chat.upgrade.feature.chat;

import com.chat.upgrade.api.mc.text.McFormattedText;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;

import com.chat.upgrade.bootstrap.ChatClientConfigRuntime;
import com.chat.upgrade.bootstrap.ChatUpgradeFormatters;
import com.chat.upgrade.mixin.client.ChatUpgradeClickableTextOnlyGraphicsAccessor;
import com.chat.upgrade.mixin.client.ChatUpgradeDrawingBackgroundAccessor;
import com.chat.upgrade.mixin.client.ChatUpgradeDrawingFocusedAccessor;
import com.chat.upgrade.mixin.access.ImageAttachable;
import com.chat.upgrade.feature.media.audio.AudioEntry;
import com.chat.upgrade.feature.media.audio.AudioLoader;
import com.chat.upgrade.feature.media.audio.AudioPlayerService;
import com.chat.upgrade.feature.media.image.ImageEntry;
import com.chat.upgrade.feature.media.image.ImageLoader;
import com.chat.upgrade.feature.media.model.InlineResourceType;
import com.chat.upgrade.feature.media.model.RichAttachment;
import com.chat.upgrade.feature.media.video.VideoEntry;
import com.chat.upgrade.feature.media.video.VideoLoader;
import com.chat.upgrade.feature.media.video.VideoPlayerService;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRuntime;
import com.chat.upgrade.feature.chat.viewport.RichChatMediaBox;
import com.chat.upgrade.feature.chat.viewport.RichChatMediaLayout;
import com.chat.upgrade.feature.chat.viewport.RichChatMediaSizing;

import com.chat.upgrade.api.mc.text.McClickEvent;
import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.render.McColor;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.render.McGeometry;
import com.chat.upgrade.api.mc.render.McGraphics;
import com.chat.upgrade.api.mc.client.McI18n;
import com.chat.upgrade.api.mc.render.McPipelines;
import com.chat.upgrade.api.mc.client.McResourceId;
import com.chat.upgrade.api.mc.text.McStyle;
import com.chat.upgrade.api.mc.text.McText;
import com.chat.upgrade.api.mc.util.McUtil;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;

/**
 * Registers screen-space hit parallelograms for inline chat images (same pose
 * stack as
 * {@link ChatComponent} text) and resolves click / hover.
 */
public final class ChatUpgradeInlineImageInteraction {
    private static final List<Plane> PLANES = new ArrayList<>();
    private static final int EMOJI_HOVER_LINES = 6;
    private static final int EMOJI_HOVER_OFFSET_X = 10;
    private static final int EMOJI_HOVER_OFFSET_Y = -8;

    private ChatUpgradeInlineImageInteraction() {
    }

    public static void clearForExtractPass() {
        PLANES.clear();
    }

    public static void afterChatLinePaint(
            ChatComponent.ChatGraphicsAccess graphics,
            GuiMessage.Line line,
            int textTop,
            float textOpacity,
            int lineHeight) {
        if (!(((Object) line) instanceof ImageAttachable attachable)) {
            return;
        }
        tryEmojiInteractionAndHover(graphics, line, attachable, textTop, textOpacity, lineHeight);
        RichAttachment attachment = attachable.chatupgrade$getAttachment();
        String url = attachment == null ? attachable.chatupgrade$getImageUrl() : attachment.urlOrNull();
        if (!attachable.chatupgrade$isImagePhantomTop() || url == null) {
            return;
        }
        InlineResourceType resourceType = attachment == null ? attachable.chatupgrade$getResourceType() : attachment.type();
        String resourceName = attachment == null ? attachable.chatupgrade$getResourceName() : attachment.displayName();
        int drawW;
        int drawH;
        int rawW = 0;
        int rawH = 0;
        if (resourceType == InlineResourceType.AUDIO) {
            AudioEntry entry = AudioLoader.getIfPresent(url);
            if (entry == null || entry.getState() == AudioEntry.State.FAILED) {
                return;
            }
            RichAttachment mediaAttachment = attachment == null
                    ? RichAttachment.bracketProtocol(url, resourceName, resourceType)
                    : attachment;
            RichChatMediaBox box = RichChatMediaSizing.measure(Integer.MAX_VALUE, lineHeight, mediaAttachment);
            drawW = box.width();
            drawH = box.height();
            tryAudioTooltipOnFocused(graphics, textTop, drawW, drawH, url, parentFrom(line), entry, textOpacity);
        } else if (resourceType == InlineResourceType.VIDEO) {
            VideoEntry entry = VideoLoader.getIfPresent(url);
            if (entry == null || entry.getState() == VideoEntry.State.FAILED) {
                return;
            }
            RichAttachment mediaAttachment = attachment == null
                    ? RichAttachment.bracketProtocol(url, resourceName, resourceType)
                    : attachment;
            RichChatMediaBox box = RichChatMediaSizing.measure(Integer.MAX_VALUE, lineHeight, mediaAttachment);
            drawW = box.width();
            drawH = box.height();
            rawW = entry.getRawWidth();
            rawH = entry.getRawHeight();
            tryVideoTooltipOnFocused(graphics, textTop, drawW, drawH, url, parentFrom(line), entry, textOpacity);
        } else {
            ImageEntry entry = ImageLoader.getIfPresent(url);
            if (entry == null || entry.getState() == ImageEntry.State.FAILED) {
                return;
            }
            switch (entry.getState()) {
                case LOADING -> {
                    drawW = ImageLoader.PREVIEW_HEIGHT;
                    drawH = ImageLoader.PREVIEW_HEIGHT;
                }
                case LOADED -> {
                    drawW = entry.getWidth();
                    drawH = entry.getHeight();
                    rawW = entry.getRawPixelWidth();
                    rawH = entry.getRawPixelHeight();
                    if (drawH > ImageLoader.PREVIEW_HEIGHT) {
                        drawH = ImageLoader.PREVIEW_HEIGHT;
                    }
                }
                default -> {
                    return;
                }
            }
            tryTooltipOnFocused(graphics, textTop, drawW, drawH, url, parentFrom(line), entry, textOpacity);
        }

        if (drawW <= 0 || drawH <= 0) {
            return;
        }

        Matrix3x2fc pose = poseFromGraphics(graphics);
        if (pose == null) {
            return;
        }

        GuiMessage parent = line.parent();
        int localLeft = 0;
        int localTop = textTop;
        int localRight = localLeft + drawW;
        int localBottom = localTop + drawH;

        PLANES.add(new Plane(
                pose,
                localLeft,
                localTop,
                localRight,
                localBottom,
                url,
                resourceName,
                parent,
                resourceType,
                rawW,
                rawH));
    }

    private static void tryEmojiInteractionAndHover(
            ChatComponent.ChatGraphicsAccess graphics,
            GuiMessage.Line line,
            ImageAttachable attachable,
            int textTop,
            float textOpacity,
            int lineHeight) {
        List<InlineEmojiSlot> slots = attachable.chatupgrade$getInlineEmojiSlots();
        if (slots == null || slots.isEmpty()) {
            return;
        }
        Matrix3x2fc pose = poseFromGraphics(graphics);
        if (pose == null) {
            return;
        }
        McFont font = McClient.getInstance().font();
        for (InlineEmojiSlot slot : slots) {
            InlineEmojiLayout.Placement placement = InlineEmojiLayout.place(
                    font,
                    com.chat.upgrade.api.mc.text.McFormattedText.of(line.content()),
                    slot.charIndex(),
                    0,
                    textTop);
            int x = placement.x();
            int y = placement.y();
            int size = placement.size();
            PLANES.add(new Plane(
                    pose,
                    x,
                    y,
                    x + size,
                    y + size,
                    slot.iconUrl(),
                    slot.token(),
                    line.parent(),
                    InlineResourceType.IMAGE,
                    0,
                    0));
            tryEmojiHoverPreviewOnFocused(graphics, x, y, size, slot, textOpacity, lineHeight);
        }
    }

    private static void tryEmojiHoverPreviewOnFocused(
            ChatComponent.ChatGraphicsAccess graphics,
            int emojiX,
            int emojiY,
            int emojiSize,
            InlineEmojiSlot slot,
            float textOpacity,
            int lineHeight) {
        if (!(graphics instanceof ChatUpgradeDrawingFocusedAccessor acc)) {
            return;
        }
        if (textOpacity <= 1.0e-5F) {
            return;
        }
        Vector2f local = acc.chatupgrade$localMousePos();
        if (!McGeometry.pointInRect(local.x, local.y, emojiX, emojiY, emojiX + emojiSize, emojiY + emojiSize)) {
            return;
        }
        McGraphics gfx = McGraphics.of(acc.chatupgrade$graphics());
        McFont font = McFont.of(acc.chatupgrade$font());
        ImageEntry entry = ImageLoader.getOrLoad(slot.iconUrl());
        int previewSize = Math.max(1, lineHeight * EMOJI_HOVER_LINES);
        int x = localMouseToLocalX(acc, acc.chatupgrade$globalMouseX()) + EMOJI_HOVER_OFFSET_X;
        int y = localMouseToLocalY(acc, acc.chatupgrade$globalMouseY()) + EMOJI_HOVER_OFFSET_Y - previewSize;
        int x1 = x + previewSize;
        int y1 = y + previewSize;
        ChatUpgradeChatRenderState.withClipSuspended(gfx, () -> UiRuntime.renderSurface(
                UiDocuments.CHAT_INLINE_IMAGE_PREVIEW,
                gfx,
                font,
                Map.of(
                        "entry", entry,
                        "bounds", UiBounds.ofSize(x, y, previewSize, previewSize),
                        "opacity", textOpacity)));
    }

    private static int localMouseToLocalX(ChatUpgradeDrawingFocusedAccessor acc, int globalMouseX) {
        Vector2f local = acc.chatupgrade$localMousePos();
        return Math.round(local.x - acc.chatupgrade$globalMouseX() + globalMouseX);
    }

    private static int localMouseToLocalY(ChatUpgradeDrawingFocusedAccessor acc, int globalMouseY) {
        Vector2f local = acc.chatupgrade$localMousePos();
        return Math.round(local.y - acc.chatupgrade$globalMouseY() + globalMouseY);
    }

    private static GuiMessage parentFrom(GuiMessage.Line line) {
        return line.parent();
    }

    private static void tryTooltipOnFocused(
            ChatComponent.ChatGraphicsAccess graphics,
            int textTop,
            int drawW,
            int drawH,
            String url,
            GuiMessage parent,
            ImageEntry entry,
            float textOpacity) {
        if (!(graphics instanceof ChatUpgradeDrawingFocusedAccessor acc)) {
            return;
        }
        if (textOpacity <= 1.0e-5F) {
            return;
        }
        Vector2f local = acc.chatupgrade$localMousePos();
        float lx = local.x;
        float ly = local.y;
        if (!McGeometry.pointInRect(lx, ly, 0, textTop, drawW, textTop + drawH)) {
            return;
        }
        McFont font = McFont.of(acc.chatupgrade$font());
        McGraphics gfx = McGraphics.of(acc.chatupgrade$graphics());
        String state = switch (entry.getState()) {
            case LOADING -> McI18n.get("chatupgrade.inline.state.image_loading");
            case LOADED -> McI18n.get("chatupgrade.inline.state.image_loaded");
            case FAILED -> McI18n.get("chatupgrade.inline.state.image_failed");
        };
        McText tip = McText.literal(McI18n.get("chatupgrade.inline.tip.preview_area", state));
        UiRuntime.renderSurface(
                UiDocuments.CHAT_TOOLTIP,
                gfx,
                font,
                Map.of("text", tip, "x", acc.chatupgrade$globalMouseX(), "y", acc.chatupgrade$globalMouseY()));
    }

    public static @Nullable McStyle styleForScreenClick(int screenX, int screenY) {
        if (!ChatUpgradeChatRenderState.isInClipBounds(screenX, screenY)) {
            return null;
        }
        for (int i = PLANES.size() - 1; i >= 0; i--) {
            Plane p = PLANES.get(i);
            if (!containsScreenPoint(p, screenX, screenY)) {
                continue;
            }
            Matrix3x2f inv = new Matrix3x2f(p.pose);
            inv.invert();
            Vector2f local = inv.transformPosition(new Vector2f(screenX, screenY));
            if (p.resourceType == InlineResourceType.AUDIO) {
                McStyle actionStyle = styleForAudioClick(p, local.x, local.y);
                if (actionStyle != null) {
                    return actionStyle;
                }
                continue;
            }
            if (p.resourceType == InlineResourceType.VIDEO) {
                McStyle actionStyle = styleForVideoClick(p, local.x, local.y);
                if (actionStyle != null) {
                    return actionStyle;
                }
                continue;
            }
            if (p.resourceType == InlineResourceType.IMAGE) {
                String name = p.resourceName == null ? "" : p.resourceName;
                return McStyle.EMPTY.withClickEvent(ImagePreviewClickEvent.forUrlAndName(p.url, name));
            }
            continue;
        }
        return null;
    }

    private static @Nullable McStyle styleForAudioClick(Plane p, float localX, float localY) {
        AudioAction action = resolveAudioAction(localX, localY, p.localLeft, p.localTop, p.localRight);
        return switch (action.kind()) {
            case TOGGLE -> McStyle.EMPTY.withClickEvent(AudioControlClickEvent.forToggle(p.url));
            case TOGGLE_LOOP -> McStyle.EMPTY.withClickEvent(AudioControlClickEvent.forToggleLoop(p.url));
            case OPEN_URL -> {
                try {
                    yield McStyle.EMPTY.withClickEvent(McClickEvent.openUrl(p.url));
                } catch (Exception e) {
                    yield null;
                }
            }
            case TOGGLE_FLOATING -> McStyle.EMPTY.withClickEvent(AudioFloatingWindowClickEvent.forToggle(p.url, p.resourceName));
            case TOGGLE_OPTIONS -> {
                UiBounds bounds = new UiBounds(p.localLeft, p.localTop, p.localRight, p.localBottom);
                UiBounds menu = RichChatMediaLayout.audio(bounds, true).popout();
                Vector2f anchor = p.pose.transformPosition(new Vector2f(menu.right(), menu.bottom()));
                yield McStyle.EMPTY.withClickEvent(AudioOptionsClickEvent.forToggle(
                        p.url,
                        p.resourceName,
                        Math.round(anchor.x),
                        Math.round(anchor.y)));
            }
            case SEEK -> McStyle.EMPTY.withClickEvent(AudioControlClickEvent.forSeek(p.url, action.ratio()));
            case NONE -> null;
        };
    }

    private static @Nullable McStyle styleForVideoClick(Plane p, float localX, float localY) {
        VideoAction action = resolveVideoAction(p, localX, localY);
        return switch (action.kind()) {
            case TOGGLE -> McStyle.EMPTY.withClickEvent(VideoControlClickEvent.forToggle(p.url));
            case SEEK -> McStyle.EMPTY.withClickEvent(VideoControlClickEvent.forSeek(p.url, action.ratio()));
            case OPEN_PREVIEW -> {
                String name = p.resourceName == null ? "" : p.resourceName;
                yield McStyle.EMPTY.withClickEvent(VideoPreviewClickEvent.forUrlAndName(p.url, name));
            }
            case NONE -> null;
        };
    }

    private static void tryAudioTooltipOnFocused(
            ChatComponent.ChatGraphicsAccess graphics,
            int textTop,
            int drawW,
            int drawH,
            String url,
            GuiMessage parent,
            AudioEntry entry,
            float textOpacity) {
        if (!(graphics instanceof ChatUpgradeDrawingFocusedAccessor acc)) {
            return;
        }
        if (textOpacity <= 1.0e-5F) {
            return;
        }
        Vector2f local = acc.chatupgrade$localMousePos();
        if (!McGeometry.pointInRect(local.x, local.y, 0, textTop, drawW, textTop + drawH)) {
            return;
        }
        McFont font = McFont.of(acc.chatupgrade$font());
        McGraphics gfx = McGraphics.of(acc.chatupgrade$graphics());
        String tipText = describeAudioHoverAction(local.x, local.y, textTop, drawW, url, entry);
        McText tip = McText.literal(tipText);
        UiRuntime.renderSurface(
                UiDocuments.CHAT_TOOLTIP,
                gfx,
                font,
                Map.of("text", tip, "x", acc.chatupgrade$globalMouseX(), "y", acc.chatupgrade$globalMouseY()));
    }

    private static void tryVideoTooltipOnFocused(
            ChatComponent.ChatGraphicsAccess graphics,
            int textTop,
            int drawW,
            int drawH,
            String url,
            GuiMessage parent,
            VideoEntry entry,
            float textOpacity) {
        if (!(graphics instanceof ChatUpgradeDrawingFocusedAccessor acc)) {
            return;
        }
        if (textOpacity <= 1.0e-5F) {
            return;
        }
        Vector2f local = acc.chatupgrade$localMousePos();
        if (!McGeometry.pointInRect(local.x, local.y, 0, textTop, drawW, textTop + drawH)) {
            return;
        }
        McFont font = McFont.of(acc.chatupgrade$font());
        McGraphics gfx = McGraphics.of(acc.chatupgrade$graphics());
        String tipText = describeVideoHoverAction(local.x, local.y, textTop, drawW, drawH, url, entry);
        McText tip = McText.literal(tipText);
        UiRuntime.renderSurface(
                UiDocuments.CHAT_TOOLTIP,
                gfx,
                font,
                Map.of("text", tip, "x", acc.chatupgrade$globalMouseX(), "y", acc.chatupgrade$globalMouseY()));
    }

    private static String describeAudioHoverAction(float localX, float localY, int textTop, int drawW, String url,
            AudioEntry entry) {
        AudioAction action = resolveAudioAction(localX, localY, 0, textTop, drawW);
        long total = AudioPlayerService.durationMs(url);
        if (total <= 0L) {
            total = entry.getDurationMs();
        }
        long pos = AudioPlayerService.positionMs(url);
        return switch (action.kind()) {
            case TOGGLE -> AudioPlayerService.isPlaying(url)
                    ? McI18n.get("chatupgrade.inline.audio.button.pause")
                    : McI18n.get("chatupgrade.inline.audio.button.play");
            case TOGGLE_LOOP -> AudioPlayerService.isLoopEnabled(url)
                    ? McI18n.get("chatupgrade.inline.audio.button.loop_off")
                    : McI18n.get("chatupgrade.inline.audio.button.loop_on");
            case OPEN_URL -> McI18n.get("chatupgrade.inline.audio.button.open_url");
            case TOGGLE_FLOATING -> McI18n.get("chatupgrade.inline.audio.button.floating");
            case TOGGLE_OPTIONS -> McI18n.get("chatupgrade.inline.audio.button.options");
            case SEEK -> McI18n.get("chatupgrade.inline.audio.seek_to",
                    ChatUpgradeFormatters.formatMs((long) (action.ratio() * Math.max(0L, total))));
            case NONE ->
                McI18n.get("chatupgrade.inline.audio.current",
                        ChatUpgradeFormatters.formatMs(pos),
                        ChatUpgradeFormatters.formatMs(total));
        };
    }

    private static String describeVideoHoverAction(
            float localX,
            float localY,
            int textTop,
            int drawW,
            int drawH,
            String url,
            VideoEntry entry) {
        long total = VideoPlayerService.durationMs(url);
        if (total <= 0L) {
            total = entry.getDurationMs();
        }
        long pos = VideoPlayerService.positionMs(url);
        Plane pseudo = new Plane(
                new Matrix3x2f(),
                0,
                textTop,
                drawW,
                textTop + drawH,
                url,
                "",
                null,
                InlineResourceType.VIDEO,
                entry.getRawWidth(),
                entry.getRawHeight());
        VideoAction action = resolveVideoAction(pseudo, localX, localY);
        return switch (action.kind()) {
            case TOGGLE -> VideoPlayerService.isPlaying(url)
                    ? McI18n.get("chatupgrade.inline.video.button.pause")
                    : McI18n.get("chatupgrade.inline.video.button.play");
            case SEEK -> McI18n.get("chatupgrade.inline.video.seek_to",
                    ChatUpgradeFormatters.formatMs((long) (action.ratio() * Math.max(0L, total))));
            case OPEN_PREVIEW -> McI18n.get("chatupgrade.inline.video.open_preview");
            case NONE -> McI18n.get("chatupgrade.inline.video.current",
                    ChatUpgradeFormatters.formatMs(pos),
                    ChatUpgradeFormatters.formatMs(total));
        };
    }

    private static AudioAction resolveAudioAction(float localX, float localY, int x0, int y0, int x1) {
        UiBounds bounds = new UiBounds(
                x0,
                y0,
                x1,
                y0 + RichChatMediaLayout.audioHeight(
                        ChatClientConfigRuntime.uiPreferences().compactMediaCards()));
        if (ChatClientConfigRuntime.uiPreferences().compactMediaCards()) {
            RichChatMediaLayout.AudioGeometry geometry = RichChatMediaLayout.audio(bounds, true);
            if (contains(geometry.play(), localX, localY)) {
                return new AudioAction(AudioActionKind.TOGGLE, 0.0);
            }
            if (contains(geometry.popout(), localX, localY)) {
                return new AudioAction(AudioActionKind.TOGGLE_OPTIONS, 0.0);
            }
            if (contains(geometry.progress(), localX, localY)) {
                double ratio = Math.clamp(
                        (localX - geometry.progress().left()) / Math.max(1.0, geometry.progress().width()),
                        0.0,
                        1.0);
                return new AudioAction(AudioActionKind.SEEK, ratio);
            }
            return new AudioAction(AudioActionKind.NONE, 0.0);
        }
        RichChatMediaLayout.AudioGeometry geometry = RichChatMediaLayout.audio(bounds, false);
        if (contains(geometry.play(), localX, localY)) {
            return new AudioAction(AudioActionKind.TOGGLE, 0.0);
        }
        if (contains(geometry.loop(), localX, localY)) {
            return new AudioAction(AudioActionKind.TOGGLE_LOOP, 0.0);
        }
        if (contains(geometry.open(), localX, localY)) {
            return new AudioAction(AudioActionKind.OPEN_URL, 0.0);
        }
        if (contains(geometry.popout(), localX, localY)) {
            return new AudioAction(AudioActionKind.TOGGLE_FLOATING, 0.0);
        }
        if (contains(geometry.progress(), localX, localY)) {
            double ratio = Math.clamp(
                    (localX - geometry.progress().left()) / Math.max(1.0, geometry.progress().width()),
                    0.0,
                    1.0);
            return new AudioAction(AudioActionKind.SEEK, ratio);
        }
        return new AudioAction(AudioActionKind.NONE, 0.0);
    }

    private static VideoAction resolveVideoAction(Plane p, float localX, float localY) {
        UiBounds bounds = new UiBounds(p.localLeft, p.localTop, p.localRight, p.localBottom);
        VideoEntry entry = VideoLoader.getIfPresent(p.url);
        long pos = Math.max(0L, VideoPlayerService.positionMs(p.url));
        long total = VideoPlayerService.durationMs(p.url);
        if (total <= 0L && entry != null) {
            total = entry.getDurationMs();
        }
        boolean compact = ChatClientConfigRuntime.uiPreferences().compactMediaCards();
        RichChatMediaLayout.VideoGeometry geometry = RichChatMediaLayout.video(
                bounds,
                McClient.getInstance().font(),
                pos,
                Math.max(0L, total),
                p.mediaRawWidth,
                p.mediaRawHeight,
                compact);
        if (compact) {
            if (contains(geometry.progress(), localX, localY)) {
                double ratio = Math.clamp(
                        (localX - geometry.progress().left()) / Math.max(1.0, geometry.progress().width()),
                        0.0,
                        1.0);
                return new VideoAction(VideoActionKind.SEEK, ratio);
            }
            if (contains(geometry.open(), localX, localY)) {
                return new VideoAction(VideoActionKind.OPEN_PREVIEW, 0.0);
            }
            return contains(geometry.play(), localX, localY)
                    ? new VideoAction(VideoActionKind.TOGGLE, 0.0)
                    : new VideoAction(VideoActionKind.NONE, 0.0);
        }
        if (contains(geometry.play(), localX, localY)) {
            return new VideoAction(VideoActionKind.TOGGLE, 0.0);
        }
        if (contains(geometry.progress(), localX, localY)) {
            double ratio = Math.clamp(
                    (localX - geometry.progress().left()) / Math.max(1.0, geometry.progress().width()),
                    0.0,
                    1.0);
            return new VideoAction(VideoActionKind.SEEK, ratio);
        }
        if (contains(geometry.open(), localX, localY) || contains(geometry.frame(), localX, localY)) {
            return new VideoAction(VideoActionKind.OPEN_PREVIEW, 0.0);
        }
        return new VideoAction(VideoActionKind.NONE, 0.0);
    }

    private static boolean contains(UiBounds bounds, float x, float y) {
        return bounds != null
                && x >= bounds.left()
                && x < bounds.right()
                && y >= bounds.top()
                && y < bounds.bottom();
    }

    private enum AudioActionKind {
        TOGGLE, TOGGLE_LOOP, OPEN_URL, TOGGLE_FLOATING, TOGGLE_OPTIONS, SEEK, NONE
    }

    private record AudioAction(AudioActionKind kind, double ratio) {
    }

    private enum VideoActionKind {
        TOGGLE, SEEK, OPEN_PREVIEW, NONE
    }

    private record VideoAction(VideoActionKind kind, double ratio) {
    }

    private static boolean containsScreenPoint(Plane p, int screenX, int screenY) {
        Matrix3x2f inv = new Matrix3x2f(p.pose);
        inv.invert();
        Vector2f local = inv.transformPosition(new Vector2f(screenX, screenY));
        return McGeometry.pointInRect(
                local.x, local.y, p.localLeft, p.localTop, p.localRight, p.localBottom);
    }

    private static @Nullable Matrix3x2fc poseFromGraphics(ChatComponent.ChatGraphicsAccess graphics) {
        if (graphics instanceof ChatUpgradeClickableTextOnlyGraphicsAccessor clickable) {
            var out = clickable.chatupgrade$output();
            if (out instanceof ActiveTextCollector.ClickableStyleFinder finder) {
                return finder.defaultParameters().pose();
            }
        }
        if (graphics instanceof ChatUpgradeDrawingFocusedAccessor focused) {
            return focused.chatupgrade$graphics().pose();
        }
        if (graphics instanceof ChatUpgradeDrawingBackgroundAccessor background) {
            return background.chatupgrade$graphics().pose();
        }
        return null;
    }

    private record Plane(
            Matrix3x2fc pose,
            int localLeft,
            int localTop,
            int localRight,
            int localBottom,
            String url,
            String resourceName,
            GuiMessage parent,
            InlineResourceType resourceType,
            int mediaRawWidth,
            int mediaRawHeight) {
    }
}
