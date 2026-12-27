package com.chat.upgrade.api.mc.util;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

public final class McSound {
    private final SoundEvent mc;

    private McSound(SoundEvent mc) {
        this.mc = mc;
    }

    public static McSound bell() {
        return new McSound(SoundEvents.NOTE_BLOCK_BELL.value());
    }

    public SoundEvent unwrap() {
        return mc;
    }
}
