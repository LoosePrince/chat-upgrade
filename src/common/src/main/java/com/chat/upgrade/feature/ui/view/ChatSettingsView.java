package com.chat.upgrade.feature.ui.view;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.chat.upgrade.feature.media.audio.VoiceShortcutKey;
import com.chat.upgrade.ui.api.UiMotion;
import com.chat.upgrade.ui.action.UiActionContext;
import com.chat.upgrade.ui.binding.UiBindingContext;
import com.chat.upgrade.ui.style.UiColorParser;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.feature.settings.ChatSettingsOverlay;
import com.chat.upgrade.feature.settings.SettingsCategory;
import com.chat.upgrade.feature.settings.SettingsOption;
import com.chat.upgrade.api.mc.client.McEditBox;
import com.chat.upgrade.api.mc.client.McI18n;

/** Config-driven settings overlay rendering. */
public final class ChatSettingsView {
    private ChatSettingsView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.nodeType("chat:edit-box", (context, node, style, box) -> {
            if (context.graphics() == null || !node.hasAttribute("editor")) {
                return;
            }
            Object value = context.evaluate(node.attribute("editor"), node, style);
            if (!(value instanceof McEditBox editor)) {
                return;
            }
            editor.setRectangle(
                    Math.round(box.width()),
                    Math.round(box.height()),
                    Math.round(box.x()),
                    Math.round(box.y()));
            editor.extractWidgetRenderState(
                    context.graphics(),
                    context.mouseX(),
                    context.mouseY(),
                    context.partialTick());
        });
        registrar.action("settings.dim", (context, args) -> overlay(context).ifPresent(ChatSettingsOverlay::cancel));
        registrar.action("settings.panel", (context, args) -> {
        });
        registrar.action("settings.cancel", (context, args) -> overlay(context).ifPresent(ChatSettingsOverlay::cancel));
        registrar.action("settings.save", (context, args) -> overlay(context).ifPresent(ChatSettingsOverlay::save));
        registrar.action("settings.reset", (context, args) -> overlay(context).ifPresent(ChatSettingsOverlay::resetCurrentCategory));
        registrar.action("settings.category", (context, args) -> {
            ChatSettingsOverlay overlay = overlay(context).orElse(null);
            if (overlay == null || !(context.variable("category") instanceof Map<?, ?> category)) {
                return;
            }
            if (category.get("category") instanceof SettingsCategory value) {
                overlay.selectCategory(value);
            }
        });
        registrar.action("settings.option", (context, args) -> {
            ChatSettingsOverlay overlay = overlay(context).orElse(null);
            SettingsOption option = rowOption(context);
            if (overlay != null && option != null) {
                overlay.activateOption(option);
            }
        });
        registrar.action("settings.control", (context, args) -> {
            ChatSettingsOverlay overlay = overlay(context).orElse(null);
            SettingsOption option = rowOption(context);
            if (overlay != null && option != null) {
                overlay.activateControl(option);
            }
        });
        registrar.action("settings.color", (context, args) -> {
            ChatSettingsOverlay overlay = overlay(context).orElse(null);
            if (overlay != null && rowOption(context) instanceof SettingsOption.ColorOption option) {
                overlay.openColorPicker(option);
            }
        });
        registrar.action("settings.slider", (context, args) -> {
            ChatSettingsOverlay overlay = overlay(context).orElse(null);
            if (overlay != null && rowOption(context) instanceof SettingsOption.IntOption option) {
                overlay.beginSlider(option, context.box(), context.pointer().x());
            }
        });
        registrar.action("settings.scroll", (context, args) -> {
            ChatSettingsOverlay overlay = overlay(context).orElse(null);
            if (overlay != null) {
                double scrollY = context.variable("scrollY") instanceof Number number ? number.doubleValue() : 0.0D;
                overlay.scrollBy(scrollY, context.box() == null ? 0.0F : context.box().height());
            }
        });
        registrar.binding("settingsCategories", (context, args) -> categories(context));
        registrar.binding("settingsRows", (context, args) -> rows(context));
        registrar.binding("settingsScroll", (context, args) -> overlay(context).map(ChatSettingsOverlay::scrollOffset).orElse(0.0D));
        registrar.binding("settingsContentHeight", (context, args) -> overlay(context).map(ChatSettingsOverlay::contentHeight).orElse(0));
        registrar.binding("settingsError", (context, args) -> {
            ChatSettingsOverlay overlay = overlay(context).orElse(null);
            return overlay == null || overlay.errorMessage == null ? "" : overlay.errorMessage;
        });
        registrar.binding("settingsHasError", (context, args) -> {
            ChatSettingsOverlay overlay = overlay(context).orElse(null);
            return overlay != null && overlay.errorMessage != null && !overlay.errorMessage.isBlank();
        });
        registrar.surface(UiDocuments.SETTINGS_OVERLAY, ChatSettingsView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        Object overlayValue = context.variable("overlay");
        if (context.graphics() == null || context.font() == null
                || !(overlayValue instanceof ChatSettingsOverlay overlay)
                || !overlay.isOpen()) {
            return false;
        }
        int mouseX = context.variable("mouseX") instanceof Number number ? number.intValue() : context.mouseX();
        int mouseY = context.variable("mouseY") instanceof Number number ? number.intValue() : context.mouseY();
        int width = context.variable("width") instanceof Number number ? number.intValue() : 0;
        int height = context.variable("height") instanceof Number number ? number.intValue() : 0;
        overlay.updateScreenSize(width, height);
        overlay.prepareEditors();
        Map<String, String> runtime = new LinkedHashMap<>();
        runtime.put("--settings-enter-offset", String.valueOf(UiMotion.enterFromBottom(UiMotion.SETTINGS, 18)));
        runtime.put("--settings-scroll-offset", String.valueOf(overlay.scrollOffset()));
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("overlay", overlay);
        variables.put("mouseX", mouseX);
        variables.put("mouseY", mouseY);
        variables.put("width", width);
        variables.put("height", height);
        return UiRegistry.INSTANCE.render(
                UiDocuments.SETTINGS_OVERLAY,
                context.graphics(),
                context.font(),
                mouseX,
                mouseY,
                context.partialTick(),
                runtime,
                variables);
    }

