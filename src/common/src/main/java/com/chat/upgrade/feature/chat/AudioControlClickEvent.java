package com.chat.upgrade.feature.chat;

import java.util.Optional;

import com.chat.upgrade.ChatUpgrade;
import com.chat.upgrade.api.mc.text.McClickEvent;
import com.chat.upgrade.api.mc.client.McResourceId;

public final class AudioControlClickEvent {
    public static final McResourceId ID = McResourceId.of(ChatUpgrade.MOD_ID, "audio_control");

    public enum Action { TOGGLE, TOGGLE_LOOP, SEEK }

    public record Parsed(Action action, String url, double ratio) {}

    private AudioControlClickEvent() {}

    public static McClickEvent forToggle(String url) {
        return McClickEvent.custom(ID, "toggle|" + url);
    }

    public static McClickEvent forSeek(String url, double ratio) {
        double r = Math.clamp(ratio, 0.0, 1.0);
        return McClickEvent.custom(ID, "seek|" + url + "|" + r);
    }

    public static McClickEvent forToggleLoop(String url) {
        return McClickEvent.custom(ID, "loop|" + url);
    }

    public static Optional<Parsed> parse(McClickEvent event) {
        if (event == null || !event.isCustom(ID)) {
            return Optional.empty();
        }
        String raw = event.customPayload().orElse("");
        if (raw.isBlank()) {
            return Optional.empty();
        }
        String[] p = raw.split("\\|", 3);
        if (p.length < 2) {
            return Optional.empty();
        }
        String action = p[0];
        String url = p[1];
        if (url.isBlank()) {
            return Optional.empty();
        }
        if ("toggle".equalsIgnoreCase(action)) {
            return Optional.of(new Parsed(Action.TOGGLE, url, 0));
        }
        if ("seek".equalsIgnoreCase(action)) {
            double ratio = 0.0;
            if (p.length >= 3) {
                try {
                    ratio = Double.parseDouble(p[2]);
                } catch (Exception ignored) {
                }
            }
            return Optional.of(new Parsed(Action.SEEK, url, Math.clamp(ratio, 0.0, 1.0)));
        }
        if ("loop".equalsIgnoreCase(action)) {
            return Optional.of(new Parsed(Action.TOGGLE_LOOP, url, 0));
        }
        return Optional.empty();
    }
}
