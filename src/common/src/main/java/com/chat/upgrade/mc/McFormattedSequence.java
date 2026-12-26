package com.chat.upgrade.mc;

@FunctionalInterface
public interface McFormattedSequence {
    boolean accept(McFormattedSink sink);
}
