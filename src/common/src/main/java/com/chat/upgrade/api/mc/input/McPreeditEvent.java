package com.chat.upgrade.api.mc.input;

import java.util.List;

import net.minecraft.client.input.PreeditEvent;

public final class McPreeditEvent {
    private final PreeditEvent mc;

    private McPreeditEvent(PreeditEvent mc) {
        this.mc = mc;
    }

    public static McPreeditEvent of(PreeditEvent event) {
        return event == null ? null : new McPreeditEvent(event);
    }

    public PreeditEvent unwrap() {
        return mc;
    }

    public String fullText() {
        return mc.fullText();
    }

    public int caretPosition() {
        return mc.caretPosition();
    }

    public List<String> blocks() {
        return mc.blocks();
    }

    public int focusedBlock() {
        return mc.focusedBlock();
    }
}
