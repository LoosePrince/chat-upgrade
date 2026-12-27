package com.chat.upgrade.feature.ui.view;

import com.chat.upgrade.ui.binding.UiBindingContext;

import java.util.LinkedHashMap;
import java.util.Map;

import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.feature.settings.StandardColorPicker;

/** Config-driven HSV color picker rendering. */
public final class ColorPickerView {
    private ColorPickerView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.action("color-picker.cancel", (context, args) -> {
            if (context.variable("screen") instanceof StandardColorPicker.PickerScreen screen) {
                screen.closePicker();
            }
        });
        registrar.action("color-picker.confirm", (context, args) -> {
            if (context.variable("screen") instanceof StandardColorPicker.PickerScreen screen) {
                screen.confirm();
            }
        });
        registrar.action("color-picker.square", (context, args) -> {
            if (context.variable("screen") instanceof StandardColorPicker.PickerScreen screen
                    && context.box() != null && context.box().width() > 0.0F && context.box().height() > 0.0F) {
                float saturation = (float) ((context.pointer().x() - context.box().x()) / context.box().width());
                float value = 1.0F - (float) ((context.pointer().y() - context.box().y()) / context.box().height());
                screen.setSaturationValue(saturation, value);
            }
        });
        registrar.action("color-picker.hue", (context, args) -> {
            if (context.variable("screen") instanceof StandardColorPicker.PickerScreen screen
                    && context.box() != null && context.box().height() > 0.0F) {
                float hue = (float) ((context.pointer().y() - context.box().y()) / context.box().height());
                screen.setHue(hue);
            }
        });
        registrar.binding("pickerTitle", (context, args) -> {
            Object value = context.variable("title");
            return value == null ? "" : String.valueOf(value);
        });
        registrar.binding("pickerHue", (context, args) -> number(context, "hue"));
        registrar.binding("pickerSaturation", (context, args) -> number(context, "saturation"));
        registrar.binding("pickerValue", (context, args) -> number(context, "value"));
        registrar.binding("pickerHex", (context, args) -> {
            float hue = number(context, "hue");
            float saturation = number(context, "saturation");
            float value = number(context, "value");
            return String.format("#%06X", StandardColorPicker.PickerScreen.hsvToRgb(hue, saturation, value));
        });
        registrar.surface(UiDocuments.COLOR_PICKER, ColorPickerView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        if (context.graphics() == null || context.font() == null) {
            return false;
        }
        String title = context.variable("title") instanceof String value ? value : "";
        float hue = context.variable("hue") instanceof Number number ? number.floatValue() : 0.0F;
        float saturation = context.variable("saturation") instanceof Number number ? number.floatValue() : 0.0F;
        float value = context.variable("value") instanceof Number number ? number.floatValue() : 0.0F;
        int width = context.variable("width") instanceof Number number ? number.intValue() : 0;
        int height = context.variable("height") instanceof Number number ? number.intValue() : 0;
        int mouseX = context.variable("mouseX") instanceof Number number ? number.intValue() : context.mouseX();
        int mouseY = context.variable("mouseY") instanceof Number number ? number.intValue() : context.mouseY();
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("title", title);
        variables.put("hue", hue);
        variables.put("saturation", saturation);
        variables.put("value", value);
        variables.put("width", width);
        variables.put("height", height);
        variables.put("mouseX", mouseX);
        variables.put("mouseY", mouseY);
        Map<String, String> runtime = new LinkedHashMap<>();
        runtime.put("--hue", String.valueOf(hue));
        runtime.put("--saturation", String.valueOf(saturation));
        runtime.put("--value", String.valueOf(value));
        runtime.put("--picker-color", String.format("#%06X", StandardColorPicker.PickerScreen.hsvToRgb(hue, saturation, value)));
        return UiRegistry.INSTANCE.render(
                UiDocuments.COLOR_PICKER,
                context.graphics(),
                context.font(),
                mouseX,
                mouseY,
                context.partialTick(),
                runtime,
                variables);
    }

    private static float number(com.chat.upgrade.ui.binding.UiBindingContext context, String name) {
        Object value = context.variable(name);
        return value instanceof Number number ? number.floatValue() : 0.0F;
    }
}
