package com.chat.upgrade.feature.chat;

import com.chat.upgrade.ChatUpgrade;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.text.McFontDescription;
import com.chat.upgrade.api.mc.text.McFormattedText;
import com.chat.upgrade.api.mc.client.McResourceId;
import com.chat.upgrade.api.mc.text.McStyle;

/**
 * Defines the native text slot occupied by one inline emoji. The slot uses a
 * dedicated space glyph so wrapping, text drawing and overlay geometry share
 * one advance independent of the active text font.
 */
public final class InlineEmojiLayout {
    private static final int SLOT_CODE_POINT = 0xE000;
    private static final String SLOT_TEXT = new String(Character.toChars(SLOT_CODE_POINT));
    private static final String SLOT_INSERTION = "chatupgrade:inline-emoji-slot";
    private static final int SLOT_ADVANCE_PX = 9;
    private static final int SIDE_GAP_PX = 1;
    private static final int ICON_SIZE_PX = SLOT_ADVANCE_PX - SIDE_GAP_PX * 2;
    private static final McFontDescription SLOT_FONT = McFontDescription.resource(
            McResourceId.of(ChatUpgrade.MOD_ID, "inline_emoji_slot"));

    private InlineEmojiLayout() {
    }

    public record Placement(int x, int y, int size) {
    }

    public static String slotText() {
        return SLOT_TEXT;
    }

    public static McStyle slotStyle(McStyle source) {
        McStyle base = source == null ? McStyle.EMPTY : source;
        return base
                .withInsertion(SLOT_INSERTION)
                .withFont(SLOT_FONT)
                .withBold(false)
                .withItalic(false)
                .withUnderlined(false)
                .withStrikethrough(false)
                .withObfuscated(false);
    }

    public static boolean isSlot(int codePoint, McStyle style) {
        return codePoint == SLOT_CODE_POINT
                && style != null
                && SLOT_INSERTION.equals(style.getInsertion());
    }

    public static Placement place(
            McFont font,
            McFormattedText line,
            int charIndex,
            int textX,
            int textY) {
        int slotX = textX + prefixWidth(font, line, charIndex);
        return new Placement(
                slotX + SIDE_GAP_PX,
                textY + SIDE_GAP_PX,
                ICON_SIZE_PX);
    }

    public static int prefixWidth(McFont font, McFormattedText line, int charIndex) {
        if (font == null || line == null || charIndex <= 0) {
            return 0;
        }
        int targetIndex = Math.min(charIndex, utf16Length(line));
        return font.width(prefix(line, targetIndex));
    }

    private static McFormattedText prefix(McFormattedText line, int targetIndex) {
        return McFormattedText.fromSequence(sink -> {
            int[] logicalIndex = new int[] { 0 };
            return line.accept((index, style, codePoint) -> {
                if (logicalIndex[0] >= targetIndex) {
                    return false;
                }
                int charCount = Character.charCount(codePoint);
                if (logicalIndex[0] + charCount > targetIndex) {
                    return false;
                }
                logicalIndex[0] += charCount;
                return sink.accept(index, style, codePoint) && logicalIndex[0] < targetIndex;
            });
        });
    }

    private static int utf16Length(McFormattedText line) {
        int[] length = new int[] { 0 };
        line.accept((index, style, codePoint) -> {
            length[0] += Character.charCount(codePoint);
            return true;
        });
        return length[0];
    }
}
