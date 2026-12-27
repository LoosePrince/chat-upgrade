package com.chat.upgrade.ui.api;

import com.chat.upgrade.ui.style.UiStylesheet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One parsed UI document (XML tree + resolved stylesheet). */
public final class UiDocument {
    private final String id;
    private final int schemaVersion;
    private final UiNode root;
    private final UiStylesheet stylesheet;
    private final String source;
    private volatile Map<String, UiNode> index;

    public UiDocument(String id, int schemaVersion, UiNode root, UiStylesheet stylesheet, String source) {
        this.id = id == null || id.isBlank() ? "ui" : id;
        this.schemaVersion = schemaVersion;
        this.root = root == null ? new UiNode("ui", this.id, null, null, null, source) : root;
        this.stylesheet = stylesheet == null ? UiStylesheet.empty() : stylesheet;
        this.source = source == null ? "" : source;
    }

    private static void indexNodes(UiNode node, Map<String, UiNode> index) {
        if (!node.id().isBlank()) {
            index.put(node.id(), node);
        }
        for (UiNode child : node.children()) {
            indexNodes(child, index);
        }
    }

    public String id() {
        return id;
    }

    public int schemaVersion() {
        return schemaVersion;
    }

    public UiNode root() {
        return root;
    }

    public UiStylesheet stylesheet() {
        return stylesheet;
    }

    public String source() {
        return source;
    }

    public UiNode node(String nodeId) {
        return index().get(nodeId);
    }

    public Map<String, UiNode> index() {
        Map<String, UiNode> built = index;
        if (built == null) {
            synchronized (this) {
                built = index;
                if (built == null) {
                    Map<String, UiNode> nodes = new LinkedHashMap<>();
                    indexNodes(root, nodes);
                    built = Collections.unmodifiableMap(nodes);
                    index = built;
                }
            }
        }
        return built;
    }

    public List<UiNode> allNodes() {
        List<UiNode> result = new ArrayList<>();
        collect(root, result);
        return result;
    }

    private static void collect(UiNode node, List<UiNode> result) {
        result.add(node);
        for (UiNode child : node.children()) {
            collect(child, result);
        }
    }

    public UiDocument withRoot(UiNode nextRoot) {
        return new UiDocument(id, schemaVersion, nextRoot, stylesheet, source);
    }

    public UiDocument withStylesheet(UiStylesheet nextStylesheet) {
        return new UiDocument(id, schemaVersion, root, nextStylesheet, source);
    }
}
