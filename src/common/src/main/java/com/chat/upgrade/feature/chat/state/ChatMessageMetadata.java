package com.chat.upgrade.feature.chat.state;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ConcurrentHashMap;

/** Stable nickname/time metadata shared by layout measurement and rendering. */
public final class ChatMessageMetadata {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm")
            .withZone(ZoneId.systemDefault());
    private static final ConcurrentHashMap<Long, String> TIMESTAMP_CACHE = new ConcurrentHashMap<>();

    private ChatMessageMetadata() {
    }

    public static String author(ChatTimelineProjection timeline) {
        if (timeline == null || !timeline.kind().playerAuthored()) {
            return "";
        }
        return timeline.author().visibleName();
    }

    public static String timestamp(ChatTimelineProjection timeline) {
        if (timeline == null || timeline.message().serverTimestampMs() <= 0L) {
            return "";
        }
        long timestampMs = timeline.message().serverTimestampMs();
        String cached = TIMESTAMP_CACHE.get(timestampMs);
        if (cached != null) {
            return cached;
        }
        String formatted = TIME.format(Instant.ofEpochMilli(timestampMs));
        if (TIMESTAMP_CACHE.size() >= 512) {
            TIMESTAMP_CACHE.clear();
        }
        TIMESTAMP_CACHE.put(timestampMs, formatted);
        return formatted;
    }

    public static String label(ChatTimelineProjection timeline) {
        String author = author(timeline);
        String timestamp = timestamp(timeline);
        if (author.isBlank()) {
            return timestamp;
        }
        return timestamp.isBlank() ? author : author + " · " + timestamp;
    }
}