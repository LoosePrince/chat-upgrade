package com.chat.upgrade.ui.document;

import java.util.List;
import java.util.Set;
import com.chat.upgrade.ui.api.UiDocument;
import com.chat.upgrade.ui.api.UiNode;
import com.chat.upgrade.ui.style.UiStylesheet;

/** Merges override documents into a base document by stable node id. */
public final class UiDocumentMerger {
    private static final Set<String> CONTROL_ATTRIBUTES = Set.of(
            "override", "extends", "remove", "insert-before", "insert-after", "priority");

    private UiDocumentMerger() {
    }

    public static UiDocument merge(UiDocument base, UiDocument override) {
        if (base == null) {
            return override;
        }
        if (override == null) {
            return base;
        }
        UiStylesheet stylesheet = base.stylesheet().merge(override.stylesheet());
        if (override.root().flag("override")) {
            return new UiDocument(
                    override.id(),
                    Math.max(base.schemaVersion(), override.schemaVersion()),
                    override.root().copy(),
                    stylesheet,
                    override.source());
        }
        UiNode root = base.root().copy();
        mergeNode(root, override.root());
        return new UiDocument(
                base.id(),
                Math.max(base.schemaVersion(), override.schemaVersion()),
                root,
                stylesheet,
                override.source());
    }

    private static void mergeNode(UiNode target, UiNode source) {
        for (var entry : source.attributes().entrySet()) {
            String name = entry.getKey();
            if ("id".equals(name) || CONTROL_ATTRIBUTES.contains(name)) {
                continue;
            }
            if ("class".equals(name)) {
                String existing = target.attribute("class");
                String combined = existing == null || existing.isBlank()
                        ? entry.getValue()
                        : existing + " " + entry.getValue();
                target.setAttribute("class", combined);
            } else {
                target.setAttribute(name, entry.getValue());
            }
        }
        for (UiNode child : source.children()) {
            mergeChild(target, child);
        }
    }

    private static void mergeChild(UiNode target, UiNode child) {
        String childId = child.id();
        if (child.flag("remove")) {
            if (!childId.isBlank()) {
                target.removeChildById(childId);
            }
            return;
        }
        String insertBefore = child.attribute("insert-before");
        String insertAfter = child.attribute("insert-after");
        if (insertBefore != null || insertAfter != null) {
            UiNode copy = child.copy();
            int index = insertBefore != null ? target.indexOfChild(insertBefore) : target.indexOfChild(insertAfter);
            if (insertBefore != null) {
                target.insertChild(index < 0 ? target.children().size() : index, copy);
            } else {
                target.insertChild(index < 0 ? target.children().size() : index + 1, copy);
            }
            return;
        }
        String extendsId = child.attribute("extends");
        if (extendsId != null && !extendsId.isBlank()) {
            UiNode baseChild = target.findById(extendsId);
            if (baseChild != null) {
                UiNode merged = baseChild.copy();
                mergeNode(merged, child);
                target.replaceById(extendsId, merged);
                return;
            }
        }
        if (child.flag("override")) {
            if (!childId.isBlank()) {
                int index = target.indexOfChild(childId);
                if (index >= 0) {
                    target.replaceChild(index, child.copy());
                    return;
                }
            }
            target.addChild(child.copy());
            return;
        }
        if (!childId.isBlank()) {
            UiNode existing = findDirectChild(target, childId);
            if (existing != null) {
                mergeNode(existing, child);
                return;
            }
        }
        target.addChild(child.copy());
    }

    private static UiNode findDirectChild(UiNode parent, String id) {
        for (UiNode child : parent.children()) {
            if (id.equals(child.id())) {
                return child;
            }
        }
        return null;
    }
}
