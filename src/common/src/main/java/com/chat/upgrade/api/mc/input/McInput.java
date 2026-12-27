package com.chat.upgrade.api.mc.input;

import com.mojang.blaze3d.platform.InputConstants;

public final class McInput {
    public static final int MOUSE_BUTTON_LEFT = InputConstants.MOUSE_BUTTON_LEFT;
    public static final int MOUSE_BUTTON_RIGHT = InputConstants.MOUSE_BUTTON_RIGHT;
    public static final int MOUSE_BUTTON_MIDDLE = InputConstants.MOUSE_BUTTON_MIDDLE;
    public static final int PRESS = InputConstants.PRESS;
    public static final int RELEASE = InputConstants.RELEASE;

    public static final int KEY_SPACE = InputConstants.KEY_SPACE;
    public static final int KEY_RETURN = InputConstants.KEY_RETURN;
    public static final int KEY_NUMPADENTER = InputConstants.KEY_NUMPADENTER;
    public static final int KEY_TAB = InputConstants.KEY_TAB;
    public static final int KEY_BACKSPACE = InputConstants.KEY_BACKSPACE;
    public static final int KEY_DELETE = InputConstants.KEY_DELETE;
    public static final int KEY_INSERT = InputConstants.KEY_INSERT;
    public static final int KEY_ESCAPE = InputConstants.KEY_ESCAPE;
    public static final int KEY_UP = InputConstants.KEY_UP;
    public static final int KEY_DOWN = InputConstants.KEY_DOWN;
    public static final int KEY_LEFT = InputConstants.KEY_LEFT;
    public static final int KEY_RIGHT = InputConstants.KEY_RIGHT;
    public static final int KEY_HOME = InputConstants.KEY_HOME;
    public static final int KEY_END = InputConstants.KEY_END;
    public static final int KEY_PAGEUP = InputConstants.KEY_PAGEUP;
    public static final int KEY_PAGEDOWN = InputConstants.KEY_PAGEDOWN;
    public static final int KEY_F1 = InputConstants.KEY_F1;
    public static final int KEY_F13 = InputConstants.KEY_F13;
    public static final int KEY_F24 = InputConstants.KEY_F24;
    public static final int KEY_LSHIFT = InputConstants.KEY_LSHIFT;
    public static final int KEY_RSHIFT = InputConstants.KEY_RSHIFT;
    public static final int KEY_LCONTROL = InputConstants.KEY_LCONTROL;
    public static final int KEY_RCONTROL = InputConstants.KEY_RCONTROL;
    public static final int KEY_LALT = InputConstants.KEY_LALT;
    public static final int KEY_RALT = InputConstants.KEY_RALT;
    //? if >=26.3 {
    public static final int KEY_LGUI = InputConstants.KEY_LGUI;
    public static final int KEY_RGUI = InputConstants.KEY_RGUI;
    //? } else {
    /* public static final int KEY_LGUI = InputConstants.KEY_LSUPER; */
    /* public static final int KEY_RGUI = InputConstants.KEY_RSUPER; */
    //? }

    private McInput() {
    }

    public static String keyDisplayName(int key) {
        //? if >=26.3 {
        return InputConstants.Type.KEYBOARD.getOrCreate(key).getDisplayName().getString();
        //? } else {
        /* return InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString(); */
        //? }
    }
}
