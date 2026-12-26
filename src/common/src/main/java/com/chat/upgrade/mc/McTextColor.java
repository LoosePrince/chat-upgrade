package com.chat.upgrade.mc;

import net.minecraft.network.chat.TextColor;

public final class McTextColor {
    private final TextColor mc;

    private McTextColor(TextColor mc) {
        this.mc = mc;
    }

    public static McTextColor of(TextColor color) {
        return color == null ? null : new McTextColor(color);
    }

    public TextColor unwrap() {
        return mc;
    }

    public int value() {
        return mc.getValue();
    }

    public String name() {
        return mc.serialize();
    }
}
