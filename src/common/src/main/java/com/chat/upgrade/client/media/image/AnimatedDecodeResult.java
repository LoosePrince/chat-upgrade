package com.chat.upgrade.client.media.image;
import com.chat.upgrade.mc.McImage;

/**
 * Multi-frame image decode for chat preview (GIF / WebP / APNG).
 */
public record AnimatedDecodeResult(McImage[] frames, int[] delayMs) {}
