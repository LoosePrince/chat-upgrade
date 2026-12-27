package com.chat.upgrade.api.mc.text;

@FunctionalInterface
public interface McFormattedSequence {
    boolean accept(McFormattedSink sink);
}
