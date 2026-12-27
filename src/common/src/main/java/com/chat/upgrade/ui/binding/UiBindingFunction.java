package com.chat.upgrade.ui.binding;

import java.util.List;

@FunctionalInterface
public interface UiBindingFunction {
    Object resolve(UiBindingContext context, List<String> args);
}
