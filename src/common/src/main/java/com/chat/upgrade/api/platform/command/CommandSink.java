package com.chat.upgrade.api.platform.command;

import com.chat.upgrade.api.mc.text.McText;

/** Loader-agnostic feedback channel for a client command invocation. */
public interface CommandSink {
    void feedback(McText message);

    void error(McText message);
}
