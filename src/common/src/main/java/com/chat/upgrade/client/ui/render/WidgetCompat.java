package com.chat.upgrade.client.ui.render;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;

/**
 * Version bridge for widget visibility and render-state extraction changes in 26.4.
 */
public final class WidgetCompat {
    private WidgetCompat() {
    }

    public static boolean isVisible(AbstractWidget widget) {
        //? if >=26.4 {
        return widget.isVisible();
        //? } else {
        /* return widget.visible; */
        //? }
    }

    public static void setVisible(AbstractWidget widget, boolean visible) {
        //? if >=26.4 {
        widget.setVisible(visible);
        //? } else {
        /* widget.visible = visible; */
        //? }
    }

    public static void extractWidgetRenderState(
            EditBox widget,
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick) {
        //? if >=26.4 {
        widget.extractWidgetRenderState(graphics);
        //? } else {
        /* widget.extractWidgetRenderState(graphics, mouseX, mouseY, partialTick); */
        //? }
    }
}
