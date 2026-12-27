package com.chat.upgrade.feature.chat;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.chat.upgrade.bootstrap.ChatClientConfigRuntime;
import com.chat.upgrade.bootstrap.MinecraftGuiBridge;
import com.chat.upgrade.mixin.access.GuiMessageLineReadable;
import com.chat.upgrade.mixin.access.ImageAttachable;
import com.chat.upgrade.feature.media.audio.AudioEntry;
import com.chat.upgrade.feature.media.audio.AudioLoader;
import com.chat.upgrade.feature.media.image.ImageEntry;
import com.chat.upgrade.feature.media.image.ImageLoader;
import com.chat.upgrade.feature.media.model.MediaFailureKind;
import com.chat.upgrade.feature.media.model.InlineResourceType;
import com.chat.upgrade.feature.media.model.RichAttachment;
import com.chat.upgrade.feature.media.video.VideoEntry;
import com.chat.upgrade.feature.media.video.VideoLoader;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRuntime;
import com.chat.upgrade.feature.chat.viewport.RichChatMediaLayout;

import com.chat.upgrade.api.mc.text.McFormattedText;

import com.chat.upgrade.api.mc.client.McClient;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.util.FormattedCharSequence;

/**
 * Extra preview rows, failure substitution, and per-line paint dispatch for
 * decoded URL payloads.
 */
public final class UpgradePhantomHudLayout {
    private static final int PHANTOM_LINE_HEIGHT = 9;
    private static final Map<InlineResourceType, ConcurrentHashMap<String, Set<GuiMessage>>> URL_TO_MESSAGE_PARENTS_BY_TYPE = new EnumMap<>(
            InlineResourceType.class);
    private static final ConcurrentHashMap<GuiMessage, RichAttachment> ATTACHMENT_BY_PARENT = new ConcurrentHashMap<>();

    static {
        URL_TO_MESSAGE_PARENTS_BY_TYPE.put(InlineResourceType.IMAGE, new ConcurrentHashMap<>());
        URL_TO_MESSAGE_PARENTS_BY_TYPE.put(InlineResourceType.AUDIO, new ConcurrentHashMap<>());
        URL_TO_MESSAGE_PARENTS_BY_TYPE.put(InlineResourceType.VIDEO, new ConcurrentHashMap<>());
    }

    private UpgradePhantomHudLayout() {
    }

    public static void clearLayoutRegistrations() {
        for (ConcurrentHashMap<String, Set<GuiMessage>> map : URL_TO_MESSAGE_PARENTS_BY_TYPE.values()) {
            map.clear();
        }
        ATTACHMENT_BY_PARENT.clear();
    }

    public static void dispatchLinePaint(GuiMessage.Line line, int messageY, float opacity) {
        ImageAttachable attachable = (ImageAttachable) (Object) line;
        if (!attachable.chatupgrade$isImagePhantomTop()) {
            return;
        }
        UiRuntime.renderSurface(
                UiDocuments.UPGRADE_HUD_INLINE,
                null,
                null,
                Map.of("line", line, "messageY", messageY, "opacity", opacity));
    }

    public static void onUrlMessageCommitted(
            String url,
            RichAttachment attachment,
            GuiMessage parent,
            List<GuiMessage.Line> trimmedMessages) {
        registerParent(InlineResourceType.IMAGE, url, parent, attachment);
        syncLayoutForUrl(url, trimmedMessages);
    }

    public static void onAudioMessageCommitted(
            String url,
            RichAttachment attachment,
            GuiMessage parent,
            List<GuiMessage.Line> trimmedMessages) {
        registerParent(InlineResourceType.AUDIO, url, parent, attachment);
        syncLayoutForAudio(url, trimmedMessages);
    }

    public static void onVideoMessageCommitted(
            String url,
            RichAttachment attachment,
            GuiMessage parent,
            List<GuiMessage.Line> trimmedMessages) {
        registerParent(InlineResourceType.VIDEO, url, parent, attachment);
        syncLayoutForVideo(url, trimmedMessages);
    }

    private static void registerParent(InlineResourceType type, String url, GuiMessage parent, RichAttachment attachment) {
        parentMap(type).computeIfAbsent(url, k -> ConcurrentHashMap.newKeySet()).add(parent);
        ATTACHMENT_BY_PARENT.put(parent, attachment);
    }

    public static void notifyUrlEntryChanged(String url) {
        McClient mc = McClient.getInstance();
        if (mc == null) {
            return;
        }
        ChatComponent chat = MinecraftGuiBridge.chat(mc);
        if (chat instanceof UpgradeChatHudSync sync) {
            sync.refreshInlineLayoutForUrl(url);
        }
    }

