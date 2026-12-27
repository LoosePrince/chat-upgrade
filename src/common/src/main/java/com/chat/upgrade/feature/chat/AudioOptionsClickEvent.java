package com.chat.upgrade.feature.chat;

import java.util.Optional;

import com.chat.upgrade.ChatUpgrade;
import com.chat.upgrade.api.mc.text.McClickEvent;
import com.chat.upgrade.api.mc.client.McResourceId;

/** Client-side click event that anchors the compact audio options popover. */
public final class AudioOptionsClickEvent {
    public static final McResourceId ID = McResourceId.of(ChatUpgrade.MOD_ID, "audio_options");
    private static final char SEP = '\u001f';

    private AudioOptionsClickEvent() {
    }

    public static McClickEvent forToggle(String url, String name, int anchorX, int anchorY) {
        String safeUrl = url == null ? "" : url;
        String safeName = name == null ? "" : name;
        String payload = safeName + SEP + safeUrl + SEP + anchorX + SEP + anchorY;
        return McClickEvent.custom(ID, payload);
    }

    public record Parsed(String url, String name, int anchorX, int anchorY) {
    }

    public static Optional<Parsed> parse(McClickEvent event) {
        if (event == null || !event.isCustom(ID)) {
            return Optional.empty();
        }
        String raw = event.customPayload().orElse("");
        String[] parts = raw.split(String.valueOf(SEP), 4);
        if (parts.length != 4 || parts[1].isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(new Parsed(
                    parts[1],
                    parts[0],
                    Integer.parseInt(parts[2]),
                    Integer.parseInt(parts[3])));
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }
}
