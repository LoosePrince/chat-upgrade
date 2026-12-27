package com.chat.upgrade.api.mc.input;

import net.minecraft.client.input.MouseButtonEvent;

public final class McMouseEvent {
    private final MouseButtonEvent mc;

    private McMouseEvent(MouseButtonEvent mc) {
        this.mc = mc;
    }

    public static McMouseEvent of(MouseButtonEvent event) {
        return event == null ? null : new McMouseEvent(event);
    }

    public MouseButtonEvent unwrap() {
        return mc;
    }

    public double x() {
        return mc.x();
    }

    public double y() {
        return mc.y();
    }

    public int button() {
        return mc.button();
    }

    public int modifiers() {
        return mc.modifiers();
    }

    public boolean isLeftMouse() {
        return mc.button() == McInput.MOUSE_BUTTON_LEFT;
    }

    public boolean isRightMouse() {
        return mc.button() == McInput.MOUSE_BUTTON_RIGHT;
    }

    public boolean isMiddleMouse() {
        return mc.button() == McInput.MOUSE_BUTTON_MIDDLE;
    }
}
