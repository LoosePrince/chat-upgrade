package com.chat.upgrade.client.media.audio;

import java.util.Locale;

import com.mojang.blaze3d.platform.InputConstants;

/** Normalizes persisted key codes and provides stable labels for UI hints. */
public final class VoiceShortcutKey {
    public static final int UNBOUND = -1;

    private VoiceShortcutKey() {
    }

    public static boolean isBindable(int key) {
        if (key <= 0) {
            return false;
        }
        if (key == InputConstants.KEY_LSHIFT
                || key == InputConstants.KEY_RSHIFT
                || key == InputConstants.KEY_LCONTROL
                || key == InputConstants.KEY_RCONTROL
                || key == InputConstants.KEY_LALT
                || key == InputConstants.KEY_RALT) {
            return false;
        }
        //? if >=26.3 {
        if (key == InputConstants.KEY_LGUI || key == InputConstants.KEY_RGUI) {
            return false;
        }
        //? } else {
        /* if (key == 343 || key == 347) { */
            /* return false; */
        /* } */
        //? }
        //? if >=26.3 {
        return key <= 512;
        //? } else {
        /* return key >= InputConstants.KEY_SPACE && key <= 348; */
        //? }
    }

    public static String label(int key) {
        String named = switch (key) {
            case InputConstants.KEY_SPACE -> "Space";
            case InputConstants.KEY_RETURN -> "Enter";
            case InputConstants.KEY_TAB -> "Tab";
            case InputConstants.KEY_BACKSPACE -> "Backspace";
            case InputConstants.KEY_DELETE -> "Delete";
            case InputConstants.KEY_INSERT -> "Insert";
            case InputConstants.KEY_ESCAPE -> "Esc";
            case InputConstants.KEY_UP -> "↑";
            case InputConstants.KEY_DOWN -> "↓";
            case InputConstants.KEY_LEFT -> "←";
            case InputConstants.KEY_RIGHT -> "→";
            case InputConstants.KEY_HOME -> "Home";
            case InputConstants.KEY_END -> "End";
            case InputConstants.KEY_PAGEUP -> "Page Up";
            case InputConstants.KEY_PAGEDOWN -> "Page Down";
            default -> null;
        };
        if (named != null) {
            return named;
        }
        //? if >=26.3 {
        if (key >= InputConstants.KEY_F1 && key <= InputConstants.KEY_F1 + 11) {
            return "F" + (key - InputConstants.KEY_F1 + 1);
        }
        if (key >= InputConstants.KEY_F13 && key <= InputConstants.KEY_F24) {
            return "F" + (key - InputConstants.KEY_F13 + 13);
        }
        //? } else {
         /* if (key >= InputConstants.KEY_F1 && key <= InputConstants.KEY_F1 + 24) { */
            /* return "F" + (key - InputConstants.KEY_F1 + 1); */
        /* } */
        //? }
        String name = displayName(key);
        if (name != null && !name.isBlank() && !name.startsWith("key.keyboard.")) {
            return name.length() == 1 ? name.toUpperCase(Locale.ROOT) : name;
        }
        return "Key " + key;
    }

    private static String displayName(int key) {
        //? if >=26.3 {
        return InputConstants.Type.KEYBOARD.getOrCreate(key).getDisplayName().getString();
        //? } else {
        /* return InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString(); */
        //? }
    }
}
