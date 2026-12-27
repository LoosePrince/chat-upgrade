package com.chat.upgrade.feature.settings;

import com.chat.upgrade.api.mc.input.McInput;
import java.util.Map;
import java.util.function.IntConsumer;

import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.bootstrap.MinecraftGuiBridge;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRuntime;

import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.render.McGraphics;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import com.chat.upgrade.api.mc.text.McText;

/** A lightweight McClient-native HSV picker that works without AWT or Swing. */
public final class StandardColorPicker {
    private StandardColorPicker() {
    }

    public static void open(String title, int initialRgb, IntConsumer onSelected) {
        McClient minecraft = McClient.getInstance();
        if (minecraft == null || onSelected == null) {
            return;
        }
        Screen parent = MinecraftGuiBridge.currentScreen(minecraft);
        MinecraftGuiBridge.setScreen(
                minecraft,
                new PickerScreen(parent, title, initialRgb, onSelected));
    }

    public static final class PickerScreen extends Screen {
        public static final int TEXT = 0xFFF2F2F2;
        public static final int MUTED = 0xFFB8B8B8;
        public static final int CONTROL = 0xFF505050;
        public static final int ACTIVE = 0xFF707070;

        private final @Nullable Screen parent;
        public final String title;
        private final IntConsumer onSelected;
        public float hue;
        public float saturation;
        public float value;

        private PickerScreen(
                @Nullable Screen parent,
                @Nullable String title,
                int initialRgb,
                IntConsumer onSelected) {
            super(McText.literal(title == null || title.isBlank() ? "颜色选择器" : title).unwrap());
            this.parent = parent;
            this.title = title == null || title.isBlank() ? "颜色选择器" : title;
            this.onSelected = onSelected;
            float[] hsv = rgbToHsv(initialRgb & 0x00FFFFFF);
            hue = hsv[0];
            saturation = hsv[1];
            value = hsv[2];
        }

        //? if >=26.4 {
        @Override
        public void extractBackground(GuiGraphicsExtractor graphics) {
            UiRuntime.renderSurface(
                    UiDocuments.SCREEN_SCRIM,
                    McGraphics.of(graphics),
                    McFont.of(font),
                    Map.of("width", width, "height", height, "color", 0x99000000));
        }
        //? } else {
         /* @Override */
        /* public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) { */
            /* UiRuntime.renderSurface( */
                    /* UiDocuments.SCREEN_SCRIM, */
                    /* McGraphics.of(graphics), */
                    /* McFont.of(font), */
                    /* Map.of("width", width, "height", height, "color", 0x99000000)); */
        /* } */
        //? }

