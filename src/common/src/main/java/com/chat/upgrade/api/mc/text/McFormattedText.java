package com.chat.upgrade.api.mc.text;

import java.util.List;

import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;

public final class McFormattedText {
    public static final McFormattedText EMPTY = new McFormattedText(FormattedCharSequence.EMPTY);

    private final FormattedCharSequence mc;

    private McFormattedText(FormattedCharSequence mc) {
        this.mc = mc;
    }

    public static McFormattedText of(FormattedCharSequence sequence) {
        return sequence == null ? EMPTY : new McFormattedText(sequence);
    }

    public static McFormattedText fromSequence(McFormattedSequence sequence) {
        if (sequence == null) {
            return EMPTY;
        }
        return new McFormattedText((FormattedCharSink sink) ->
                sequence.accept((index, style, codePoint) ->
                        sink.accept(index, style == null ? McStyle.EMPTY.unwrap() : style.unwrap(), codePoint)));
    }

    public static McFormattedText fromString(String text, McStyle style) {
        return new McFormattedText(FormattedCharSequence.forward(
                text == null ? "" : text,
                style == null ? McStyle.EMPTY.unwrap() : style.unwrap()));
    }

    public static McFormattedText codepoint(int codePoint, McStyle style) {
        return new McFormattedText(FormattedCharSequence.codepoint(
                codePoint,
                style == null ? McStyle.EMPTY.unwrap() : style.unwrap()));
    }

    public static McFormattedText composite(List<McFormattedText> parts) {
        if (parts == null || parts.isEmpty()) {
            return EMPTY;
        }
        List<FormattedCharSequence> sequences = parts.stream().map(McFormattedText::unwrap).toList();
        return new McFormattedText(FormattedCharSequence.composite(sequences));
    }

    public FormattedCharSequence unwrap() {
        return mc;
    }

    public boolean accept(McFormattedSink sink) {
        return mc.accept((index, style, codePoint) -> sink.accept(index, McStyle.of(style), codePoint));
    }
}