    private static java.util.Optional<ChatSettingsOverlay> overlay(UiBindingContext context) {
        return context.variable("overlay") instanceof ChatSettingsOverlay overlay
                ? java.util.Optional.of(overlay)
                : java.util.Optional.empty();
    }

    private static java.util.Optional<ChatSettingsOverlay> overlay(UiActionContext context) {
        return context.variable("overlay") instanceof ChatSettingsOverlay overlay
                ? java.util.Optional.of(overlay)
                : java.util.Optional.empty();
    }

    private static SettingsOption rowOption(UiActionContext context) {
        return context.variable("row") instanceof Map<?, ?> row
                && row.get("option") instanceof SettingsOption option
                ? option
                : null;
    }

    private static List<Map<String, Object>> categories(UiBindingContext context) {
        ChatSettingsOverlay overlay = overlay(context).orElse(null);
        if (overlay == null) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (SettingsCategory category : SettingsCategory.values()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("category", category);
            item.put("label", McI18n.get(category.labelKey()));
            item.put("selected", category == overlay.category);
            result.add(item);
        }
        return result;
    }

    private static List<Map<String, Object>> rows(UiBindingContext context) {
        ChatSettingsOverlay overlay = overlay(context).orElse(null);
        if (overlay == null) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (SettingsOption option : overlay.options()) {
            Map<String, Object> row = new LinkedHashMap<>();
            boolean heading = option instanceof SettingsOption.HeadingOption;
            boolean booleanOption = option instanceof SettingsOption.BooleanOption;
            boolean textOption = option instanceof SettingsOption.TextOption;
            boolean colorOption = option instanceof SettingsOption.ColorOption;
            boolean enumOption = option instanceof SettingsOption.EnumOption;
            boolean choiceOption = option instanceof SettingsOption.ChoiceOption;
            boolean keyOption = option instanceof SettingsOption.KeyOption;
            boolean intOption = option instanceof SettingsOption.IntOption;
            String description = "";
            if (option instanceof SettingsOption.BooleanOption typed) {
                description = typed.descriptionKey().isBlank() ? "" : McI18n.get(typed.descriptionKey());
            } else if (option instanceof SettingsOption.TextOption typed) {
                description = typed.descriptionKey().isBlank() ? "" : McI18n.get(typed.descriptionKey());
            }
            boolean described = textOption || (booleanOption && !description.isBlank());
            String classes = heading
                    ? "heading"
                    : textOption
                            ? "text"
                            : colorOption
                                    ? "color"
                                    : booleanOption && !description.isBlank() ? "described" : "";
            row.put("option", option);
            row.put("classes", classes);
            row.put("heading", heading);
            row.put("notHeading", !heading);
            row.put("described", described);
            row.put("labelNormal", !heading && !described);
            row.put("labelDescribed", !heading && described);
            row.put("label", McI18n.get(option.labelKey()));
            row.put("description", description);
            row.put("hasDescriptionText", textOption && !description.isBlank());
            row.put("hasDescriptionBoolean", booleanOption && !description.isBlank());
            row.put("booleanOption", booleanOption);
            row.put("textOption", textOption);
            row.put("colorOption", colorOption);
            row.put("enumOption", enumOption);
            row.put("choiceOption", choiceOption);
            row.put("keyOption", keyOption);
            row.put("intOption", intOption);
            row.put("selectControl", enumOption || choiceOption || keyOption);
            row.put("booleanTop", booleanOption && !description.isBlank() ? 12 : 5);
            row.put("enabled", booleanOption && ((SettingsOption.BooleanOption) option).getter().getAsBoolean());
            row.put("value", value(overlay, option));
            row.put("ratio", ratio(option));
            row.put("colorCss", colorOption
                    ? UiColorParser.toCss(0xFF000000 | (((SettingsOption.ColorOption) option).getter().getAsInt() & 0xFFFFFF))
                    : "transparent");
            McEditBox textEditor = textOption ? overlay.textEditor((SettingsOption.TextOption) option) : null;
            row.put("hasTextEditor", textEditor != null);
            row.put("textEditor", textEditor);
            McEditBox colorEditor = colorOption ? overlay.colorEditor((SettingsOption.ColorOption) option) : null;
            row.put("hasColorEditor", colorEditor != null);
            row.put("colorEditor", colorEditor);
            result.add(row);
        }
        return result;
    }