        //? if >=26.4 {
        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics) {
            super.extractRenderState(graphics);
            chatupgrade$extractRenderState(McGraphics.of(graphics), graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
        }
        //? } else {
         /* @Override */
        /* public void extractRenderState( */
                /* GuiGraphicsExtractor graphics, */
                /* int mouseX, */
                /* int mouseY, */
                /* float partialTick) { */
            /* super.extractRenderState(graphics, mouseX, mouseY, partialTick); */
            /* chatupgrade$extractRenderState(McGraphics.of(graphics), mouseX, mouseY, partialTick); */
        /* } */
        //? }

        private void chatupgrade$extractRenderState(
                McGraphics graphics,
                int mouseX,
                int mouseY,
                float partialTick) {
            UiRuntime.renderSurface(
                    UiDocuments.COLOR_PICKER,
                    graphics,
                    mcFont(),
                    mouseX,
                    mouseY,
                    partialTick,
                    Map.of(
                            "title", title,
                            "hue", hue,
                            "saturation", saturation,
                            "value", value,
                            "width", width,
                            "height", height,
                            "mouseX", mouseX,
                            "mouseY", mouseY));
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (event.button() != McInput.MOUSE_BUTTON_LEFT) {
                return super.mouseClicked(event, doubleClick);
            }
            java.util.Map<String, Object> variables = new java.util.LinkedHashMap<>();
            variables.put("screen", this);
            variables.put("title", title);
            variables.put("hue", hue);
            variables.put("saturation", saturation);
            variables.put("value", value);
            variables.put("width", width);
            variables.put("height", height);
            variables.put("mouseX", (int) Math.round(event.x()));
            variables.put("mouseY", (int) Math.round(event.y()));
            UiRuntime.dispatchPointer(
                    UiDocuments.COLOR_PICKER,
                    null,
                    mcFont(),
                    width,
                    height,
                    (int) Math.round(event.x()),
                    (int) Math.round(event.y()),
                    event.button(),
                    runtimeVariables(),
                    variables);
            return true;
        }

        public java.util.Map<String, String> runtimeVariables() {
            java.util.Map<String, String> variables = new java.util.LinkedHashMap<>();
            variables.put("--hue", String.valueOf(hue));
            variables.put("--saturation", String.valueOf(saturation));
            variables.put("--value", String.valueOf(value));
            variables.put("--picker-color", String.format("#%06X", hsvToRgb(hue, saturation, value)));
            return variables;
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (event.key() == 256) {
                closePicker();
                return true;
            }
            if (event.key() == 257) {
                confirm();
                return true;
            }
            return super.keyPressed(event);
        }

        @Override
        public void onClose() {
            closePicker();
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        public void setSaturationValue(float nextSaturation, float nextValue) {
            saturation = clamp(nextSaturation);
            value = clamp(nextValue);
        }

        public void setHue(float nextHue) {
            hue = clamp(nextHue);
        }

        public void confirm() {
            onSelected.accept(hsvToRgb(hue, saturation, value));
            closePicker();
        }

        public void closePicker() {
            MinecraftGuiBridge.setScreen(McClient.getInstance(), parent);
        }

        private static float clamp(float value) {
            return Math.max(0.0f, Math.min(1.0f, value));
        }

        public static int hsvToRgb(float hue, float saturation, float value) {
            float h = (hue - (float) Math.floor(hue)) * 6.0f;
            int sector = (int) Math.floor(h);
            float fraction = h - sector;
            float p = value * (1.0f - saturation);
            float q = value * (1.0f - fraction * saturation);
            float t = value * (1.0f - (1.0f - fraction) * saturation);
            float red;
            float green;
            float blue;
            switch (sector) {
                case 0 -> { red = value; green = t; blue = p; }
                case 1 -> { red = q; green = value; blue = p; }
                case 2 -> { red = p; green = value; blue = t; }
                case 3 -> { red = p; green = q; blue = value; }
                case 4 -> { red = t; green = p; blue = value; }
                default -> { red = value; green = p; blue = q; }
            }
            return (Math.round(red * 255.0f) << 16)
                    | (Math.round(green * 255.0f) << 8)
                    | Math.round(blue * 255.0f);
        }

        private static float[] rgbToHsv(int rgb) {
            float red = ((rgb >>> 16) & 0xFF) / 255.0f;
            float green = ((rgb >>> 8) & 0xFF) / 255.0f;
            float blue = (rgb & 0xFF) / 255.0f;
            float max = Math.max(red, Math.max(green, blue));
            float min = Math.min(red, Math.min(green, blue));
            float delta = max - min;
            float hue = 0.0f;
            if (delta > 0.0f) {
                if (max == red) {
                    hue = ((green - blue) / delta) % 6.0f;
                } else if (max == green) {
                    hue = (blue - red) / delta + 2.0f;
                } else {
                    hue = (red - green) / delta + 4.0f;
                }
                hue /= 6.0f;
                if (hue < 0.0f) {
                    hue += 1.0f;
                }
            }
            float saturation = max == 0.0f ? 0.0f : delta / max;
            return new float[] { hue, saturation, max };
        }

        private McFont mcFont() {
            return McFont.of(font);
        }
    }
}
