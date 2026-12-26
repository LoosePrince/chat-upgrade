package com.chat.upgrade.client.ui.chat;

import java.util.Optional;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

/**
 * Version bridge for component traversal renamed from {@code visit} to
 * {@code visitUnbounded} in Minecraft 26.4.
 */
public final class ComponentCompat {
    private ComponentCompat() {
    }

    public static <T> Optional<T> visit(
            Component component,
            FormattedText.StyledContentConsumer<T> consumer,
            Style style) {
        //? if >=26.4 {
        return component.visitUnbounded(consumer, style);
        //? } else {
        /* return component.visit(consumer, style); */
        //? }
    }

    public static <T> Optional<T> visit(
            Component component,
            FormattedText.ContentConsumer<T> consumer) {
        //? if >=26.4 {
        return component.visitUnbounded(consumer);
        //? } else {
        /* return component.visit(consumer); */
        //? }
    }
}
