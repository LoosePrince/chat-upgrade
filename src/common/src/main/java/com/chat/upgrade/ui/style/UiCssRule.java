package com.chat.upgrade.ui.style;

import java.util.Map;

public record UiCssRule(
        UiSelector selector,
        Map<String, UiDeclaration> declarations,
        int order,
        String source) {
}
