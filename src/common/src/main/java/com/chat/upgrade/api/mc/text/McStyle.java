package com.chat.upgrade.api.mc.text;

import net.minecraft.network.chat.Style;

public final class McStyle {
    public static final McStyle EMPTY = new McStyle(Style.EMPTY);

    private final Style mc;

    private McStyle(Style mc) {
        this.mc = mc;
    }

    public static McStyle of(Style style) {
        return style == null ? EMPTY : new McStyle(style);
    }

    public Style unwrap() {
        return mc;
    }

    public boolean isEmpty() {
        return mc.isEmpty();
    }

    public McTextColor getColor() {
        return McTextColor.of(mc.getColor());
    }

    public boolean isBold() {
        return mc.isBold();
    }

    public boolean isItalic() {
        return mc.isItalic();
    }

    public boolean isUnderlined() {
        return mc.isUnderlined();
    }

    public boolean isStrikethrough() {
        return mc.isStrikethrough();
    }

    public boolean isObfuscated() {
        return mc.isObfuscated();
    }

    public McClickEvent getClickEvent() {
        return McClickEvent.of(mc.getClickEvent());
    }

    public McHoverEvent getHoverEvent() {
        return McHoverEvent.of(mc.getHoverEvent());
    }

    public String getInsertion() {
        return mc.getInsertion();
    }

    public McStyle withColor(int color) {
        return new McStyle(mc.withColor(color));
    }

    public McStyle withColor(McFormatting formatting) {
        return new McStyle(mc.withColor(formatting.unwrap()));
    }

    public McStyle withBold(Boolean bold) {
        return new McStyle(mc.withBold(bold));
    }

    public McStyle withItalic(Boolean italic) {
        return new McStyle(mc.withItalic(italic));
    }

    public McStyle withUnderlined(Boolean underlined) {
        return new McStyle(mc.withUnderlined(underlined));
    }

    public McStyle withStrikethrough(Boolean strikethrough) {
        return new McStyle(mc.withStrikethrough(strikethrough));
    }

    public McStyle withObfuscated(Boolean obfuscated) {
        return new McStyle(mc.withObfuscated(obfuscated));
    }

    public McStyle withClickEvent(McClickEvent event) {
        return new McStyle(mc.withClickEvent(event == null ? null : event.unwrap()));
    }

    public McStyle withHoverEvent(McHoverEvent event) {
        return new McStyle(mc.withHoverEvent(event == null ? null : event.unwrap()));
    }

    public McStyle withInsertion(String insertion) {
        return new McStyle(mc.withInsertion(insertion));
    }

    public McStyle withFont(McFontDescription font) {
        return new McStyle(mc.withFont(font == null ? null : font.unwrap()));
    }

    public McStyle applyTo(McStyle other) {
        return new McStyle(mc.applyTo(other == null ? Style.EMPTY : other.mc));
    }

    public McStyle applyFormat(McFormatting formatting) {
        return new McStyle(mc.applyFormat(formatting.unwrap()));
    }
}
