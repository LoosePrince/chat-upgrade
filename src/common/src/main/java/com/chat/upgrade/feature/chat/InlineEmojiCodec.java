package com.chat.upgrade.feature.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.chat.upgrade.feature.emoji.TwikooOwoRegistry;

import com.chat.upgrade.api.mc.text.McText;
import com.chat.upgrade.api.mc.text.McStyle;

public final class InlineEmojiCodec {
    private static final Pattern INLINE_EMOJI = Pattern.compile("\\[:([^\\]\\r\\n]+)]");
    private static final String UNKNOWN_EMOJI_TEXT = "[未知表情]";

    private InlineEmojiCodec() {
    }

    public record DecodedEmoji(McText modified, List<InlineEmojiSlot> slots) {
        public boolean hasSlots() {
            return slots != null && !slots.isEmpty();
        }
    }

    public static DecodedEmoji decodeIncoming(McText original) {
        List<StyledRun> runs = collectStyledRuns(original, McStyle.EMPTY);
        if (runs.isEmpty()) {
            return new DecodedEmoji(original, List.of());
        }

        StringBuilder joined = new StringBuilder();
        for (StyledRun run : runs) {
            joined.append(run.text);
        }
        String fullText = joined.toString();
        Matcher matcher = INLINE_EMOJI.matcher(fullText);
        if (!matcher.find()) {
            return new DecodedEmoji(original, List.of());
        }

        McText out = McText.empty().withStyle(original.getStyle());
        List<InlineEmojiSlot> slots = new ArrayList<>();
        int sourceCursor = 0;
        int outputCharIndex = 0;

        do {
            int start = matcher.start();
            int end = matcher.end();
            String token = matcher.group(1);
            String icon = TwikooOwoRegistry.resolveIconByToken(token);

            outputCharIndex += appendOriginalRange(out, runs, sourceCursor, start);
            if (icon == null || icon.isBlank()) {
                appendStyledText(out, styleAt(runs, fullText.length(), start), UNKNOWN_EMOJI_TEXT);
                outputCharIndex += UNKNOWN_EMOJI_TEXT.length();
            } else {
                McStyle markerStyle = InlineEmojiLayout.slotStyle(styleAt(runs, fullText.length(), start));
                appendStyledText(out, markerStyle, InlineEmojiLayout.slotText());
                slots.add(new InlineEmojiSlot(outputCharIndex, icon, token));
                outputCharIndex += InlineEmojiLayout.slotText().length();
            }
            sourceCursor = end;
        } while (matcher.find());

        appendOriginalRange(out, runs, sourceCursor, fullText.length());
        return new DecodedEmoji(out, slots.isEmpty() ? List.of() : List.copyOf(slots));
    }

    private static int appendOriginalRange(
            McText out,
            List<StyledRun> runs,
            int from,
            int to) {
        if (from >= to) {
            return 0;
        }
        int written = 0;
        int g = 0;
        for (StyledRun run : runs) {
            int runStart = g;
            int runEnd = g + run.text.length();
            g = runEnd;
            if (runEnd <= from || runStart >= to) {
                continue;
            }
            int localStart = Math.max(from, runStart) - runStart;
            int localEnd = Math.min(to, runEnd) - runStart;
            if (localEnd <= localStart) {
                continue;
            }
            String fragment = run.text.substring(localStart, localEnd);
            appendStyledText(out, run.style, fragment);
            written += fragment.length();
        }
        return written;
    }

    private static void appendStyledText(McText out, McStyle style, String fragment) {
        if (fragment.isEmpty()) {
            return;
        }
        McText bit = McText.literal(fragment);
        if (!style.isEmpty()) {
            bit.setStyle(style);
        }
        out.append(bit);
    }

    private static McStyle styleAt(List<StyledRun> runs, int fullLength, int index) {
        int clamped = Math.max(0, Math.min(index, Math.max(0, fullLength - 1)));
        int g = 0;
        for (StyledRun run : runs) {
            int runEnd = g + run.text.length();
            if (clamped < runEnd) {
                return run.style;
            }
            g = runEnd;
        }
        return McStyle.EMPTY;
    }

    private record StyledRun(McStyle style, String text) {
    }

    private static List<StyledRun> collectStyledRuns(McText c, McStyle inherited) {
        List<StyledRun> out = new ArrayList<>();
        collectStyledRunsInto(c, inherited, out);
        return out;
    }

    private static void collectStyledRunsInto(McText c, McStyle inherited, List<StyledRun> out) {
        McStyle here = inherited.applyTo(c.getStyle());
        c.visit( (st, text) -> {
            if (!text.isEmpty()) {
                out.add(new StyledRun(here.applyTo(st), text));
            }
            return Optional.empty();
        }, here);
        for (McText sibling : c.getSiblings()) {
            collectStyledRunsInto(sibling, here, out);
        }
    }
}
