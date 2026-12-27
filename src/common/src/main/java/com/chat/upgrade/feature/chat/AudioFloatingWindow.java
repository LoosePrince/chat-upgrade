package com.chat.upgrade.feature.chat;

import com.chat.upgrade.ui.layout.UiLayoutBox;

import java.util.LinkedHashMap;
import java.util.Map;

import com.chat.upgrade.api.mc.input.McInput;

import com.chat.upgrade.feature.media.audio.AudioLoader;
import com.chat.upgrade.feature.media.audio.AudioPlayerService;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRuntime;
import com.chat.upgrade.feature.chat.interaction.ChatGestureArena;
import com.chat.upgrade.ui.api.UiMotion;

import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.input.McMouseEvent;
import com.chat.upgrade.api.mc.util.McUtil;

public final class AudioFloatingWindow {
    private static boolean visible;
    private static String url;
    private static String displayName;
    private static int x;
    private static int y;
    private static boolean dragging;
    private static int dragOffsetX;
    private static int dragOffsetY;

    private AudioFloatingWindow() {
    }

    public static void toggleFor(String targetUrl, String targetName) {
        if (targetUrl == null || targetUrl.isBlank()) {
            return;
        }
        ChatGestureArena.cancel(ChatGestureArena.Owner.FLOATING_AUDIO);
        if (visible && targetUrl.equals(url)) {
            visible = false;
            return;
        }
        url = targetUrl;
        displayName = targetName == null ? "" : targetName;
        visible = true;
        UiMotion.begin(UiMotion.FLOATING_AUDIO);
        dragging = false;
        AudioLoader.getOrLoad(targetUrl);
        McClient minecraft = McClient.getInstance();
        if (minecraft != null && x <= 0 && y <= 0) {
            int screenWidth = minecraft.window().guiScaledWidth();
            int screenHeight = minecraft.window().guiScaledHeight();
            com.chat.upgrade.ui.layout.UiLayoutBox box = UiRuntime.boundsOf(
                    UiDocuments.AUDIO_FLOATING_WINDOW,
                    null,
                    null,
                    screenWidth,
                    screenHeight,
                    "window",
                    Map.of("--window-x", "0", "--window-y", "0"),
                    Map.of());
            int windowWidth = box == null ? 0 : Math.round(box.width());
            x = Math.max(8, screenWidth - windowWidth - 8);
            y = 8;
        }
    }

    public static boolean isVisible() {
        return visible && url != null && !url.isBlank();
    }

    public static boolean isVisibleFor(String targetUrl) {
        return isVisible() && targetUrl != null && targetUrl.equals(url);
    }

    public static String url() {
        return url;
    }

    public static String displayName() {
        return displayName;
    }

    public static Map<String, String> runtimeVariables() {
        Map<String, String> variables = new LinkedHashMap<>();
        variables.put("--window-x", String.valueOf(x));
        variables.put("--window-y", String.valueOf(y));
        return variables;
    }

    public static boolean contains(double pointerX, double pointerY, int screenWidth, int screenHeight) {
        if (!isVisible()) {
            return false;
        }
        McClient minecraft = McClient.getInstance();
        McFont font = minecraft == null ? null : minecraft.font();
        if (font == null) {
            return false;
        }
        return UiRuntime.hitTest(
                UiDocuments.AUDIO_FLOATING_WINDOW,
                null,
                font,
                screenWidth,
                screenHeight,
                (int) Math.round(pointerX),
                (int) Math.round(pointerY),
                "window",
                runtimeVariables(),
                variables(screenWidth, screenHeight, pointerX, pointerY));
    }

    public static void clear() {
        ChatGestureArena.cancel(ChatGestureArena.Owner.FLOATING_AUDIO);
        visible = false;
        UiMotion.end(UiMotion.FLOATING_AUDIO);
        url = null;
        displayName = null;
    }

    public static void close() {
        visible = false;
        dragging = false;
        ChatGestureArena.release(ChatGestureArena.Owner.FLOATING_AUDIO);
    }

    public static void togglePlay() {
        if (isVisible()) {
            AudioPlayerService.toggle(url);
        }
    }

    public static void toggleLoop() {
        if (isVisible()) {
            AudioPlayerService.toggleLoop(url);
        }
    }

    public static void openCurrentUrl() {
        if (isVisible()) {
            openUrl(url);
        }
    }

    public static void seek(double ratio) {
        if (isVisible()) {
            AudioPlayerService.seek(url, Math.clamp(ratio, 0.0D, 1.0D));
        }
    }

    public static void startDrag(double pointerX, double pointerY) {
        if (!isVisible()) {
            return;
        }
        if (!ChatGestureArena.tryCapture(
                ChatGestureArena.Owner.FLOATING_AUDIO,
                AudioFloatingWindow::cancelDrag)) {
            return;
        }
        dragging = true;
        dragOffsetX = (int) Math.round(pointerX) - x;
        dragOffsetY = (int) Math.round(pointerY) - y;
    }

    public static boolean mouseClicked(McMouseEvent event, int screenWidth, int screenHeight) {
        if (!isVisible() || event.button() != McInput.MOUSE_BUTTON_LEFT) {
            return false;
        }
        if (UiMotion.isEntering(UiMotion.FLOATING_AUDIO)) {
            return true;
        }
        if (!contains(event.x(), event.y(), screenWidth, screenHeight)) {
            return false;
        }
        McClient minecraft = McClient.getInstance();
        McFont font = minecraft == null ? null : minecraft.font();
        if (font == null) {
            return true;
        }
        UiRuntime.dispatchPointer(
                UiDocuments.AUDIO_FLOATING_WINDOW,
                null,
                font,
                screenWidth,
                screenHeight,
                (int) Math.round(event.x()),
                (int) Math.round(event.y()),
                event.button(),
                runtimeVariables(),
                variables(screenWidth, screenHeight, event.x(), event.y()));
        return true;
    }

    public static boolean mouseDragged(McMouseEvent event, double dx, double dy, int screenWidth, int screenHeight) {
        if (!isVisible()
                || !dragging
                || !ChatGestureArena.isCapturedBy(ChatGestureArena.Owner.FLOATING_AUDIO)
                || event.button() != McInput.MOUSE_BUTTON_LEFT) {
            return false;
        }
        x = (int) event.x() - dragOffsetX;
        y = (int) event.y() - dragOffsetY;
        return true;
    }

    public static void cancelDrag() {
        dragging = false;
    }

    public static boolean mouseReleased(McMouseEvent event) {
        if (!isVisible()) {
            return false;
        }
        if (event.button() == McInput.MOUSE_BUTTON_LEFT
                && dragging
                && ChatGestureArena.isCapturedBy(ChatGestureArena.Owner.FLOATING_AUDIO)) {
            dragging = false;
            ChatGestureArena.release(ChatGestureArena.Owner.FLOATING_AUDIO);
            return true;
        }
        return false;
    }

    private static Map<String, Object> variables(
            int screenWidth,
            int screenHeight,
            double pointerX,
            double pointerY) {
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("url", url);
        variables.put("displayName", displayName);
        variables.put("screenWidth", screenWidth);
        variables.put("screenHeight", screenHeight);
        variables.put("mouseX", (int) Math.round(pointerX));
        variables.put("mouseY", (int) Math.round(pointerY));
        return variables;
    }

    private static void openUrl(String value) {
        try {
            McUtil.openUri(value);
        } catch (Exception ignored) {
        }
    }
}
