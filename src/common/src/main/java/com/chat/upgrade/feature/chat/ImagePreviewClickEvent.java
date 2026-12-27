package com.chat.upgrade.feature.chat;

import java.util.Optional;

import com.chat.upgrade.ChatUpgrade;
import com.chat.upgrade.api.mc.text.McClickEvent;
import com.chat.upgrade.api.mc.client.McResourceId;

/**
 * Client-side click event for opening the image preview screen.
 */
public final class ImagePreviewClickEvent {
    public static final McResourceId ID = McResourceId.of(ChatUpgrade.MOD_ID, "image_preview");

    public record Parsed(String url, String name) {
    }

    private ImagePreviewClickEvent() {
    }

    public static McClickEvent forUrl(String url) {
        return McClickEvent.custom(ID, url);
    }

    public static McClickEvent forUrlAndName(String url, String name) {
        String safeUrl = url == null ? "" : url;
        String safeName = name == null ? "" : name;
        return McClickEvent.custom(ID, safeUrl + "|" + safeName);
    }

    public static Optional<Parsed> parse(McClickEvent event) {
        if (event == null || !event.isCustom(ID)) {
            return Optional.empty();
        }
        String raw = event.customPayload().orElse("");
        if (raw.isBlank()) {
            return Optional.empty();
        }
        String url = raw;
        String name = "";
        int bar = raw.indexOf('|');
        if (bar >= 0) {
            url = raw.substring(0, bar);
            if (bar + 1 < raw.length()) {
                name = raw.substring(bar + 1);
            }
        }
        url = url.trim();
        name = name.trim();
        if (url.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new Parsed(url, name));
    }
}
