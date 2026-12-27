package com.chat.upgrade.ui.document;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import com.chat.upgrade.ChatUpgrade;
import com.chat.upgrade.ui.api.UiDocument;
import com.chat.upgrade.ui.style.UiStylesheet;

/** Loads external config-pack UI documents and overrides. */
public final class UiDocumentLoader {
    private final Path uiDir;

    public UiDocumentLoader(Path uiDir) {
        this.uiDir = uiDir;
    }

    public UiStylesheet loadExternalTheme() {
        return loadFileCss(uiDir == null ? null : uiDir.resolve("theme.css"));
    }

    public List<UiDocument> loadExternalDocuments() {
        if (uiDir == null || !Files.isDirectory(uiDir)) {
            return List.of();
        }
        List<UiDocument> documents = loadExternalDirectory(uiDir);
        documents.sort(Comparator.comparingInt(UiDocumentLoader::priority));
        return documents;
    }

    public List<UiDocument> loadExternalOverrides() {
        if (uiDir == null) {
            return List.of();
        }
        Path overrides = uiDir.resolve("overrides");
        if (!Files.isDirectory(overrides)) {
            return List.of();
        }
        List<UiDocument> documents = loadExternalDirectory(overrides);
        documents.sort(Comparator.comparingInt(UiDocumentLoader::priority));
        return documents;
    }

    private List<UiDocument> loadExternalDirectory(Path directory) {
        List<UiDocument> result = new ArrayList<>();
        List<Path> xmlFiles = new ArrayList<>();
        try (Stream<Path> stream = Files.list(directory)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".ui.xml"))
                    .forEach(xmlFiles::add);
        } catch (IOException exception) {
            ChatUpgrade.LOGGER.warn("chat-upgrade: failed to list UI directory {}: {}", directory, exception.getMessage());
            return result;
        }
        xmlFiles.sort(Comparator.comparing(path -> path.getFileName().toString()));
        for (Path xml : xmlFiles) {
            try {
                UiDocument document = loadExternalDocument(xml);
                if (document != null) {
                    result.add(document);
                }
            } catch (Exception exception) {
                ChatUpgrade.LOGGER.warn("chat-upgrade: failed to load UI document {}: {}", xml, exception.getMessage());
            }
        }
        return result;
    }

    private UiDocument loadExternalDocument(Path xml) throws IOException {
        String source = xml.toString();
        UiDocument document = UiXmlParser.parse(Files.readString(xml, StandardCharsets.UTF_8), source);
        Path css = siblingCss(xml);
        if (Files.isRegularFile(css)) {
            document = document.withStylesheet(loadFileCss(css).merge(document.stylesheet()));
        }
        return document;
    }

    private static Path siblingCss(Path xml) {
        String name = xml.getFileName().toString();
        String base = name.endsWith(".ui.xml")
                ? name.substring(0, name.length() - ".ui.xml".length())
                : name.substring(0, Math.max(0, name.lastIndexOf('.')));
        return xml.resolveSibling(base + ".css");
    }

    private UiStylesheet loadFileCss(Path css) {
        if (css == null || !Files.isRegularFile(css)) {
            return UiStylesheet.empty();
        }
        try {
            return UiCssParser.parse(Files.readString(css, StandardCharsets.UTF_8), css.toString());
        } catch (Exception exception) {
            ChatUpgrade.LOGGER.warn("chat-upgrade: failed to load UI CSS {}: {}", css, exception.getMessage());
            return UiStylesheet.empty();
        }
    }

    private static int priority(UiDocument document) {
        String value = document.root().attribute("priority");
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }
}
