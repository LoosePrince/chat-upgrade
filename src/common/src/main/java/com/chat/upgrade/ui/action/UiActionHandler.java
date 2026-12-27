package com.chat.upgrade.ui.action;

import java.util.List;

@FunctionalInterface
public interface UiActionHandler {
    void execute(UiActionContext context, List<String> args);
}
