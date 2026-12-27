package com.chat.upgrade.ui.api;

import com.chat.upgrade.ui.layout.UiLayoutBox;
import com.chat.upgrade.ui.style.UiComputedStyle;

@FunctionalInterface
public interface UiNodeRenderer {
    void render(UiRenderContext context, UiNode node, UiComputedStyle style, UiLayoutBox box);
}
