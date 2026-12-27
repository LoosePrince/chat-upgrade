package com.chat.upgrade.api.mc.text;

@FunctionalInterface
public interface McFormattedSink {
    boolean accept(int index, McStyle style, int codePoint);
}
