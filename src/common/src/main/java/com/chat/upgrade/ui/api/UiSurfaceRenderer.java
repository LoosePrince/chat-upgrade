package com.chat.upgrade.ui.api;

/** Renders one named UI surface through the standard registry. */
@FunctionalInterface
public interface UiSurfaceRenderer {
    boolean render(UiSurfaceContext context);
}
