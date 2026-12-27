package com.chat.upgrade.ui.document;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.chat.upgrade.ChatUpgrade;
import com.chat.upgrade.ui.api.UiDocument;
import com.chat.upgrade.ui.api.UiDocumentProvider;
import com.chat.upgrade.ui.style.UiStylesheet;

/** Loads a module's built-in XML/CSS documents from the classpath. */
public final class UiResourceDocumentProvider implements UiDocumentProvider {
    private final String resourceRoot;
    private final List<String> documentIds;
    private final Map<String, String> documentPaths;
    private final ClassLoader classLoader;

    public UiResourceDocumentProvider(String resourceRoot, List<String> documentIds) {
        this(resourceRoot, documentIds, Map.of(), UiResourceDocumentProvider.class.getClassLoader());
    }

    public UiResourceDocumentProvider(String resourceRoot, List<String> documentIds, ClassLoader classLoader) {
        this(resourceRoot, documentIds, Map.of(), classLoader);
    }

    public UiResourceDocumentProvider(
            String resourceRoot, List<String> documentIds, Map<String, String> documentPaths) {
        this(resourceRoot, documentIds, documentPaths, UiResourceDocumentProvider.class.getClassLoader());
    }

    public UiResourceDocumentProvider(
            String resourceRoot,
            List<String> documentIds,
            Map<String, String> documentPaths,
            ClassLoader classLoader) {
        this.resourceRoot = normalizeRoot(resourceRoot);
        this.documentIds = documentIds == null ? List.of() : List.copyOf(documentIds);
        this.documentPaths = documentPaths == null ? Map.of() : Map.copyOf(documentPaths);
        this.classLoader = classLoader == null ? UiResourceDocumentProvider.class.getClassLoader() : classLoader;
    }

    @Override
    public List<UiDocument> documents() {
        List<UiDocument> documents = new ArrayList<>();
        for (String id : documentIds) {
            UiDocument document = load(id);
            if (document != null) {
                documents.add(document);
            }
        }
        return documents;
    }

    private UiDocument load(String id) {
        String relativePath = documentPaths.getOrDefault(id, id + ".ui.xml");
        String xmlPath = resourceRoot + relativePath;
        try (InputStream xml = classLoader.getResourceAsStream(xmlPath)) {
            if (xml == null) {
                return null;
            }
            UiDocument document = UiXmlParser.parse(xml, "resource:" + xmlPath);
            UiStylesheet css = loadCss(siblingCss(relativePath));
            return document.withStylesheet(css.merge(document.stylesheet()));
        } catch (Exception exception) {
            ChatUpgrade.LOGGER.warn("chat-upgrade: failed to load UI resource {}: {}", xmlPath, exception.getMessage());
            return null;
        }
    }

    private UiStylesheet loadCss(String name) {
        String path = resourceRoot + name;
        try (InputStream stream = classLoader.getResourceAsStream(path)) {
            if (stream == null) {
                return UiStylesheet.empty();
            }
            return UiCssParser.parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8), "resource:" + path);
        } catch (IOException exception) {
            ChatUpgrade.LOGGER.warn("chat-upgrade: failed to read UI resource CSS {}: {}", path, exception.getMessage());
            return UiStylesheet.empty();
        }
    }

    private static String siblingCss(String relativePath) {
        if (relativePath.endsWith(".ui.xml")) {
            return relativePath.substring(0, relativePath.length() - ".ui.xml".length()) + ".css";
        }
        int slash = relativePath.lastIndexOf('/');
        int dot = relativePath.lastIndexOf('.');
        if (dot > slash) {
            return relativePath.substring(0, dot) + ".css";
        }
        return relativePath + ".css";
    }

    private static String normalizeRoot(String root) {
        if (root == null || root.isBlank()) {
            return "";
        }
        return root.endsWith("/") ? root : root + "/";
    }
}
