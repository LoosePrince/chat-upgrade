package com.chat.upgrade.feature.media.image;

import com.chat.upgrade.api.mc.render.McImage;

/**
 * Multi-frame image decode for chat preview (GIF / WebP / APNG).
 */
public record AnimatedDecodeResult(McImage[] frames, int[] delayMs) {}
