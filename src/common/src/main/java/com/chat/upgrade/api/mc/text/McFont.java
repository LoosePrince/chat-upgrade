package com.chat.upgrade.api.mc.text;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;

public final class McFont {
    private final Font mc;

    private McFont(Font mc) {
        this.mc = mc;
    }

    public static McFont of(Font font) {
        return font == null ? null : new McFont(font);
    }

    public Font unwrap() {
        return mc;
    }

    public int lineHeight() {
        return mc.lineHeight;
    }

    public int width(String text) {
        return mc.width(text == null ? "" : text);
    }

    public int width(McText text) {
        return mc.width(text == null ? McText.empty().unwrap() : text.unwrap());
    }

    public int width(McFormattedText text) {
        return mc.width(text == null ? McFormattedText.EMPTY.unwrap() : text.unwrap());
    }

    public String plainSubstrByWidth(String text, int width) {
        return mc.plainSubstrByWidth(text, width);
    }

    public List<McFormattedText> split(McText text, int width) {
        List<FormattedCharSequence> lines = mc.split(text == null ? McText.empty().unwrap() : text.unwrap(), width);
        List<McFormattedText> result = new ArrayList<>(lines.size());
        for (FormattedCharSequence line : lines) {
            result.add(McFormattedText.of(line));
        }
        return result;
    }
}
