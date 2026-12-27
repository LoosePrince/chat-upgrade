package com.chat.upgrade.feature.chat;

import java.util.Optional;

import com.chat.upgrade.ChatUpgrade;
import com.chat.upgrade.api.mc.text.McClickEvent;
import com.chat.upgrade.api.mc.client.McResourceId;

/**
 * Client-side click event to toggle the floating audio player.
 */
public final class AudioFloatingWindowClickEvent {
    public static final McResourceId ID = McResourceId.of(ChatUpgrade.MOD_ID, "audio_floating_window");
    private static final char SEP = '\u001f';

    private AudioFloatingWindowClickEvent() {
    }

    public static McClickEvent forToggle(String url, String name) {
        String safeName = name == null ? "" : name;
        return McClickEvent.custom(ID, safeName + SEP + url);
    }

    public record Parsed(String url, String name) {
    }

    public static Optional<Parsed> parse(McClickEvent event) {
        if (event == null || !event.isCustom(ID)) {
            return Optional.empty();
        }
        String raw = event.customPayload().orElse("");
        if (raw.isBlank()) {
            return Optional.empty();
        }
        int sep = raw.indexOf(SEP);
        if (sep < 0) {
            return Optional.of(new Parsed(raw, ""));
        }
        String name = raw.substring(0, sep);
        String url = raw.substring(sep + 1);
        if (url.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new Parsed(url, name));
    }
}
