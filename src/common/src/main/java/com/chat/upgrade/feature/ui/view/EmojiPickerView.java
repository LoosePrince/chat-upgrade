package com.chat.upgrade.feature.ui.view;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.chat.upgrade.feature.emoji.EmojiCatalog;
import com.chat.upgrade.feature.emoji.TwikooOwoRegistry;
import com.chat.upgrade.feature.media.image.ImageEntry;
import com.chat.upgrade.feature.media.image.ImageLoader;
import com.chat.upgrade.ui.api.UiMotion;
import com.chat.upgrade.ui.action.UiActionContext;
import com.chat.upgrade.ui.binding.UiBindingContext;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.layout.UiLayoutBox;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiRuntime;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.feature.ui.UiAppearanceVariables;
import com.chat.upgrade.feature.chat.input.EmojiPickerPopover;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceRuntime;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceSnapshot;
import com.chat.upgrade.api.mc.client.McI18n;
import com.chat.upgrade.api.mc.client.McResourceId;
import com.chat.upgrade.api.mc.util.McUtil;

/** Config-driven emoji picker rendering. */
public final class EmojiPickerView {
    private EmojiPickerView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.action("emoji.outside", (context, args) -> picker(context).ifPresent(p -> p.setClickResult(EmojiPickerPopover.ClickResult.outside())));
        registrar.action("emoji.panel", (context, args) -> picker(context).ifPresent(p -> p.setClickResult(EmojiPickerPopover.ClickResult.consumed())));
        registrar.action("emoji.search", (context, args) -> picker(context).ifPresent(p -> p.setClickResult(EmojiPickerPopover.ClickResult.consumed())));
        registrar.action("emoji.group", (context, args) -> {
            EmojiPickerPopover picker = picker(context).orElse(null);
            if (picker != null && context.variable("group") instanceof Map<?, ?> group
                    && group.get("group") instanceof EmojiCatalog.Group value) {
                picker.selectGroup(value.id());
            }
        });
        registrar.action("emoji.item", (context, args) -> {
            EmojiPickerPopover picker = picker(context).orElse(null);
            if (picker != null && context.variable("item") instanceof Map<?, ?> item
                    && item.get("item") instanceof EmojiCatalog.Item value) {
                picker.chooseItem(value);
            }
        });
        registrar.action("emoji.scroll-tabs", (context, args) -> {
            EmojiPickerPopover picker = picker(context).orElse(null);
            if (picker != null) {
                double scrollY = context.variable("scrollY") instanceof Number number ? number.doubleValue() : 0.0D;
                picker.scrollGroups(scrollY, context.box() == null ? 0.0F : context.box().width());
            }
        });
        registrar.action("emoji.scroll-grid", (context, args) -> {
            EmojiPickerPopover picker = picker(context).orElse(null);
            if (picker != null) {
                double scrollY = context.variable("scrollY") instanceof Number number ? number.doubleValue() : 0.0D;
                picker.scrollGrid(
                        scrollY,
                        context.box() == null ? 0.0F : context.box().width(),
                        context.box() == null ? 0.0F : context.box().height());
            }
        });
        registrar.action("emoji.scroll-search", (context, args) -> {
        });
        registrar.action("emoji.scroll-panel", (context, args) -> {
        });
        registrar.binding("emojiGroups", (context, args) -> groups(context));
        registrar.binding("emojiItems", (context, args) -> items(context));
        registrar.binding("emojiCatalogEmpty", (context, args) -> TwikooOwoRegistry.catalog().isEmpty());
        registrar.binding("emojiGroupEmpty", (context, args) -> {
            EmojiPickerPopover picker = picker(context).orElse(null);
            EmojiCatalog catalog = TwikooOwoRegistry.catalog();
            return picker != null && !catalog.isEmpty() && picker.selectedGroup(catalog).items().isEmpty();
        });
        registrar.binding("emojiHasPreview", (context, args) -> context.render() != null
                && context.render().variable("hoveredItem") != null);
        registrar.binding("emojiGridScroll", (context, args) -> picker(context).map(p -> p.gridScrollY).orElse(0.0D));
        registrar.binding("emojiGridContentHeight", (context, args) -> gridContentHeight(context));
        registrar.surface(UiDocuments.EMOJI_PICKER, EmojiPickerView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        Object pickerValue = context.variable("picker");
        if (context.graphics() == null || context.font() == null
                || !(pickerValue instanceof EmojiPickerPopover picker)
                || !picker.isVisible()) {
            return false;
        }
        int mouseX = context.variable("mouseX") instanceof Number number ? number.intValue() : context.mouseX();
        int mouseY = context.variable("mouseY") instanceof Number number ? number.intValue() : context.mouseY();
        int screenWidth = context.variable("screenWidth") instanceof Number number ? number.intValue() : 0;
        int screenHeight = context.variable("screenHeight") instanceof Number number ? number.intValue() : 0;
        int anchorX = context.variable("anchorX") instanceof Number number ? number.intValue() : 0;
        int anchorY = context.variable("anchorY") instanceof Number number ? number.intValue() : 0;
        int anchorWidth = context.variable("anchorWidth") instanceof Number number ? number.intValue() : 0;
        picker.hoveredItem = null;
        ChatAppearanceSnapshot appearance = ChatAppearanceRuntime.current();
        Map<String, String> runtime = new LinkedHashMap<>(UiAppearanceVariables.of(appearance));
        runtime.putAll(picker.runtimeVariables(anchorX, anchorY, anchorWidth));
        runtime.put("--emoji-enter-offset", String.valueOf(UiMotion.enterFromBottom(UiMotion.EMOJI_PICKER, 12)));
        Map<String, Object> variables = picker.variables(screenWidth, screenHeight, anchorX, anchorY, anchorWidth);
        variables.put("mouseX", mouseX);
        variables.put("mouseY", mouseY);
        return UiRegistry.INSTANCE.render(
                UiDocuments.EMOJI_PICKER,
                context.graphics(),
                context.font(),
                mouseX,
                mouseY,
                context.partialTick(),
                runtime,
                variables);
    }

