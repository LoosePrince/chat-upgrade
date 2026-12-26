package com.chat.upgrade.platform.command;

import com.chat.upgrade.mc.McText;

/** Loader-agnostic feedback channel for a client command invocation. */
public interface CommandSink {
    void feedback(McText message);

    void error(McText message);
}
