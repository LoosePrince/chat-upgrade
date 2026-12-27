package com.chat.upgrade.api.mc.client;

import com.mojang.blaze3d.platform.Window;

public final class McWindow {
    private final Window mc;

    private McWindow(Window mc) {
        this.mc = mc;
    }

    public static McWindow of(Window window) {
        return window == null ? null : new McWindow(window);
    }

    public Window unwrap() {
        return mc;
    }

    public int guiScaledWidth() {
        return mc.getGuiScaledWidth();
    }

    public int guiScaledHeight() {
        return mc.getGuiScaledHeight();
    }

    public int width() {
        return mc.getWidth();
    }

    public int height() {
        return mc.getHeight();
    }

    public long handle() {
        return mc.handle();
    }
}