    public static void notifyAudioEntryChanged(String url) {
        McClient mc = McClient.getInstance();
        if (mc == null) {
            return;
        }
        ChatComponent chat = MinecraftGuiBridge.chat(mc);
        if (chat instanceof UpgradeChatHudSync sync) {
            sync.refreshInlineLayoutForUrl("audio:" + url);
        }
    }

    public static void notifyVideoEntryChanged(String url) {
        McClient mc = McClient.getInstance();
        if (mc == null) {
            return;
        }
        ChatComponent chat = MinecraftGuiBridge.chat(mc);
        if (chat instanceof UpgradeChatHudSync sync) {
            sync.refreshInlineLayoutForUrl("video:" + url);
        }
    }

    public static void syncLayoutForUrl(String url, List<GuiMessage.Line> trimmedMessages) {
        ImageEntry entry = ImageLoader.getIfPresent(url);
        if (entry == null) {
            return;
        }
        switch (entry.getState()) {
            case FAILED -> handleFailed(url, trimmedMessages, entry.getFailureKind());
            case LOADING, LOADED -> ensurePhantoms(InlineResourceType.IMAGE, url, trimmedMessages,
                    entry.getState() == ImageEntry.State.LOADED);
        }
    }

    public static void syncLayoutForAudio(String url, List<GuiMessage.Line> trimmedMessages) {
        AudioEntry entry = AudioLoader.getIfPresent(url);
        if (entry == null) {
            return;
        }
        switch (entry.getState()) {
            case FAILED -> handleFailedAudio(url, trimmedMessages, entry.getFailureKind());
            case LOADING, LOADED -> ensurePhantoms(InlineResourceType.AUDIO, url, trimmedMessages,
                    entry.getState() == AudioEntry.State.LOADED);
        }
    }

    public static void syncLayoutForVideo(String url, List<GuiMessage.Line> trimmedMessages) {
        VideoEntry entry = VideoLoader.getIfPresent(url);
        if (entry == null) {
            return;
        }
        switch (entry.getState()) {
            case FAILED -> handleFailedVideo(url, trimmedMessages, entry.getFailureKind());
            case LOADING, LOADED -> ensurePhantoms(InlineResourceType.VIDEO, url, trimmedMessages,
                    entry.getState() == VideoEntry.State.LOADED);
        }
    }

    private static void ensurePhantoms(
            InlineResourceType type,
            String url,
            List<GuiMessage.Line> trimmedMessages,
            boolean loaded) {
        Set<GuiMessage> parents = parentMap(type).get(url);
        if (parents == null || parents.isEmpty()) {
            return;
        }
        for (GuiMessage parent : new HashSet<>(parents)) {
            applyHoverRefreshOnTextLines(trimmedMessages, parent, type, url);
            if (!hasPhantomTop(trimmedMessages, parent, url, type)) {
                insertPhantomBlock(trimmedMessages, parent, url, type);
            }
        }
        if (loaded) {
            parentMap(type).remove(url);
        }
    }

    private static void handleFailed(String url, List<GuiMessage.Line> trimmedMessages,
            MediaFailureKind failureKind) {
        Set<GuiMessage> parents = new HashSet<>();
        Set<GuiMessage> registered = parentMap(InlineResourceType.IMAGE).remove(url);
        if (registered != null) {
            parents.addAll(registered);
        }
        for (int i = 0; i < trimmedMessages.size(); i++) {
            GuiMessage.Line line = trimmedMessages.get(i);
            ImageAttachable a = (ImageAttachable) (Object) line;
            if (url.equals(a.chatupgrade$getImageUrl())) {
                parents.add(line.parent());
            }
        }
        for (GuiMessage parent : parents) {
            stripPhantomBlock(trimmedMessages, parent, url, InlineResourceType.IMAGE);
            applyImageFailureOnTextLines(trimmedMessages, parent, failureKind);
            applyHoverRefreshOnTextLines(trimmedMessages, parent, InlineResourceType.IMAGE, url);
        }
    }

    private static void handleFailedAudio(String url, List<GuiMessage.Line> trimmedMessages,
            MediaFailureKind failureKind) {
        Set<GuiMessage> parents = new HashSet<>();
        Set<GuiMessage> registered = parentMap(InlineResourceType.AUDIO).remove(url);
        if (registered != null) {
            parents.addAll(registered);
        }
        for (int i = 0; i < trimmedMessages.size(); i++) {
            GuiMessage.Line line = trimmedMessages.get(i);
            ImageAttachable a = (ImageAttachable) (Object) line;
            if (a.chatupgrade$getResourceType() == InlineResourceType.AUDIO
                    && url.equals(a.chatupgrade$getImageUrl())) {
                parents.add(line.parent());
            }
        }
        for (GuiMessage parent : parents) {
            stripPhantomBlock(trimmedMessages, parent, url, InlineResourceType.AUDIO);
            applyAudioFailureOnTextLines(trimmedMessages, parent, failureKind);
            applyHoverRefreshOnTextLines(trimmedMessages, parent, InlineResourceType.AUDIO, url);
        }
    }

