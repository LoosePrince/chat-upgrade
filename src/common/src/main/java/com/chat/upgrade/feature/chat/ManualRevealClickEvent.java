package com.chat.upgrade.feature.chat;

import java.util.Optional;

import com.chat.upgrade.ChatUpgrade;
import com.chat.upgrade.feature.media.model.InlineResourceType;
import com.chat.upgrade.api.mc.text.McClickEvent;
import com.chat.upgrade.api.mc.client.McResourceId;

/**
 * Client-side custom click event for manual image reveal (no server round-trip).
 */
public final class ManualRevealClickEvent {
    public static final McResourceId ID = McResourceId.of(ChatUpgrade.MOD_ID, "manual_reveal");

    private ManualRevealClickEvent() {
    }

    public static McClickEvent forUrl(String url) {
        return forResource(InlineResourceType.IMAGE, url);
    }

    public static McClickEvent forResource(InlineResourceType type, String url) {
        return McClickEvent.custom(ID, type.name() + "|" + url);
    }

    public record Parsed(InlineResourceType type, String url) {
    }

    public static Optional<Parsed> parse(McClickEvent event) {
        if (event == null || !event.isCustom(ID)) {
            return Optional.empty();
        }
        String s = event.customPayload().orElse("");
        if (s.isBlank()) {
            return Optional.empty();
        }
        int sep = s.indexOf('|');
        if (sep <= 0 || sep >= s.length() - 1) {
            return Optional.of(new Parsed(InlineResourceType.IMAGE, s));
        }
        try {
            InlineResourceType type = InlineResourceType.valueOf(s.substring(0, sep));
            String url = s.substring(sep + 1);
            if (url.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(new Parsed(type, url));
        } catch (Exception ignored) {
            return Optional.of(new Parsed(InlineResourceType.IMAGE, s));
        }
    }
}
