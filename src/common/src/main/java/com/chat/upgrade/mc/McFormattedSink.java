package com.chat.upgrade.mc;

@FunctionalInterface
public interface McFormattedSink {
    boolean accept(int index, McStyle style, int codePoint);
}
