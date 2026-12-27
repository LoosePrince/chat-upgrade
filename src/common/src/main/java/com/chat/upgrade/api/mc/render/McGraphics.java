package com.chat.upgrade.api.mc.render;

import com.chat.upgrade.api.mc.client.McResourceId;
import com.chat.upgrade.api.mc.client.McWindow;
import com.chat.upgrade.api.mc.input.McCursor;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.text.McFormattedText;
import com.chat.upgrade.api.mc.text.McText;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;

public final class McGraphics {
    private final GuiGraphicsExtractor mc;

    private McGraphics(GuiGraphicsExtractor mc) {
        this.mc = mc;
    }

    public static McGraphics of(GuiGraphicsExtractor graphics) {
        return graphics == null ? null : new McGraphics(graphics);
    }

    public GuiGraphicsExtractor unwrap() {
        return mc;
    }

    public int guiWidth() {
        return mc.guiWidth();
    }

    public int guiHeight() {
        return mc.guiHeight();
    }

    public int mouseX() {
        //? if >=26.4 {
        return mc.mouseX();
        //? } else {
        /* return 0; */
        //? }
    }

    public int mouseY() {
        //? if >=26.4 {
        return mc.mouseY();
        //? } else {
        /* return 0; */
        //? }
    }

    public float partialTicks() {
        //? if >=26.4 {
        return mc.partialTicks();
        //? } else {
        /* return 1.0F; */
        //? }
    }

    public McPose pose() {
        return new McPose(mc.pose());
    }

    public void fill(int x1, int y1, int x2, int y2, int color) {
        mc.fill(x1, y1, x2, y2, color);
    }

    public void fillGradient(int x1, int y1, int x2, int y2, int colorFrom, int colorTo) {
        mc.fillGradient(x1, y1, x2, y2, colorFrom, colorTo);
    }

    public void outline(int x, int y, int width, int height, int color) {
        mc.outline(x, y, width, height, color);
    }

    public void horizontalLine(int x1, int x2, int y, int color) {
        mc.horizontalLine(x1, x2, y, color);
    }

    public void verticalLine(int x, int y1, int y2, int color) {
        mc.verticalLine(x, y1, y2, color);
    }

    public void enableScissor(int x1, int y1, int x2, int y2) {
        mc.enableScissor(x1, y1, x2, y2);
    }

    public void disableScissor() {
        mc.disableScissor();
    }

    public boolean containsPointInScissor(int x, int y) {
        return mc.containsPointInScissor(x, y);
    }

    public void text(McFont font, String text, int x, int y, int color) {
        mc.text(font.unwrap(), text, x, y, color);
    }

    public void text(McFont font, String text, int x, int y, int color, boolean shadow) {
        mc.text(font.unwrap(), text, x, y, color, shadow);
    }

    public void text(McFont font, McText text, int x, int y, int color) {
        mc.text(font.unwrap(), text.unwrap(), x, y, color);
    }

    public void text(McFont font, McText text, int x, int y, int color, boolean shadow) {
        mc.text(font.unwrap(), text.unwrap(), x, y, color, shadow);
    }

    public void text(McFont font, McFormattedText text, int x, int y, int color) {
        mc.text(font.unwrap(), text.unwrap(), x, y, color);
    }

    public void text(McFont font, McFormattedText text, int x, int y, int color, boolean shadow) {
        mc.text(font.unwrap(), text.unwrap(), x, y, color, shadow);
    }

    public void centeredText(McFont font, String text, int x, int y, int color) {
        mc.centeredText(font.unwrap(), text, x, y, color);
    }

    public void centeredText(McFont font, McText text, int x, int y, int color) {
        mc.centeredText(font.unwrap(), text.unwrap(), x, y, color);
    }

    public void centeredText(McFont font, McFormattedText text, int x, int y, int color) {
        mc.centeredText(font.unwrap(), text.unwrap(), x, y, color);
    }

    public int textWithWordWrap(McFont font, McText text, int x, int y, int width, int color) {
        //? if >=26.3 {
        return mc.textWithWordWrap(font.unwrap(), text.unwrap(), x, y, width, color);
        //? } else {
        /* mc.textWithWordWrap(font.unwrap(), text.unwrap(), x, y, width, color); */
        /* return 0; */
        //? }
    }

    public void textWithBackdrop(McFont font, McText text, int x, int y, int width, int color) {
        mc.textWithBackdrop(font.unwrap(), text.unwrap(), x, y, width, color);
    }

    public void textHighlight(int x1, int y1, int x2, int y2, boolean invert) {
        mc.textHighlight(x1, y1, x2, y2, invert);
    }

    public void blit(
            McPipeline pipeline,
            McResourceId texture,
            int x,
            int y,
            float u,
            float v,
            int width,
            int height,
            int textureWidth,
            int textureHeight,
            int color) {
        mc.blit(
                pipeline.unwrap(),
                texture.unwrap(),
                x, y, u, v, width, height, textureWidth, textureHeight, color);
    }

    public void blit(
            McPipeline pipeline,
            McResourceId texture,
            int x,
            int y,
            float u,
            float v,
            int width,
            int height,
            int uWidth,
            int vHeight,
            int textureWidth,
            int textureHeight,
            int color) {
        mc.blit(
                pipeline.unwrap(),
                texture.unwrap(),
                x, y, u, v, width, height, uWidth, vHeight, textureWidth, textureHeight, color);
    }

    public void blit(
            McResourceId texture,
            int x,
            int y,
            int width,
            int height,
            float u,
            float v,
            float uWidth,
            float vHeight) {
        mc.blit(texture.unwrap(), x, y, width, height, u, v, uWidth, vHeight);
    }

    public void blitSprite(McPipeline pipeline, McResourceId texture, int x, int y, int width, int height) {
        mc.blitSprite(pipeline.unwrap(), texture.unwrap(), x, y, width, height);
    }

    public void setTooltipForNextFrame(McText text, int x, int y) {
        mc.setTooltipForNextFrame(text.unwrap(), x, y);
    }

    public void setTooltipForNextFrame(McFont font, McText text, int x, int y) {
        mc.setTooltipForNextFrame(font.unwrap(), text.unwrap(), x, y);
    }

    public void setTooltipForNextFrame(McFont font, List<McFormattedText> lines, int x, int y) {
        List<FormattedCharSequence> converted = new ArrayList<>(lines.size());
        for (McFormattedText line : lines) {
            converted.add(line.unwrap());
        }
        mc.setTooltipForNextFrame(font.unwrap(), converted, x, y);
    }

    public void requestCursor(McCursor cursor) {
        mc.requestCursor(cursor.unwrap());
    }

    public void applyCursor(McWindow window) {
        mc.applyCursor(window.unwrap());
    }
}