    private static void handleFailedVideo(String url, List<GuiMessage.Line> trimmedMessages,
            MediaFailureKind failureKind) {
        Set<GuiMessage> parents = new HashSet<>();
        Set<GuiMessage> registered = parentMap(InlineResourceType.VIDEO).remove(url);
        if (registered != null) {
            parents.addAll(registered);
        }
        for (int i = 0; i < trimmedMessages.size(); i++) {
            GuiMessage.Line line = trimmedMessages.get(i);
            ImageAttachable a = (ImageAttachable) (Object) line;
            if (a.chatupgrade$getResourceType() == InlineResourceType.VIDEO
                    && url.equals(a.chatupgrade$getImageUrl())) {
                parents.add(line.parent());
            }
        }
        for (GuiMessage parent : parents) {
            stripPhantomBlock(trimmedMessages, parent, url, InlineResourceType.VIDEO);
            applyVideoFailureOnTextLines(trimmedMessages, parent, failureKind);
            applyHoverRefreshOnTextLines(trimmedMessages, parent, InlineResourceType.VIDEO, url);
        }
    }

    public static boolean isPhantomLine(GuiMessage.Line line) {
        ImageAttachable a = (ImageAttachable) (Object) line;
        return a.chatupgrade$isImagePhantomTop() || a.chatupgrade$isImageContinuation();
    }

    private static boolean hasPhantomTop(
            List<GuiMessage.Line> trim,
            GuiMessage parent,
            String url,
            InlineResourceType type) {
        for (GuiMessage.Line line : trim) {
            if (!line.parent().equals(parent)) {
                continue;
            }
            ImageAttachable a = (ImageAttachable) (Object) line;
            if (a.chatupgrade$isImagePhantomTop()
                    && a.chatupgrade$getResourceType() == type
                    && url.equals(a.chatupgrade$getImageUrl())) {
                return true;
            }
        }
        return false;
    }

    private static ConcurrentHashMap<String, Set<GuiMessage>> parentMap(InlineResourceType type) {
        return URL_TO_MESSAGE_PARENTS_BY_TYPE.get(type);
    }

    private static int firstTextLineIndex(List<GuiMessage.Line> trim, GuiMessage parent) {
        for (int i = 0; i < trim.size(); i++) {
            GuiMessage.Line line = trim.get(i);
            if (!line.parent().equals(parent)) {
                continue;
            }
            if (!isPhantomLine(line)) {
                return i;
            }
        }
        return -1;
    }

    private static void insertPhantomBlock(List<GuiMessage.Line> trim, GuiMessage parent, String url,
            InlineResourceType type) {
        int firstText = firstTextLineIndex(trim, parent);
        if (firstText < 0) {
            return;
        }
        int insertAt = firstText;
        int phantomCount = switch (type) {
            case IMAGE -> ImageLoader.PHANTOM_COUNT;
            case AUDIO -> phantomLines(RichChatMediaLayout.audioHeight(
                    ChatClientConfigRuntime.uiPreferences().compactMediaCards()));
            case VIDEO -> phantomLines(RichChatMediaLayout.videoHeight(
                    ChatClientConfigRuntime.uiPreferences().compactMediaCards()));
        };
        for (int i = 0; i < phantomCount - 1; i++) {
            UpgradePhantomCoordinator.prepareNextPhantomType(type);
            UpgradePhantomCoordinator.prepareNextPhantomContinuation();
            trim.add(insertAt, new GuiMessage.Line(parent, FormattedCharSequence.EMPTY, false));
        }
        UpgradePhantomCoordinator.prepareNextPhantomType(type);
        UpgradePhantomCoordinator.prepareNextPhantomTop(
                ATTACHMENT_BY_PARENT.getOrDefault(parent, RichAttachment.bracketProtocol(url, null, type)));
        trim.add(insertAt + phantomCount - 1, new GuiMessage.Line(parent, FormattedCharSequence.EMPTY, false));
        ATTACHMENT_BY_PARENT.remove(parent);
    }

    private static int phantomLines(int pixelHeight) {
        return Math.max(1, (Math.max(1, pixelHeight) + PHANTOM_LINE_HEIGHT - 1) / PHANTOM_LINE_HEIGHT);
    }

