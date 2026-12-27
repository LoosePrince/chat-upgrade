package com.chat.upgrade.feature.chat.surface;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.chat.upgrade.ui.action.UiActionHit;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.layout.UiLayoutBox;
import com.chat.upgrade.ui.api.UiRuntime;
import com.chat.upgrade.feature.chat.state.ChatMessageGroupKey;
import com.chat.upgrade.feature.chat.state.ChatMessageGroupStore;
import com.chat.upgrade.api.mc.client.McI18n;
import com.chat.upgrade.api.mc.input.McInput;

/** Message-group sidebar state, scrolling, and declarative hit testing. */
public final class ChatMessageGroupSidebar {
    private static int scrollPx;
    private static ChatMessageGroupKey lastSelected = ChatMessageGroupKey.all();

    private ChatMessageGroupSidebar() {
    }

    public static int scrollOffset() {
        return scrollPx;
    }

    public static boolean selectAt(ChatSurfaceFrame frame, double pointerX, double pointerY, int button) {
        if (frame == null || button != McInput.MOUSE_BUTTON_LEFT || !frame.messageGroupingVisible()) {
            return false;
        }
        UiBounds sidebar = frame.messageGroupSidebarBounds();
        int x = (int) Math.round(pointerX);
        int y = (int) Math.round(pointerY);
        if (!sidebar.contains(x, y)) {
            return false;
        }
        UiActionHit hit = actionAt(frame, x, y);
        if (hit != null && "sidebar.select".equals(hit.action())) {
            selectIndex(parseIndex(hit.args()));
        }
        return true;
    }

    public static boolean scrollAt(
            ChatSurfaceFrame frame,
            double pointerX,
            double pointerY,
            double scrollAmount) {
        if (frame == null || !frame.messageGroupingVisible()) {
            return false;
        }
        UiBounds sidebar = frame.messageGroupSidebarBounds();
        int x = (int) Math.round(pointerX);
        int y = (int) Math.round(pointerY);
        if (!sidebar.contains(x, y)) {
            return false;
        }
        UiActionHit hit = actionAt(frame, x, y);
        if (hit == null || !"sidebar.select".equals(hit.action())) {
            return false;
        }
        int maxScroll = maxScroll(frame);
        int rowHeight = rowHeight(frame);
        scrollPx = Math.clamp(scrollPx - (int) Math.round(scrollAmount * rowHeight), 0, maxScroll);
        return true;
    }

    public static void selectIndex(int groupIndex) {
        List<ChatMessageGroupKey> groups = ChatMessageGroupStore.groups();
        if (groupIndex >= 0 && groupIndex < groups.size()) {
            ChatMessageGroupStore.select(groups.get(groupIndex));
        }
    }

    public static void clearSession() {
        scrollPx = 0;
        lastSelected = ChatMessageGroupKey.all();
    }

    public static void ensureSelectedVisible(ChatSurfaceFrame frame, ChatMessageGroupKey selected) {
        if (frame == null || !frame.messageGroupingVisible()) {
            return;
        }
        if (selected.equals(lastSelected)) {
            if (scrollPx > 0) {
                scrollPx = Math.clamp(scrollPx, 0, maxScroll(frame));
            }
            return;
        }
        lastSelected = selected;
        Row selectedRow = null;
        for (Row row : rows()) {
            if (!row.divider() && row.group().equals(selected)) {
                selectedRow = row;
                break;
            }
        }
        if (selectedRow == null) {
            return;
        }
        UiLayoutBox rowBox = UiRuntime.boundsOfNth(
                UiDocuments.CHAT_SURFACE,
                null,
                null,
                frame.screenWidth(),
                frame.screenHeight(),
                "sidebar-row",
                selectedRow.rowIndex(),
                runtimeVariables(frame),
                variables(frame));
        if (rowBox == null) {
            return;
        }
        UiLayoutBox viewport = UiRuntime.boundsOf(
                UiDocuments.CHAT_SURFACE,
                null,
                null,
                frame.screenWidth(),
                frame.screenHeight(),
                "sidebar-viewport",
                runtimeVariables(frame),
                variables(frame));
        if (viewport == null) {
            return;
        }
        int visibleTop = Math.round(viewport.y());
        int visibleBottom = Math.round(viewport.bottom());
        int rowTop = Math.round(rowBox.y());
        int rowBottom = Math.round(rowBox.bottom());
        if (rowTop < visibleTop) {
            scrollPx = Math.max(0, scrollPx - (visibleTop - rowTop));
        } else if (rowBottom > visibleBottom) {
            scrollPx = Math.min(maxScroll(frame), scrollPx + rowBottom - visibleBottom);
        }
    }

