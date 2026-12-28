package com.chat.upgrade.api.mc.client;

import com.chat.upgrade.api.mc.input.McCharEvent;
import com.chat.upgrade.api.mc.input.McKeyEvent;
import com.chat.upgrade.api.mc.input.McMouseEvent;
import com.chat.upgrade.api.mc.input.McPreeditEvent;
import com.chat.upgrade.api.mc.render.McGraphics;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.text.McText;

import java.util.function.Consumer;

import net.minecraft.client.gui.components.EditBox;

public final class McEditBox {
    private final EditBox mc;

    private McEditBox(EditBox mc) {
        this.mc = mc;
    }

    public static McEditBox of(EditBox box) {
        return box == null ? null : new McEditBox(box);
    }

    public static McEditBox create(McFont font, int x, int y, int width, int height, McText hint) {
        return new McEditBox(new EditBox(
                font.unwrap(),
                x,
                y,
                width,
                height,
                hint == null ? McText.empty().unwrap() : hint.unwrap()));
    }

    public EditBox unwrap() {
        return mc;
    }

    public void setMaxLength(int maxLength) {
        mc.setMaxLength(maxLength);
    }

    public void setHint(McText hint) {
        mc.setHint(hint == null ? McText.empty().unwrap() : hint.unwrap());
    }

    public void setResponder(Consumer<String> responder) {
        mc.setResponder(responder);
    }

    public void setValue(String value) {
        mc.setValue(value);
    }

    public String getValue() {
        return mc.getValue();
    }

    public void setVisible(boolean visible) {
        //? if >=26.4 {
        mc.setVisible(visible);
        //? } else {
        /* mc.visible = visible; */
        //? }
    }

    public boolean isVisible() {
        //? if >=26.4 {
        return mc.isVisible();
        //? } else {
        /* return mc.visible; */
        //? }
    }

    public void setFocused(boolean focused) {
        mc.setFocused(focused);
    }

    public boolean isFocused() {
        return mc.isFocused();
    }

    public void setRectangle(int width, int height, int x, int y) {
        mc.setRectangle(width, height, x, y);
    }

    public void setX(int x) {
        mc.setX(x);
    }

    public void setY(int y) {
        mc.setY(y);
    }

    public int getX() {
        return mc.getX();
    }

    public int getY() {
        return mc.getY();
    }

    public int getWidth() {
        return mc.getWidth();
    }

    public void setWidth(int width) {
        mc.setWidth(width);
    }

    public int getHeight() {
        return mc.getHeight();
    }

    public boolean isMouseOver(double x, double y) {
        return mc.isMouseOver(x, y);
    }

    public boolean mouseClicked(McMouseEvent event, boolean doubleClick) {
        return mc.mouseClicked(event.unwrap(), doubleClick);
    }

    public boolean mouseDragged(McMouseEvent event, double dx, double dy) {
        return mc.mouseDragged(event.unwrap(), dx, dy);
    }

    public boolean mouseReleased(McMouseEvent event) {
        return mc.mouseReleased(event.unwrap());
    }

    public boolean keyPressed(McKeyEvent event) {
        return mc.keyPressed(event.unwrap());
    }

    public boolean charTyped(McCharEvent event) {
        return mc.charTyped(event.unwrap());
    }

    public boolean preeditUpdated(McPreeditEvent event) {
        return mc.preeditUpdated(event == null ? null : event.unwrap());
    }

    public void setCursorPosition(int position) {
        mc.setCursorPosition(position);
    }

    public int getCursorPosition() {
        return mc.getCursorPosition();
    }

    public void setTextColor(int color) {
        mc.setTextColor(color);
    }

    public void setTextColorUneditable(int color) {
        mc.setTextColorUneditable(color);
    }

    public void setBordered(boolean bordered) {
        mc.setBordered(bordered);
    }

    public void setCanLoseFocus(boolean canLoseFocus) {
        mc.setCanLoseFocus(canLoseFocus);
    }

    public void setEditable(boolean editable) {
        mc.setEditable(editable);
    }

    public void setCentered(boolean centered) {
        mc.setCentered(centered);
    }

    public void setTextShadow(boolean shadow) {
        mc.setTextShadow(shadow);
    }

    public void setInvertHighlightedTextColor(boolean invert) {
        mc.setInvertHighlightedTextColor(invert);
    }

    public void setSuggestion(String suggestion) {
        mc.setSuggestion(suggestion);
    }

    public void setCanChangeValue(boolean canChangeValue) {
        //? if >=26.4 {
        mc.setCanChangeValue(canChangeValue);
        //? } else {
        /* // no-op */
        //? }
    }

    public void setMaxWidth(int maxWidth) {
        //? if >=26.4 {
        mc.setMaxWidth(maxWidth);
        //? } else {
        /* // no-op */
        //? }
    }

    public int getInnerWidth() {
        return mc.getInnerWidth();
    }

    public int getScreenX(int offset) {
        return mc.getScreenX(offset);
    }

    public void setHighlightPos(int position) {
        mc.setHighlightPos(position);
    }

    public String getHighlighted() {
        return mc.getHighlighted();
    }

    public void insertText(String text) {
        mc.insertText(text);
    }

    public void deleteChars(int count) {
        mc.deleteChars(count);
    }

    public void deleteWords(int count) {
        mc.deleteWords(count);
    }

    public void moveCursorToEnd(boolean select) {
        mc.moveCursorToEnd(select);
    }

    public void moveCursorToStart(boolean select) {
        mc.moveCursorToStart(select);
    }

    public void extractWidgetRenderState(McGraphics graphics, int mouseX, int mouseY, float partialTick) {
        //? if >=26.4 {
        mc.extractWidgetRenderState(graphics.unwrap());
        //? } else {
        /* mc.extractWidgetRenderState(graphics.unwrap(), mouseX, mouseY, partialTick); */
        //? }
    }
}