    private static String value(ChatSettingsOverlay overlay, SettingsOption option) {
        if (option instanceof SettingsOption.BooleanOption typed) {
            return McI18n.get(typed.getter().getAsBoolean() ? "chatupgrade.common.on" : "chatupgrade.common.off");
        }
        if (option instanceof SettingsOption.EnumOption typed) {
            int index = Math.floorMod(typed.selectedIndex().getAsInt(), typed.valueLabelKeys().size());
            return McI18n.get(typed.valueLabelKeys().get(index));
        }
        if (option instanceof SettingsOption.ChoiceOption typed) {
            return typed.value().get();
        }
        if (option instanceof SettingsOption.KeyOption typed) {
            if (overlay.isCapturingKey(typed)) {
                return McI18n.get("chatupgrade.settings.value.press_key");
            }
            return typed.getter().getAsInt() == VoiceShortcutKey.UNBOUND
                    ? McI18n.get("chatupgrade.settings.value.unbound")
                    : VoiceShortcutKey.label(typed.getter().getAsInt());
        }
        if (option instanceof SettingsOption.IntOption typed) {
            int value = Math.clamp(typed.getter().getAsInt(), typed.min(), typed.max());
            return ChatSettingsOverlay.formatValue(value, typed.format());
        }
        return "";
    }

    private static double ratio(SettingsOption option) {
        if (!(option instanceof SettingsOption.IntOption typed) || typed.max() <= typed.min()) {
            return 0.0D;
        }
        int value = Math.clamp(typed.getter().getAsInt(), typed.min(), typed.max());
        return (value - typed.min()) / (double) (typed.max() - typed.min());
    }
}
