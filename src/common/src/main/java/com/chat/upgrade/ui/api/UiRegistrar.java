package com.chat.upgrade.ui.api;

import com.chat.upgrade.ui.action.UiActionHandler;
import com.chat.upgrade.ui.binding.UiBindingFunction;
import com.chat.upgrade.ui.style.UiStylesheetProvider;

/** Standard registration surface passed to a {@link UiModule}. */
public interface UiRegistrar {
    void globalStylesheet(UiStylesheetProvider provider);

    void documentProvider(UiDocumentProvider provider);

    void overrideProvider(UiOverrideProvider provider);

    void binding(String name, UiBindingFunction function);

    void action(String name, UiActionHandler handler);

    void nodeType(String type, UiNodeRenderer renderer);

    void themeVariable(String name, String value);

    void surface(String id, UiSurfaceRenderer renderer);
}
