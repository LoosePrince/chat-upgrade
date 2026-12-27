package com.chat.upgrade.api.mc.text;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;

public final class McText {
    private final Component mc;

    private McText(Component mc) {
        this.mc = mc;
    }

    public static McText of(Component component) {
        return component == null ? null : new McText(component);
    }

    public static McText fromNullable(Component component) {
        return component == null ? empty() : new McText(component);
    }

    public static McText empty() {
        return new McText(Component.empty());
    }

    public static McText literal(String text) {
        return new McText(Component.literal(text == null ? "" : text));
    }

    public static McText nullToEmpty(String text) {
        return new McText(Component.nullToEmpty(text));
    }

    public static McText translatable(String key, Object... args) {
        Object[] converted = new Object[args == null ? 0 : args.length];
        for (int i = 0; i < converted.length; i++) {
            Object arg = args[i];
            if (arg instanceof McText text) {
                converted[i] = text.unwrap();
            } else if (arg instanceof McFormatting formatting) {
                converted[i] = formatting.unwrap();
            } else if (arg instanceof McClickEvent event) {
                converted[i] = event.unwrap();
            } else if (arg instanceof McHoverEvent event) {
                converted[i] = event.unwrap();
            } else {
                converted[i] = arg;
            }
        }
        return new McText(Component.translatable(key, converted));
    }

    public Component unwrap() {
        return mc;
    }

    public String getString() {
        return mc.getString();
    }

    public McStyle getStyle() {
        return McStyle.of(mc.getStyle());
    }

    public List<McText> getSiblings() {
        List<Component> siblings = mc.getSiblings();
        List<McText> result = new ArrayList<>(siblings.size());
        for (Component sibling : siblings) {
            result.add(McText.of(sibling));
        }
        return result;
    }

    public McText copy() {
        return new McText(mc.copy());
    }

    public McText plainCopy() {
        return new McText(mc.plainCopy());
    }

    public McText append(String text) {
        return append(literal(text));
    }

    public McText append(McText other) {
        if (other == null) {
            return this;
        }
        if (mc instanceof MutableComponent mutable) {
            mutable.append(other.mc);
            return this;
        }
        return new McText(mc.copy().append(other.mc));
    }

    public McText withStyle(McStyle style) {
        if (style == null) {
            return this;
        }
        if (mc instanceof MutableComponent mutable) {
            mutable.withStyle(style.unwrap());
            return this;
        }
        return new McText(mc.copy().withStyle(style.unwrap()));
    }

    public McText withStyle(McFormatting formatting) {
        if (formatting == null) {
            return this;
        }
        if (mc instanceof MutableComponent mutable) {
            mutable.withStyle(formatting.unwrap());
            return this;
        }
        return new McText(mc.copy().withStyle(formatting.unwrap()));
    }

    public McText withStyle(McFormatting... formattings) {
        if (formattings == null || formattings.length == 0) {
            return this;
        }
        net.minecraft.ChatFormatting[] converted = new net.minecraft.ChatFormatting[formattings.length];
        for (int i = 0; i < formattings.length; i++) {
            converted[i] = formattings[i].unwrap();
        }
        if (mc instanceof MutableComponent mutable) {
            mutable.withStyle(converted);
            return this;
        }
        return new McText(mc.copy().withStyle(converted));
    }

    public McText withColor(int color) {
        if (mc instanceof MutableComponent mutable) {
            mutable.withColor(color);
            return this;
        }
        return new McText(mc.copy().withColor(color));
    }

    public McText withColor(McFormatting formatting) {
        if (formatting == null) {
            return this;
        }
        return withStyle(getStyle().withColor(formatting));
    }

    public McText withBold(boolean bold) {
        return withStyle(getStyle().withBold(bold));
    }

    public McText withItalic(boolean italic) {
        return withStyle(getStyle().withItalic(italic));
    }

    public McText withUnderlined(boolean underlined) {
        return withStyle(getStyle().withUnderlined(underlined));
    }

    public McText withStrikethrough(boolean strikethrough) {
        return withStyle(getStyle().withStrikethrough(strikethrough));
    }

    public McText withObfuscated(boolean obfuscated) {
        return withStyle(getStyle().withObfuscated(obfuscated));
    }

    public McText withClickEvent(McClickEvent event) {
        return withStyle(getStyle().withClickEvent(event));
    }

    public McText withHoverEvent(McHoverEvent event) {
        return withStyle(getStyle().withHoverEvent(event));
    }

    public McText withInsertion(String insertion) {
        return withStyle(getStyle().withInsertion(insertion));
    }

    public McText withFont(McFontDescription font) {
        return withStyle(getStyle().withFont(font));
    }

    public McText setStyle(McStyle style) {
        if (style == null) {
            return this;
        }
        if (mc instanceof MutableComponent mutable) {
            mutable.setStyle(style.unwrap());
            return this;
        }
        return new McText(mc.copy().setStyle(style.unwrap()));
    }

    public McFormattedText getVisualOrderText() {
        return McFormattedText.of(mc.getVisualOrderText());
    }

    public boolean isBlank() {
        return mc.getString().isBlank();
    }

    public String translationKey() {
        if (mc.getContents() instanceof TranslatableContents translated) {
            return translated.getKey();
        }
        return null;
    }

    public List<Object> translationArgs() {
        if (!(mc.getContents() instanceof TranslatableContents translated)) {
            return List.of();
        }
        Object[] args = translated.getArgs();
        List<Object> result = new ArrayList<>(args.length);
        for (Object arg : args) {
            if (arg instanceof Component component) {
                result.add(McText.of(component));
            } else {
                result.add(arg);
            }
        }
        return result;
    }

    public <T> Optional<T> visit(McStyledVisitor<T> visitor, McStyle inherited) {
        McStyle base = inherited == null ? McStyle.EMPTY : inherited;
        //? if >=26.4 {
        return mc.visitUnbounded((style, text) -> visitor.accept(McStyle.of(style), text), base.unwrap());
        //? } else {
        /* return mc.visit((style, text) -> visitor.accept(McStyle.of(style), text), base.unwrap()); */
        //? }
    }

    public <T> Optional<T> visit(McContentVisitor<T> visitor) {
        //? if >=26.4 {
        return mc.visitUnbounded(visitor::accept);
        //? } else {
        /* return mc.visit(visitor::accept); */
        //? }
    }

    @FunctionalInterface
    public interface McStyledVisitor<T> {
        Optional<T> accept(McStyle style, String text);
    }

    @FunctionalInterface
    public interface McContentVisitor<T> {
        Optional<T> accept(String text);
    }

    @Override
    public String toString() {
        return mc.getString();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof McText text && mc.equals(text.mc);
    }

    @Override
    public int hashCode() {
        return mc.hashCode();
    }
}
