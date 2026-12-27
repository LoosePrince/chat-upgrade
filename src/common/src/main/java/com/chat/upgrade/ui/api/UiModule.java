package com.chat.upgrade.ui.api;

/** A self-contained UI module that registers its documents, bindings, actions, nodes and surfaces. */
public interface UiModule {
    String id();

    void register(UiRegistrar registrar);
}
