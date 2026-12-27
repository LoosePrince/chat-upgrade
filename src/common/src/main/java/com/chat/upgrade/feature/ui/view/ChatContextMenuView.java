package com.chat.upgrade.feature.ui.view;

import com.chat.upgrade.api.mc.text.McText;
import com.chat.upgrade.ui.binding.UiBindingContext;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.feature.ui.UiAppearanceVariables;
import com.chat.upgrade.feature.chat.interaction.ChatContextMenu;
import com.chat.upgrade.feature.chat.interaction.ChatMessageActionCatalog;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceSnapshot;

/** Config-driven context menu rendering. */
public final class ChatContextMenuView {
    private ChatContextMenuView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.action("context-menu.select", (context, args) -> {
            if (context.variable("menu") instanceof ChatContextMenu menu && !args.isEmpty()) {
                try {
                    menu.select(Integer.parseInt(args.get(0)));
                } catch (NumberFormatException ignored) {
                    menu.close();
                }
            }
        });
        registrar.binding("menuItems", (context, args) -> items(context));
        registrar.surface(UiDocuments.CHAT_CONTEXT_MENU, ChatContextMenuView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        Object menuValue = context.variable("menu");
        Object appearanceValue = context.variable("appearance");
        if (context.graphics() == null || context.font() == null
                || !(menuValue instanceof ChatContextMenu menu)
                || !(appearanceValue instanceof ChatAppearanceSnapshot appearance)
                || !menu.isOpen()) {
            return false;
        }
        int mouseX = context.variable("mouseX") instanceof Number number ? number.intValue() : context.mouseX();
        int mouseY = context.variable("mouseY") instanceof Number number ? number.intValue() : context.mouseY();
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("menu", menu);
        variables.put("appearance", appearance);
        variables.put("mouseX", mouseX);
        variables.put("mouseY", mouseY);
        Map<String, String> runtime = new LinkedHashMap<>(UiAppearanceVariables.of(appearance));
        runtime.putAll(menu.runtimeVariables());
        return UiRegistry.INSTANCE.render(
                UiDocuments.CHAT_CONTEXT_MENU,
                context.graphics(),
                context.font(),
                mouseX,
                mouseY,
                context.partialTick(),
                runtime,
                variables);
    }

    private static List<MenuItemView> items(com.chat.upgrade.ui.binding.UiBindingContext context) {
        Object menuValue = context.variable("menu");
        if (!(menuValue instanceof ChatContextMenu menu) || !menu.isOpen()) {
            return List.of();
        }
        List<MenuItemView> result = new ArrayList<>();
        List<ChatMessageActionCatalog.Item> items = menu.items();
        for (int index = 0; index < items.size(); index++) {
            ChatMessageActionCatalog.Item item = items.get(index);
            result.add(new MenuItemView(item.label(), item.destructive(), index));
        }
        return result;
    }

    public record MenuItemView(
            com.chat.upgrade.api.mc.text.McText label,
            boolean destructive,
            int index) {
        public boolean normal() {
            return !destructive;
        }
    }
}
