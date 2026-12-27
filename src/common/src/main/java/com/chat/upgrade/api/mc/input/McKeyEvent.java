package com.chat.upgrade.api.mc.input;

import net.minecraft.client.input.KeyEvent;

public final class McKeyEvent {
    private final KeyEvent mc;

    private McKeyEvent(KeyEvent mc) {
        this.mc = mc;
    }

    public static McKeyEvent of(KeyEvent event) {
        return event == null ? null : new McKeyEvent(event);
    }

    public KeyEvent unwrap() {
        return mc;
    }

    public int key() {
        return mc.key();
    }

    public int keycode() {
        //? if >=26.3 {
        return mc.keycode();
        //? } else {
        /* return mc.key(); */
        //? }
    }

    public int modifiers() {
        return mc.modifiers();
    }

    public boolean repeat() {
        //? if >=26.4 {
        return mc.repeat();
        //? } else {
        /* return false; */
        //? }
    }

    public int input() {
        return mc.input();
    }

    public boolean isEscape() {
        return mc.isEscape();
    }
}
