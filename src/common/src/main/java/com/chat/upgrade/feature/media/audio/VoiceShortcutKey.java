package com.chat.upgrade.feature.media.audio;

import java.util.Locale;

import com.chat.upgrade.api.mc.input.McInput;

/** Normalizes persisted key codes and provides stable labels for UI hints. */
public final class VoiceShortcutKey {
    public static final int UNBOUND = -1;

    private VoiceShortcutKey() {
    }

    public static boolean isBindable(int key) {
        if (key <= 0) {
            return false;
        }
        if (key == McInput.KEY_LSHIFT
                || key == McInput.KEY_RSHIFT
                || key == McInput.KEY_LCONTROL
                || key == McInput.KEY_RCONTROL
                || key == McInput.KEY_LALT
                || key == McInput.KEY_RALT) {
            return false;
        }
        //? if >=26.3 {
        if (key == McInput.KEY_LGUI || key == McInput.KEY_RGUI) {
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
        /* return key >= McInput.KEY_SPACE && key <= 348; */
        //? }
    }

    public static String label(int key) {
        String named = switch (key) {
            case McInput.KEY_SPACE -> "Space";
            case McInput.KEY_RETURN -> "Enter";
            case McInput.KEY_TAB -> "Tab";
            case McInput.KEY_BACKSPACE -> "Backspace";
            case McInput.KEY_DELETE -> "Delete";
            case McInput.KEY_INSERT -> "Insert";
            case McInput.KEY_ESCAPE -> "Esc";
            case McInput.KEY_UP -> "↑";
            case McInput.KEY_DOWN -> "↓";
            case McInput.KEY_LEFT -> "←";
            case McInput.KEY_RIGHT -> "→";
            case McInput.KEY_HOME -> "Home";
            case McInput.KEY_END -> "End";
            case McInput.KEY_PAGEUP -> "Page Up";
            case McInput.KEY_PAGEDOWN -> "Page Down";
            default -> null;
        };
        if (named != null) {
            return named;
        }
        //? if >=26.3 {
        if (key >= McInput.KEY_F1 && key <= McInput.KEY_F1 + 11) {
            return "F" + (key - McInput.KEY_F1 + 1);
        }
        if (key >= McInput.KEY_F13 && key <= McInput.KEY_F24) {
            return "F" + (key - McInput.KEY_F13 + 13);
        }
        //? } else {
         /* if (key >= McInput.KEY_F1 && key <= McInput.KEY_F1 + 24) { */
            /* return "F" + (key - McInput.KEY_F1 + 1); */
        /* } */
        //? }
        String name = displayName(key);
        if (name != null && !name.isBlank() && !name.startsWith("key.keyboard.")) {
            return name.length() == 1 ? name.toUpperCase(Locale.ROOT) : name;
        }
        return "Key " + key;
    }

    private static String displayName(int key) {
        return McInput.keyDisplayName(key);
    }
}
