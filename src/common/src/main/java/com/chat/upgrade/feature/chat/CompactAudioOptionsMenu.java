package com.chat.upgrade.feature.chat;

import java.util.LinkedHashMap;
import java.util.Map;

import com.chat.upgrade.api.mc.input.McInput;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRuntime;
import com.chat.upgrade.ui.api.UiMotion;

import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.input.McMouseEvent;

/** Lightweight card-level menu for compact audio actions. */
public final class CompactAudioOptionsMenu {
    private static String url;
    private static String displayName;
    private static int anchorX;
    private static int anchorY;
    private static boolean visible;

    private CompactAudioOptionsMenu() {
    }

    public static void toggle(
            String targetUrl,
            String targetName,
            int anchorX,
            int anchorY,
            McFont font,
            int screenWidth,
            int screenHeight) {
        if (targetUrl == null || targetUrl.isBlank() || font == null) {
            return;
        }
        if (visible && targetUrl.equals(url)) {
            close();
            return;
        }
        url = targetUrl;
        displayName = targetName == null ? "" : targetName;
        CompactAudioOptionsMenu.anchorX = anchorX;
        CompactAudioOptionsMenu.anchorY = anchorY;
        visible = true;
        UiMotion.begin(UiMotion.AUDIO_OPTIONS);
    }

    public static boolean isVisible() {
        return visible && url != null && !url.isBlank();
    }

    public static String url() {
        return url;
    }

    public static String displayName() {
        return displayName;
    }

    public static int anchorX() {
        return anchorX;
    }

    public static int anchorY() {
        return anchorY;
    }

    public static Map<String, String> runtimeVariables() {
        Map<String, String> variables = new LinkedHashMap<>();
        variables.put("--anchor-x", String.valueOf(anchorX));
        variables.put("--anchor-y", String.valueOf(anchorY));
        return variables;
    }

    public static void close() {
        visible = false;
        UiMotion.end(UiMotion.AUDIO_OPTIONS);
        url = null;
        displayName = null;
    }

    public static boolean mouseClicked(McMouseEvent event, McFont font, int screenWidth, int screenHeight) {
        if (!isVisible() || font == null) {
            return false;
        }
        if (UiMotion.isEntering(UiMotion.AUDIO_OPTIONS)) {
            return true;
        }
        if (event.button() != McInput.MOUSE_BUTTON_LEFT) {
            close();
            return true;
        }
        int mouseX = (int) Math.round(event.x());
        int mouseY = (int) Math.round(event.y());
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("screenWidth", screenWidth);
        variables.put("screenHeight", screenHeight);
        variables.put("mouseX", mouseX);
        variables.put("mouseY", mouseY);
        variables.put("url", url);
        variables.put("displayName", displayName);
        boolean handled = UiRuntime.dispatchPointer(
                UiDocuments.COMPACT_AUDIO_OPTIONS,
                null,
                font,
                screenWidth,
                screenHeight,
                mouseX,
                mouseY,
                event.button(),
                runtimeVariables(),
                variables);
        if (!handled) {
            close();
        }
        return true;
    }
}
