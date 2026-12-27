package com.chat.upgrade.ui.action;

import com.chat.upgrade.ui.layout.UiLayoutBox;

/** Result of resolving the deepest action node under a pointer position. */
public record UiActionHit(String action, String args, UiLayoutBox box) {
}
