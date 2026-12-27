package com.chat.upgrade.feature.chat.surface;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import com.chat.upgrade.bootstrap.ChatClientConfigRuntime;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.layout.UiLayoutBox;
import com.chat.upgrade.ui.api.UiRuntime;

public final class ChatSurfaceFrame {
    private static final Map<ChatSurfaceFrame, Map<String, UiBounds>> BOUNDS_CACHE =
            Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<ChatSurfaceFrame, Map<String, UiBounds>> eldest) {
                    return size() > 64;
                }
            });

    private final ChatPresentationMode presentationMode;
    private final ChatPanelGeometry panelGeometry;
    private final boolean restricted;
    private final ChatAppearanceSnapshot appearance;
    private final ChatUiPreferences preferences;
    private final boolean messageGroupSidebarExpanded;
    private final int screenWidth;
    private final int screenHeight;
    private final int hash;

    public ChatSurfaceFrame(
            ChatPresentationMode presentationMode,
            ChatPanelGeometry panelGeometry,
            boolean restricted,
            ChatAppearanceSnapshot appearance,
            ChatUiPreferences preferences,
            boolean messageGroupSidebarExpanded,
            int screenWidth,
            int screenHeight) {
        this.presentationMode = presentationMode == null ? ChatPresentationMode.CLOSED_HUD : presentationMode;
        this.panelGeometry = panelGeometry == null
                ? new ChatPanelGeometry(
                        ChatPanelGeometry.DEFAULT_LEFT,
                        ChatPanelGeometry.DEFAULT_BOTTOM_OFFSET,
                        ChatPanelGeometry.DEFAULT_WIDTH,
                        ChatPanelGeometry.DEFAULT_HEIGHT)
                : panelGeometry;
        this.restricted = restricted;
        this.appearance = appearance == null ? ChatAppearanceRuntime.current() : appearance;
        this.preferences = preferences == null ? ChatClientConfigRuntime.uiPreferences() : preferences;
        this.messageGroupSidebarExpanded = messageGroupSidebarExpanded;
        this.screenWidth = Math.max(1, screenWidth);
        this.screenHeight = Math.max(1, screenHeight);
        int result = 1;
        result = 31 * result + this.presentationMode.hashCode();
        result = 31 * result + this.panelGeometry.hashCode();
        result = 31 * result + Boolean.hashCode(this.restricted);
        result = 31 * result + this.appearance.hashCode();
        result = 31 * result + this.preferences.hashCode();
        result = 31 * result + Boolean.hashCode(this.messageGroupSidebarExpanded);
        result = 31 * result + this.screenWidth;
        result = 31 * result + this.screenHeight;
        this.hash = result;
    }

    public ChatSurfaceFrame(
            ChatPresentationMode presentationMode,
            ChatPanelGeometry panelGeometry,
            boolean restricted,
            ChatAppearanceSnapshot appearance,
            ChatUiPreferences preferences,
            boolean messageGroupSidebarExpanded) {
        this(
                presentationMode,
                panelGeometry,
                restricted,
                appearance,
                preferences,
                messageGroupSidebarExpanded,
                Math.max(1, panelGeometry == null ? 1 : panelGeometry.right()),
                Math.max(1, panelGeometry == null ? 1 : panelGeometry.bottom()));
    }

    public ChatPresentationMode presentationMode() {
        return presentationMode;
    }

    public ChatPanelGeometry panelGeometry() {
        return panelGeometry;
    }

    public boolean restricted() {
        return restricted;
    }

    public ChatAppearanceSnapshot appearance() {
        return appearance;
    }

    public ChatUiPreferences preferences() {
        return preferences;
    }

    public boolean messageGroupSidebarExpanded() {
        return messageGroupSidebarExpanded;
    }

    public int screenWidth() {
        return screenWidth;
    }

    public int screenHeight() {
        return screenHeight;
    }

    public boolean isOpenPanel() {
        return presentationMode == ChatPresentationMode.OPEN_PANEL;
    }

    public boolean messageGroupingEnabled() {
        return isOpenPanel() && preferences.messageGroupingEnabled();
    }

    public boolean messageGroupingVisible() {
        return messageGroupingEnabled() && messageGroupSidebarExpanded;
    }

    public int messageGroupSidebarWidth() {
        UiBounds bounds = messageGroupSidebarBounds();
        return bounds == null ? 0 : bounds.width();
    }

    public UiBounds panelBounds() {
        return bounds("chat-panel");
    }

    public UiBounds messageGroupSidebarBounds() {
        return bounds("message-group-sidebar");
    }

    public UiBounds contentBounds() {
        return bounds("content-area");
    }

    public UiBounds headerBounds() {
        return bounds("header-background");
    }

    public UiBounds messageGroupToggleButtonBounds() {
        return bounds("message-group-toggle");
    }

    public UiBounds settingsButtonBounds() {
        return bounds("settings-button");
    }

    public UiBounds messageViewportBounds() {
        return bounds("timeline-background");
    }

    public UiBounds composerBounds() {
        return bounds("composer-background");
    }

    public Map<String, String> layoutVariables() {
        Map<String, String> variables = new LinkedHashMap<>();
        UiBounds panel = panelGeometry.panelBounds();
        variables.put("--panel-x", panel.left() + "px");
        variables.put("--panel-y", panel.top() + "px");
        variables.put("--panel-width", panel.width() + "px");
        variables.put("--panel-height", panel.height() + "px");
        if (appearance.vanillaStyleInput()) {
            variables.put("--runtime-composer-height", "0px");
        }
        return variables;
    }

    private UiBounds bounds(String id) {
        synchronized (BOUNDS_CACHE) {
            Map<String, UiBounds> cache = BOUNDS_CACHE.get(this);
            if (cache == null) {
                cache = new HashMap<>();
                BOUNDS_CACHE.put(this, cache);
            }
            UiBounds cached = cache.get(id);
            if (cached != null) {
                return cached;
            }
            UiBounds computed = computeBounds(id);
            cache.put(id, computed);
            return computed;
        }
    }

    private UiBounds computeBounds(String id) {
        UiLayoutBox box = UiRuntime.boundsOf(
                UiDocuments.CHAT_SURFACE,
                null,
                null,
                screenWidth,
                screenHeight,
                id,
                layoutVariables(),
                Map.of("frame", this, "empty", false));
        return box == null ? UiBounds.ofSize(0, 0, 0, 0) : box.toBounds();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ChatSurfaceFrame frame)) {
            return false;
        }
        return restricted == frame.restricted
                && messageGroupSidebarExpanded == frame.messageGroupSidebarExpanded
                && screenWidth == frame.screenWidth
                && screenHeight == frame.screenHeight
                && presentationMode == frame.presentationMode
                && Objects.equals(panelGeometry, frame.panelGeometry)
                && Objects.equals(appearance, frame.appearance)
                && Objects.equals(preferences, frame.preferences);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return "ChatSurfaceFrame[presentationMode=" + presentationMode
                + ", panelGeometry=" + panelGeometry
                + ", restricted=" + restricted
                + ", appearance=" + appearance
                + ", preferences=" + preferences
                + ", messageGroupSidebarExpanded=" + messageGroupSidebarExpanded
                + ", screenWidth=" + screenWidth
                + ", screenHeight=" + screenHeight + "]";
    }
}
