package com.chat.upgrade.feature.chat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

import com.chat.upgrade.api.mc.text.McFormattedText;

public final class InlineEmojiCoordinator {
    private static final ThreadLocal<ArrayDeque<InlineEmojiSlot>> PENDING_SLOTS = ThreadLocal
            .withInitial(ArrayDeque::new);

    private InlineEmojiCoordinator() {
    }

    public static void setPendingSlots(List<InlineEmojiSlot> slots) {
        ArrayDeque<InlineEmojiSlot> queue = PENDING_SLOTS.get();
        queue.clear();
        queue.addAll(slots);
    }

    public static void clearPendingSlots() {
        PENDING_SLOTS.get().clear();
    }

    public static List<InlineEmojiSlot> consumeForLine(McFormattedText lineContent) {
        return consumeForLine(lineContent, PENDING_SLOTS.get());
    }

    public static List<InlineEmojiSlot> consumeForLine(
            McFormattedText lineContent,
            Deque<InlineEmojiSlot> queue) {
        List<Integer> placeholderIndexes = findPlaceholderIndexes(lineContent);
        if (placeholderIndexes.isEmpty() || queue == null || queue.isEmpty()) {
            return List.of();
        }
        List<InlineEmojiSlot> out = new ArrayList<>();
        for (int idx : placeholderIndexes) {
            InlineEmojiSlot next = queue.pollFirst();
            if (next == null) {
                break;
            }
            out.add(new InlineEmojiSlot(idx, next.iconUrl(), next.token()));
        }
        return out.isEmpty() ? List.of() : Collections.unmodifiableList(out);
    }

    private static List<Integer> findPlaceholderIndexes(McFormattedText seq) {
        List<Integer> out = new ArrayList<>();
        final int[] logicalIndex = new int[] { 0 };
        seq.accept((index, style, codePoint) -> {
            if (InlineEmojiLayout.isSlot(codePoint, style)) {
                out.add(logicalIndex[0]);
            }
            logicalIndex[0] += Character.charCount(codePoint);
            return true;
        });
        return out;
    }
}
