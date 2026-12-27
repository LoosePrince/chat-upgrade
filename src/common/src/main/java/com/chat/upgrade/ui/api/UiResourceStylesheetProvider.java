package com.chat.upgrade.ui.api;

import com.chat.upgrade.ui.document.UiCssParser;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import com.chat.upgrade.ChatUpgrade;
import com.chat.upgrade.ui.style.UiStylesheet;
import com.chat.upgrade.ui.style.UiStylesheetProvider;

/** Loads a module's global theme stylesheet from the classpath. */
public final class UiResourceStylesheetProvider implements UiStylesheetProvider {
    private final String resourceRoot;
    private final String stylesheetName;
    private final ClassLoader classLoader;

    public UiResourceStylesheetProvider(String resourceRoot, String stylesheetName) {
        this(resourceRoot, stylesheetName, UiResourceStylesheetProvider.class.getClassLoader());
    }

    public UiResourceStylesheetProvider(String resourceRoot, String stylesheetName, ClassLoader classLoader) {
        this.resourceRoot = normalizeRoot(resourceRoot);
        this.stylesheetName = stylesheetName;
        this.classLoader = classLoader == null ? UiResourceStylesheetProvider.class.getClassLoader() : classLoader;
    }

    @Override
    public UiStylesheet stylesheet() {
        String path = resourceRoot + stylesheetName;
        try (InputStream stream = classLoader.getResourceAsStream(path)) {
            if (stream == null) {
                return UiStylesheet.empty();
            }
            return UiCssParser.parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8), "resource:" + path);
        } catch (IOException exception) {
            ChatUpgrade.LOGGER.warn("chat-upgrade: failed to read UI resource stylesheet {}: {}", path, exception.getMessage());
            return UiStylesheet.empty();
        }
    }

    private static String normalizeRoot(String root) {
        if (root == null || root.isBlank()) {
            return "";
        }
        return root.endsWith("/") ? root : root + "/";
    }
}
