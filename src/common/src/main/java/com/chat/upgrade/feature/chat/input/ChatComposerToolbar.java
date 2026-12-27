package com.chat.upgrade.feature.chat.input;

/** Composer toolbar state and action model. */
public final class ChatComposerToolbar {
    public enum Action {
        ATTACHMENT,
        VOICE,
        EMOJI,
        CLEAR,
        SEND
    }

    public record State(
            boolean attachmentEnabled,
            boolean voiceEnabled,
            boolean voiceRecording,
            boolean emojiOpen,
            boolean clearVisible,
            boolean clearEnabled,
            boolean sendVisible,
            boolean sendEnabled) {
        public static State idle() {
            return new State(true, true, false, false, false, false, false, false);
        }
    }

    private ChatComposerToolbar() {
    }
}
