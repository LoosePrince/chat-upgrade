package com.chat.upgrade.feature.ui.view;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.chat.upgrade.bootstrap.ChatUpgradeConfig;
import com.chat.upgrade.ui.binding.UiBindingContext;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiRenderContext;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.feature.ui.UiAppearanceVariables;
import com.chat.upgrade.feature.chat.scene.ChatScene;
import com.chat.upgrade.feature.chat.state.ChatMessageGroupKey;
import com.chat.upgrade.feature.chat.state.ChatMessageGroupStore;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceSnapshot;
import com.chat.upgrade.feature.chat.surface.ChatMessageGroupSidebar;
import com.chat.upgrade.feature.chat.surface.ChatPanelGeometry;
import com.chat.upgrade.feature.chat.surface.ChatSurfaceFrame;
import com.chat.upgrade.api.mc.client.McI18n;

/** Registers and renders the built-in declarative chat surface document. */
public final class ChatSurfaceView {
    private ChatSurfaceView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.binding("isOpenPanel", (context, args) -> {
            ChatSurfaceFrame frame = frame(context);
            return frame != null && frame.isOpenPanel();
        });
        registrar.binding("showComposer", (context, args) -> {
            ChatSurfaceFrame frame = frame(context);
            return frame != null && !frame.appearance().vanillaStyleInput();
        });
        registrar.binding("isRestricted", (context, args) -> {
            ChatSurfaceFrame frame = frame(context);
            return frame != null && frame.restricted();
        });
        registrar.binding("isEmpty", (context, args) -> Boolean.TRUE.equals(context.variable("empty")));
        registrar.binding("showSidebar", (context, args) -> {
            ChatSurfaceFrame frame = frame(context);
            return frame != null && frame.messageGroupingVisible();
        });
        registrar.binding("sidebarDisplay", (context, args) -> {
            ChatSurfaceFrame frame = frame(context);
            return frame != null && frame.messageGroupingVisible() ? "flex" : "none";
        });
        registrar.binding("sidebarRows", (context, args) -> sidebarRows(context));
        registrar.binding("contentClass", (context, args) -> {
            ChatSurfaceFrame frame = frame(context);
            if (frame == null) {
                return "sidebar-left";
            }
            boolean sidebarRight = frame.messageGroupingVisible()
                    && frame.preferences().messageGroupPosition() == ChatUpgradeConfig.MessageGroupPosition.RIGHT;
            return sidebarRight ? "sidebar-right" : "sidebar-left";
        });
        registrar.binding("showGroupToggle", (context, args) -> {
            ChatSurfaceFrame frame = frame(context);
            return frame != null && frame.messageGroupingEnabled();
        });
        registrar.binding("showSettingsButton", (context, args) -> {
            ChatSurfaceFrame frame = frame(context);
            return frame != null && frame.isOpenPanel();
        });
        registrar.binding("showResizeGrip", (context, args) -> {
            ChatSurfaceFrame frame = frame(context);
            return frame != null && frame.isOpenPanel();
        });
        registrar.binding("screenMargins", (context, args) -> {
            ChatSurfaceFrame frame = frame(context);
            return frame != null && frame.appearance().screenMarginsEnabled();
        });
        registrar.binding("notScreenMargins", (context, args) -> {
            ChatSurfaceFrame frame = frame(context);
            return frame != null && !frame.appearance().screenMarginsEnabled();
        });
        registrar.binding("showPanelBorder", (context, args) -> {
            ChatSurfaceFrame frame = frame(context);
            return frame != null && frame.isOpenPanel() && frame.appearance().screenMarginsEnabled();
        });
        registrar.binding("showRightBorder", (context, args) -> {
            ChatSurfaceFrame frame = frame(context);
            return frame != null && frame.isOpenPanel() && !frame.appearance().screenMarginsEnabled();
        });
        registrar.binding("showRestrictedState", (context, args) -> {
            ChatSurfaceFrame frame = frame(context);
            return frame != null && frame.isOpenPanel() && frame.restricted();
        });
        registrar.binding("showEmptyState", (context, args) -> {
            ChatSurfaceFrame frame = frame(context);
            return frame != null && frame.isOpenPanel() && !frame.restricted()
                    && Boolean.TRUE.equals(context.variable("empty"));
        });
        registrar.binding("showClosedRestrictedHud", (context, args) -> {
            ChatSurfaceFrame frame = frame(context);
            return frame != null && !frame.isOpenPanel() && frame.restricted();
        });
        registrar.binding("timelineStateText", (context, args) -> {
            ChatSurfaceFrame frame = frame(context);
            if (frame == null) {
                return "";
            }
            return McI18n.get(frame.restricted() ? "chatupgrade.surface.restricted" : "chatupgrade.surface.empty");
        });
        registrar.surface(UiDocuments.CHAT_SURFACE, ChatSurfaceView::render);
        registrar.surface(UiDocuments.CHAT_SETTINGS_BUTTON, ChatSurfaceView::renderSettingsButton);
    }

    private static boolean render(UiSurfaceContext context) {
        Object sceneValue = context.variable("scene");
        if (context.graphics() == null || context.font() == null || !(sceneValue instanceof ChatScene scene)) {
            return false;
        }
        ChatSurfaceFrame frame = scene.surface();
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("frame", frame);
        variables.put("surface", frame);
        variables.put("appearance", frame.appearance());
        variables.put("scene", scene);
        variables.put("panelGeometry", frame.panelGeometry());
        variables.put("preferences", frame.preferences());
        variables.put("empty", scene.timeline().totalHeight() <= 0);
        variables.put("open", frame.isOpenPanel());
        variables.put("restricted", frame.restricted());
        variables.put("vanillaInput", frame.appearance().vanillaStyleInput());
        variables.put("screenMargins", frame.appearance().screenMarginsEnabled());
        variables.put("messageGroupingEnabled", frame.messageGroupingEnabled());
        variables.put("messageGroupingVisible", frame.messageGroupingVisible());
        variables.put("messageGroupSidebarExpanded", frame.messageGroupSidebarExpanded());
        ChatMessageGroupSidebar.ensureSelectedVisible(frame, ChatMessageGroupStore.selected());
        return UiRegistry.INSTANCE.render(
                UiDocuments.CHAT_SURFACE,
                context.graphics(),
                context.font(),
                context.mouseX(),
                context.mouseY(),
                context.partialTick(),
                runtimeVariables(frame),
                variables);
    }

    private static boolean renderSettingsButton(UiSurfaceContext context) {
        Object frameValue = context.variable("frame");
        if (context.graphics() == null || context.font() == null
                || !(frameValue instanceof ChatSurfaceFrame frame)
                || !frame.isOpenPanel()) {
            return false;
        }
        UiBounds button = frame.settingsButtonBounds();
        UiBounds icon = UiBounds.ofSize(
                button.left() + 1,
                button.top() + 1,
                Math.max(0, button.width() - 2),
                Math.max(0, button.height() - 2));
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("frame", frame);
        variables.put("settingsButtonBounds", button);
        variables.put("settingsIconBounds", icon);
        return UiRegistry.INSTANCE.render(
                UiDocuments.CHAT_SETTINGS_BUTTON,
                context.graphics(),
                context.font(),
                context.mouseX(),
                context.mouseY(),
                context.partialTick(),
                runtimeVariables(frame),
                variables);
    }

    private static List<SidebarRowView> sidebarRows(UiBindingContext context) {
        ChatSurfaceFrame frame = frame(context);
        if (frame == null || !frame.messageGroupingVisible()) {
            return List.of();
        }
        ChatMessageGroupKey selected = ChatMessageGroupStore.selected();
        List<SidebarRowView> result = new ArrayList<>();
        for (ChatMessageGroupSidebar.Row row : ChatMessageGroupSidebar.rows()) {
            result.add(new SidebarRowView(
                    row.divider() ? "divider" : "",
                    row.divider(),
                    !row.divider(),
                    !row.divider() && row.group().equals(selected),
                    row.divider() ? "" : ChatMessageGroupSidebar.label(row.group()),
                    row.divider() ? "" : "sidebar.select",
                    row.groupIndex()));
        }
        return result;
    }

    private static ChatSurfaceFrame frame(UiRenderContext context) {
        if (context == null) {
            return null;
        }
        Object value = context.variable("frame");
        return value instanceof ChatSurfaceFrame frame ? frame : null;
    }

    private static ChatSurfaceFrame frame(UiBindingContext context) {
        return context == null ? null : frame(context.render());
    }

    private static ChatSurfaceFrame cachedRuntimeFrame;
    private static int cachedSidebarScroll;
    private static Map<String, String> cachedRuntimeVariables = Map.of();

    public static synchronized Map<String, String> runtimeVariables(ChatSurfaceFrame frame) {
        int sidebarScroll = ChatMessageGroupSidebar.scrollOffset();
        boolean sameFrame = frame == cachedRuntimeFrame
                || (frame == null ? cachedRuntimeFrame == null : frame.equals(cachedRuntimeFrame));
        if (sameFrame && sidebarScroll == cachedSidebarScroll) {
            return cachedRuntimeVariables;
        }
        ChatAppearanceSnapshot appearance = frame.appearance();
        Map<String, String> variables = new LinkedHashMap<>(UiAppearanceVariables.of(appearance));
        variables.putAll(frame.layoutVariables());
        variables.put("--runtime-settings-radius", String.valueOf(Math.clamp(appearance.cornerRadius(), 0, 7)));
        variables.put("--runtime-group-toggle-radius", String.valueOf(Math.clamp(appearance.cornerRadius(), 0, 7)));
        variables.put("--sidebar-scroll", String.valueOf(sidebarScroll));
        cachedRuntimeFrame = frame;
        cachedSidebarScroll = sidebarScroll;
        cachedRuntimeVariables = java.util.Collections.unmodifiableMap(variables);
        return cachedRuntimeVariables;
    }

    public record SidebarRowView(
            String classes,
            boolean divider,
            boolean group,
            boolean active,
            String label,
            String action,
            int index) {
    }
}