    public static List<Row> rows() {
        List<ChatMessageGroupKey> groups = ChatMessageGroupStore.groups();
        List<Row> rows = new ArrayList<>();
        boolean sawFixedGroup = false;
        boolean privateSectionStarted = false;
        int groupIndex = 0;
        for (ChatMessageGroupKey group : groups) {
            boolean startsPrivateSection = group.type() == ChatMessageGroupKey.Type.PRIVATE_PEER
                    && !privateSectionStarted
                    && sawFixedGroup;
            if (startsPrivateSection) {
                rows.add(new Row(rows.size(), -1, true, null));
            }
            rows.add(new Row(rows.size(), groupIndex++, false, group));
            sawFixedGroup |= group.type() != ChatMessageGroupKey.Type.PRIVATE_PEER;
            privateSectionStarted |= group.type() == ChatMessageGroupKey.Type.PRIVATE_PEER;
        }
        return List.copyOf(rows);
    }

    private static int maxScroll(ChatSurfaceFrame frame) {
        UiLayoutBox content = UiRuntime.boundsOfExpanded(
                UiDocuments.CHAT_SURFACE,
                null,
                null,
                frame.screenWidth(),
                frame.screenHeight(),
                "sidebar-content",
                runtimeVariables(frame),
                variables(frame));
        UiLayoutBox viewport = UiRuntime.boundsOf(
                UiDocuments.CHAT_SURFACE,
                null,
                null,
                frame.screenWidth(),
                frame.screenHeight(),
                "sidebar-viewport",
                runtimeVariables(frame),
                variables(frame));
        if (content == null || viewport == null) {
            return 0;
        }
        return Math.max(0, Math.round(content.height()) - Math.round(viewport.height()));
    }

    private static int rowHeight(ChatSurfaceFrame frame) {
        UiLayoutBox row = UiRuntime.boundsOfNth(
                UiDocuments.CHAT_SURFACE,
                null,
                null,
                frame.screenWidth(),
                frame.screenHeight(),
                "sidebar-row",
                0,
                runtimeVariables(frame),
                variables(frame));
        return row == null ? 0 : Math.max(1, Math.round(row.height()));
    }

    private static UiActionHit actionAt(ChatSurfaceFrame frame, int x, int y) {
        return UiRuntime.actionAt(
                UiDocuments.CHAT_SURFACE,
                null,
                null,
                frame.screenWidth(),
                frame.screenHeight(),
                x,
                y,
                runtimeVariables(frame),
                variables(frame));
    }

    private static Map<String, String> runtimeVariables(ChatSurfaceFrame frame) {
        Map<String, String> variables = new LinkedHashMap<>(frame.layoutVariables());
        variables.put("--sidebar-scroll", String.valueOf(scrollPx));
        return variables;
    }

    private static Map<String, Object> variables(ChatSurfaceFrame frame) {
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("frame", frame);
        variables.put("empty", false);
        return variables;
    }

    private static int parseIndex(String args) {
        try {
            return Integer.parseInt(args == null ? "" : args.trim());
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    public static String label(ChatMessageGroupKey group) {
        return switch (group.type()) {
            case ALL -> McI18n.get("chatupgrade.message_group.all");
            case SYSTEM -> McI18n.get("chatupgrade.message_group.system");
            case CHAT -> McI18n.get("chatupgrade.message_group.chat");
            case PRIVATE_PEER -> {
                String playerId = ChatMessageGroupStore.privatePeerPlayerId(group.peerId());
                yield playerId.isBlank()
                        ? McI18n.get("chatupgrade.message_group.unknown_player")
                        : playerId;
            }
        };
    }

    public record Row(
            int rowIndex,
            int groupIndex,
            boolean divider,
            ChatMessageGroupKey group) {
    }
}
