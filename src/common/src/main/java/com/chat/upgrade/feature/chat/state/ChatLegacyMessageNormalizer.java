package com.chat.upgrade.feature.chat.state;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.feature.chat.InlineEmojiSlot;
import com.chat.upgrade.api.mc.text.McStyle;
import com.chat.upgrade.api.mc.text.McText;

public final class ChatLegacyMessageNormalizer {
    private static final Pattern PLAYER_PREFIX = Pattern.compile("^\\s*<([^>]{1,64})>\\s*");

    private ChatLegacyMessageNormalizer() {
    }

    public static Normalized normalize(
            @Nullable McText component,
            @Nullable List<InlineEmojiSlot> inlineEmojiSlots,
            @Nullable ChatMessageKind kind) {
        McText safeComponent = component == null ? McText.empty() : component;
        List<InlineEmojiSlot> safeSlots = List.copyOf(inlineEmojiSlots == null ? List.of() : inlineEmojiSlots);
        if (kind == null || !kind.playerAuthored()) {
            return new Normalized("", safeComponent, safeSlots);
        }
        Matcher matcher = PLAYER_PREFIX.matcher(safeComponent.getString());
        if (!matcher.find()) {
            return new Normalized("", safeComponent, safeSlots);
        }
        int bodyStart = matcher.end();
        return new Normalized(
                matcher.group(1).strip(),
                sliceFrom(safeComponent, bodyStart),
                shiftSlots(safeSlots, bodyStart));
    }

    public static String inferAuthorName(@Nullable McText component) {
        if (component == null) {
            return "";
        }
        Matcher matcher = PLAYER_PREFIX.matcher(component.getString());
        return matcher.find() ? matcher.group(1).strip() : "";
    }

    private static McText sliceFrom(McText component, int from) {
        List<StyledRun> runs = collectStyledRuns(component, McStyle.EMPTY);
        if (runs.isEmpty()) {
            String text = component.getString();
            return McText.literal(text.substring(Math.min(from, text.length())))
                    .withStyle(component.getStyle());
        }
        McText body = McText.empty().withStyle(component.getStyle());
        int cursor = 0;
        for (StyledRun run : runs) {
            int runEnd = cursor + run.text().length();
            if (runEnd > from) {
                int localStart = Math.max(0, from - cursor);
                append(body, run.style(), run.text().substring(localStart));
            }
            cursor = runEnd;
        }
        return body;
    }

    private static List<InlineEmojiSlot> shiftSlots(List<InlineEmojiSlot> slots, int removedChars) {
        return slots.stream()
                .filter(slot -> slot.charIndex() >= removedChars)
                .map(slot -> new InlineEmojiSlot(
                        slot.charIndex() - removedChars,
                        slot.iconUrl(),
                        slot.token()))
                .toList();
    }

    private static List<StyledRun> collectStyledRuns(McText component, McStyle inherited) {
        List<StyledRun> runs = new ArrayList<>();
        collectStyledRunsInto(component, inherited, runs);
        return runs;
    }

    private static void collectStyledRunsInto(McText component, McStyle inherited, List<StyledRun> runs) {
        McStyle effective = inherited.applyTo(component.getStyle());
        component.visit((style, text) -> {
            if (!text.isEmpty()) {
                runs.add(new StyledRun(effective.applyTo(style), text));
            }
            return Optional.empty();
        }, effective);
        for (McText sibling : component.getSiblings()) {
            collectStyledRunsInto(sibling, effective, runs);
        }
    }

    private static void append(McText target, McStyle style, String text) {
        if (text.isEmpty()) {
            return;
        }
        McText fragment = McText.literal(text);
        if (!style.isEmpty()) {
            fragment.setStyle(style);
        }
        target.append(fragment);
    }

    public record Normalized(
            String authorName,
            McText body,
            List<InlineEmojiSlot> inlineEmojiSlots) {
        public Normalized {
            authorName = authorName == null ? "" : authorName.strip();
            body = body == null ? McText.empty() : body;
            inlineEmojiSlots = List.copyOf(inlineEmojiSlots == null ? List.of() : inlineEmojiSlots);
        }
    }

    private record StyledRun(McStyle style, String text) {
    }
}