    private static java.util.Optional<EmojiPickerPopover> picker(UiBindingContext context) {
        return context.variable("picker") instanceof EmojiPickerPopover picker
                ? java.util.Optional.of(picker)
                : java.util.Optional.empty();
    }

    private static java.util.Optional<EmojiPickerPopover> picker(UiActionContext context) {
        return context.variable("picker") instanceof EmojiPickerPopover picker
                ? java.util.Optional.of(picker)
                : java.util.Optional.empty();
    }

    private static List<Map<String, Object>> groups(UiBindingContext context) {
        EmojiPickerPopover picker = picker(context).orElse(null);
        if (picker == null) {
            return List.of();
        }
        EmojiCatalog catalog = TwikooOwoRegistry.catalog();
        EmojiCatalog.Group selected = picker.selectedGroup(catalog);
        List<Map<String, Object>> result = new ArrayList<>();
        for (EmojiCatalog.Group group : picker.displayGroups(catalog)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("group", group);
            item.put("label", group.name());
            item.put("selected", group.id().equals(selected.id()));
            result.add(item);
        }
        return result;
    }

    private static List<Map<String, Object>> items(UiBindingContext context) {
        EmojiPickerPopover picker = picker(context).orElse(null);
        if (picker == null) {
            return List.of();
        }
        EmojiCatalog catalog = TwikooOwoRegistry.catalog();
        if (catalog.isEmpty()) {
            return List.of();
        }
        EmojiCatalog.Group group = picker.selectedGroup(catalog);
        List<Map<String, Object>> result = new ArrayList<>(group.items().size());
        for (EmojiCatalog.Item item : group.items()) {
            ImageEntry entry = ImageLoader.getOrLoad(item.loaderUrl());
            McResourceId texture = entry.isAnimated()
                    ? entry.textureIdAtMillis(McUtil.millis())
                    : entry.getTextureId();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("item", item);
            row.put("token", item.token());
            row.put("texture", texture);
            row.put("textureWidth", entry.getWidth() > 0 ? entry.getWidth() : 16);
            row.put("textureHeight", entry.getHeight() > 0 ? entry.getHeight() : 16);
            row.put("loaded", entry.getState() == ImageEntry.State.LOADED && texture != null);
            row.put("loading", entry.getState() == ImageEntry.State.LOADING);
            row.put("failed", entry.getState() == ImageEntry.State.FAILED);
            result.add(row);
        }
        return result;
    }

    private static double gridContentHeight(UiBindingContext context) {
        EmojiPickerPopover picker = picker(context).orElse(null);
        if (picker == null) {
            return 0.0D;
        }
        EmojiCatalog catalog = TwikooOwoRegistry.catalog();
        if (catalog.isEmpty()) {
            return 0.0D;
        }
        int screenWidth = context.variable("screenWidth") instanceof Number number ? number.intValue() : 0;
        int screenHeight = context.variable("screenHeight") instanceof Number number ? number.intValue() : 0;
        int anchorX = context.variable("anchorX") instanceof Number number ? number.intValue() : 0;
        int anchorY = context.variable("anchorY") instanceof Number number ? number.intValue() : 0;
        int anchorWidth = context.variable("anchorWidth") instanceof Number number ? number.intValue() : 0;
        UiLayoutBox content = UiRuntime.boundsOfExpanded(
                UiDocuments.EMOJI_PICKER,
                null,
                context.render() == null ? null : context.render().font(),
                screenWidth,
                screenHeight,
                "grid-content",
                picker.runtimeVariables(anchorX, anchorY, anchorWidth),
                picker.variables(screenWidth, screenHeight, anchorX, anchorY, anchorWidth));
        return content == null ? 0.0D : Math.max(0.0D, content.height());
    }
}