    private static void stripPhantomBlock(List<GuiMessage.Line> trim, GuiMessage parent, String url,
            InlineResourceType type) {
        for (int j = trim.size() - 1; j >= 0; j--) {
            GuiMessage.Line line = trim.get(j);
            if (!line.parent().equals(parent)) {
                continue;
            }
            ImageAttachable a = (ImageAttachable) (Object) line;
            if (a.chatupgrade$getResourceType() == type
                    && (url.equals(a.chatupgrade$getImageUrl()) || a.chatupgrade$isImageContinuation())) {
                trim.remove(j);
            }
        }
    }

    private static void applyImageFailureOnTextLines(List<GuiMessage.Line> trim, GuiMessage parent,
            MediaFailureKind failureKind) {
        for (int j = 0; j < trim.size(); j++) {
            GuiMessage.Line line = trim.get(j);
            if (!line.parent().equals(parent)) {
                continue;
            }
            if (isPhantomLine(line)) {
                continue;
            }
            GuiMessageLineReadable readable = (GuiMessageLineReadable) (Object) line;
            McFormattedText updated = switch (failureKind) {
                case RESPONSE_BODY_TOO_LARGE ->
                    UpgradeBracketCodec.replaceVisiblePlaceholderWithOversize(McFormattedText.of(readable.chatupgrade$content()));
                default ->
                    UpgradeBracketCodec.replaceVisiblePlaceholderWithLoadFailed(McFormattedText.of(readable.chatupgrade$content()));
            };
            if (updated != null) {
                trim.set(j, new GuiMessage.Line(parent, updated.unwrap(), readable.chatupgrade$endOfEntry()));
            }
        }
    }

    private static void applyAudioFailureOnTextLines(List<GuiMessage.Line> trim, GuiMessage parent,
            MediaFailureKind failureKind) {
        for (int j = 0; j < trim.size(); j++) {
            GuiMessage.Line line = trim.get(j);
            if (!line.parent().equals(parent)) {
                continue;
            }
            if (isPhantomLine(line)) {
                continue;
            }
            GuiMessageLineReadable readable = (GuiMessageLineReadable) (Object) line;
            McFormattedText updated = switch (failureKind) {
                case RESPONSE_BODY_TOO_LARGE ->
                    UpgradeBracketCodec.replaceVisibleAudioPlaceholderWithOversize(McFormattedText.of(readable.chatupgrade$content()));
                default ->
                    UpgradeBracketCodec.replaceVisibleAudioPlaceholderWithLoadFailed(McFormattedText.of(readable.chatupgrade$content()));
            };
            if (updated != null) {
                trim.set(j, new GuiMessage.Line(parent, updated.unwrap(), readable.chatupgrade$endOfEntry()));
            }
        }
    }

    private static void applyVideoFailureOnTextLines(List<GuiMessage.Line> trim, GuiMessage parent,
            MediaFailureKind failureKind) {
        for (int j = 0; j < trim.size(); j++) {
            GuiMessage.Line line = trim.get(j);
            if (!line.parent().equals(parent)) {
                continue;
            }
            if (isPhantomLine(line)) {
                continue;
            }
            GuiMessageLineReadable readable = (GuiMessageLineReadable) (Object) line;
            McFormattedText updated = UpgradeBracketCodec.replaceVisibleVideoPlaceholderWithFailure(
                    McFormattedText.of(readable.chatupgrade$content()), failureKind);
            if (updated != null) {
                trim.set(j, new GuiMessage.Line(parent, updated.unwrap(), readable.chatupgrade$endOfEntry()));
            }
        }
    }

    private static void applyHoverRefreshOnTextLines(
            List<GuiMessage.Line> trim,
            GuiMessage parent,
            InlineResourceType type,
            String url) {
        for (int j = 0; j < trim.size(); j++) {
            GuiMessage.Line line = trim.get(j);
            if (!line.parent().equals(parent) || isPhantomLine(line)) {
                continue;
            }
            ImageAttachable attachable = (ImageAttachable) (Object) line;
            McFormattedText updated = UpgradeBracketCodec.refreshVisiblePlaceholderHover(
                    McFormattedText.of(((GuiMessageLineReadable) (Object) line).chatupgrade$content()),
                    type,
                    url,
                    attachable.chatupgrade$getResourceName());
            if (updated != null) {
                trim.set(j, new GuiMessage.Line(parent, updated.unwrap(),
                        ((GuiMessageLineReadable) (Object) line).chatupgrade$endOfEntry()));
            }
        }
    }
}
