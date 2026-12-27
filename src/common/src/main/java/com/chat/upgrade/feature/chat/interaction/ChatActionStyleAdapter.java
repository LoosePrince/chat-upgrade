package com.chat.upgrade.feature.chat.interaction;

import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.feature.chat.AudioControlClickEvent;
import com.chat.upgrade.feature.chat.AudioFloatingWindowClickEvent;
import com.chat.upgrade.feature.chat.AudioOptionsClickEvent;
import com.chat.upgrade.feature.chat.ImagePreviewClickEvent;
import com.chat.upgrade.feature.chat.VideoControlClickEvent;
import com.chat.upgrade.feature.chat.VideoPreviewClickEvent;
import com.chat.upgrade.api.mc.text.McClickEvent;
import com.chat.upgrade.api.mc.text.McStyle;

public final class ChatActionStyleAdapter {
    private ChatActionStyleAdapter() {
    }

    public static @Nullable McStyle toStyle(@Nullable ChatAction action) {
        if (action instanceof ChatAction.StyledText styled) {
            return styled.style();
        }
        if (action instanceof ChatAction.PreviewImage preview) {
            return McStyle.EMPTY.withClickEvent(ImagePreviewClickEvent.forUrlAndName(
                    preview.url(), preview.displayName()));
        }
        if (action instanceof ChatAction.ToggleAudio toggle) {
            return McStyle.EMPTY.withClickEvent(AudioControlClickEvent.forToggle(toggle.url()));
        }
        if (action instanceof ChatAction.ToggleAudioLoop loop) {
            return McStyle.EMPTY.withClickEvent(AudioControlClickEvent.forToggleLoop(loop.url()));
        }
        if (action instanceof ChatAction.ToggleAudioFloating floating) {
            return McStyle.EMPTY.withClickEvent(AudioFloatingWindowClickEvent.forToggle(
                    floating.url(), floating.displayName()));
        }
        if (action instanceof ChatAction.ToggleAudioOptions options) {
            return McStyle.EMPTY.withClickEvent(AudioOptionsClickEvent.forToggle(
                    options.url(),
                    options.displayName(),
                    options.anchorX(),
                    options.anchorY()));
        }
        if (action instanceof ChatAction.SeekAudio seek) {
            return McStyle.EMPTY.withClickEvent(AudioControlClickEvent.forSeek(seek.url(), seek.ratio()));
        }
        if (action instanceof ChatAction.ToggleVideo toggle) {
            return McStyle.EMPTY.withClickEvent(VideoControlClickEvent.forToggle(toggle.url()));
        }
        if (action instanceof ChatAction.SeekVideo seek) {
            return McStyle.EMPTY.withClickEvent(VideoControlClickEvent.forSeek(seek.url(), seek.ratio()));
        }
        if (action instanceof ChatAction.PreviewVideo preview) {
            return McStyle.EMPTY.withClickEvent(VideoPreviewClickEvent.forUrlAndName(
                    preview.url(), preview.displayName()));
        }
        if (action instanceof ChatAction.OpenUrl openUrl) {
            try {
                return McStyle.EMPTY.withClickEvent(McClickEvent.openUrl(openUrl.url()));
            } catch (Exception ignored) {
                return null;
            }
        }
        return null;
    }
}
