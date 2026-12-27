package com.chat.upgrade.ui.api;

public final class UiConfigException extends RuntimeException {
    public UiConfigException(String message) {
        super(message);
    }

    public UiConfigException(String message, Throwable cause) {
        super(message, cause);
    }
}
