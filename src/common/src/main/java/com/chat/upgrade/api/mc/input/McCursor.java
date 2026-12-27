package com.chat.upgrade.api.mc.input;

import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;

public final class McCursor {
    private final CursorType mc;

    private McCursor(CursorType mc) {
        this.mc = mc;
    }

    public static McCursor pointingHand() {
        return new McCursor(CursorTypes.POINTING_HAND);
    }

    public CursorType unwrap() {
        return mc;
    }
}
