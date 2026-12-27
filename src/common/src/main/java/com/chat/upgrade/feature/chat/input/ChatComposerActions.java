package com.chat.upgrade.feature.chat.input;

/** Functional callbacks invoked by declarative composer actions. */
public interface ChatComposerActions {
    void toolbar(ChatComposerToolbar.Action action);

    void replyCancel();

    void chip(int index);

    void removeChip(int index);
}
