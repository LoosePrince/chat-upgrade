package com.chat.upgrade.ui.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** One declarative UI node parsed from XML. */
public final class UiNode {
    private final String type;
    private final String id;
    private final Set<String> classes;
    private Map<String, String> attributes;
    private List<UiNode> children;
    private final String source;
    private final Map<String, Object> locals;
    private final Set<String> classesView;
    private Map<String, String> attributesView;
    private List<UiNode> childrenView;
    private final Map<String, Object> localsView;
    private final UiNode origin;
    private Boolean hasDynamicAttributes;
    private String[] dynamicKeys;
    private String[] dynamicValues;
    private Boolean needsExpansion;
    private String visibleExpression;
    private boolean visibleExpressionResolved;
    private boolean sharedAttributes;
    private boolean sharedChildren;
    private Map<Set<String>, UiNode> classVariants;

    public UiNode(
            String type,
            String id,
            Set<String> classes,
            Map<String, String> attributes,
            List<UiNode> children,
            String source) {
        this(type, id, classes, attributes, children, source, Map.of());
    }

    public UiNode(
            String type,
            String id,
            Set<String> classes,
            Map<String, String> attributes,
            List<UiNode> children,
            String source,
            Map<String, Object> locals) {
        this.type = type == null || type.isBlank() ? "panel" : type;
        this.id = id == null ? "" : id;
        this.classes = new LinkedHashSet<>(classes == null ? Set.of() : classes);
        this.attributes = new LinkedHashMap<>(attributes == null ? Map.of() : attributes);
        this.children = new ArrayList<>(children == null ? List.of() : children);
        this.source = source == null ? "" : source;
        this.locals = new LinkedHashMap<>(locals == null ? Map.of() : locals);
        this.classesView = Collections.unmodifiableSet(this.classes);
        this.attributesView = Collections.unmodifiableMap(this.attributes);
        this.childrenView = Collections.unmodifiableList(this.children);
        this.localsView = Collections.unmodifiableMap(this.locals);
        this.origin = this;
        this.sharedAttributes = false;
        this.sharedChildren = false;
    }

    private UiNode(UiNode source, Map<String, Object> locals) {
        this.type = source.type;
        this.id = source.id;
        this.classes = source.classes;
        this.attributes = source.attributes;
        this.children = source.children;
        this.source = source.source;
        this.locals = locals;
        this.classesView = source.classesView;
        this.attributesView = source.attributesView;
        this.childrenView = source.childrenView;
        this.localsView = Collections.unmodifiableMap(locals);
        this.origin = source.origin;
        this.hasDynamicAttributes = source.hasDynamicAttributes;
        this.needsExpansion = source.needsExpansion;
        this.sharedAttributes = true;
        this.sharedChildren = true;
    }

    private UiNode(UiNode source, Set<String> classes) {
        this.type = source.type;
        this.id = source.id;
        this.classes = new LinkedHashSet<>(classes == null ? Set.of() : classes);
        this.attributes = source.attributes;
        this.children = source.children;
        this.source = source.source;
        this.locals = source.locals;
        this.classesView = Collections.unmodifiableSet(this.classes);
        this.attributesView = source.attributesView;
        this.childrenView = source.childrenView;
        this.localsView = source.localsView;
        this.origin = this;
        this.hasDynamicAttributes = source.hasDynamicAttributes;
        this.needsExpansion = source.needsExpansion;
        this.sharedAttributes = true;
        this.sharedChildren = true;
    }

    private UiNode(UiNode source, Set<String> classes, UiNode origin) {
        this.type = source.type;
        this.id = source.id;
        this.classes = new LinkedHashSet<>(classes == null ? Set.of() : classes);
        this.attributes = source.attributes;
        this.children = source.children;
        this.source = source.source;
        this.locals = source.locals;
        this.classesView = Collections.unmodifiableSet(this.classes);
        this.attributesView = source.attributesView;
        this.childrenView = source.childrenView;
        this.localsView = source.localsView;
        this.origin = origin == null ? this : origin;
        this.hasDynamicAttributes = source.hasDynamicAttributes;
        this.needsExpansion = source.needsExpansion;
        this.sharedAttributes = true;
        this.sharedChildren = true;
    }

    private UiNode(UiNode source, String id) {
        this.type = source.type;
        this.id = id == null ? "" : id;
        this.classes = source.classes;
        this.attributes = source.attributes;
        this.children = source.children;
        this.source = source.source;
        this.locals = source.locals;
        this.classesView = source.classesView;
        this.attributesView = source.attributesView;
        this.childrenView = source.childrenView;
        this.localsView = source.localsView;
        this.origin = this;
        this.hasDynamicAttributes = source.hasDynamicAttributes;
        this.needsExpansion = source.needsExpansion;
        this.sharedAttributes = true;
        this.sharedChildren = true;
    }

    private UiNode(UiNode source, List<UiNode> children) {
        this.type = source.type;
        this.id = source.id;
        this.classes = source.classes;
        this.attributes = source.attributes;
        this.children = children;
        this.source = source.source;
        this.locals = source.locals;
        this.classesView = source.classesView;
        this.attributesView = source.attributesView;
        this.childrenView = Collections.unmodifiableList(children);
        this.localsView = source.localsView;
        this.origin = source.origin;
        this.hasDynamicAttributes = source.hasDynamicAttributes;
        this.needsExpansion = null;
        this.sharedAttributes = true;
        this.sharedChildren = false;
    }

    private UiNode(UiNode source, Map<String, String> attributes, boolean replaceAttributes) {
        this.type = source.type;
        this.id = source.id;
        this.classes = source.classes;
        this.attributes = attributes;
        this.children = source.children;
        this.source = source.source;
        this.locals = source.locals;
        this.classesView = source.classesView;
        this.attributesView = Collections.unmodifiableMap(attributes);
        this.childrenView = source.childrenView;
        this.localsView = source.localsView;
        this.origin = source.origin;
        this.sharedAttributes = false;
        this.sharedChildren = true;
    }

    public String type() {
        return type;
    }

    public String id() {
        return id;
    }

    public Set<String> classes() {
        return classesView;
    }

    public boolean hasClass(String className) {
        return className != null && classes.contains(className);
    }

    public Map<String, String> attributes() {
        return attributesView;
    }

    public List<UiNode> children() {
        return childrenView;
    }

    public String source() {
        return source;
    }

    public UiNode origin() {
        return origin;
    }

    public String dynamicAttribute(String name) {
        if (!ensureDynamicAttributes()) {
            return null;
        }
        String[] keys = dynamicKeys;
        for (int i = 0; i < keys.length; i++) {
            if (keys[i].equals(name)) {
                return dynamicValues[i];
            }
        }
        return null;
    }

    public boolean hasDynamicAttributes() {
        return ensureDynamicAttributes();
    }

    private boolean ensureDynamicAttributes() {
        Boolean cached = hasDynamicAttributes;
        if (cached != null) {
            if (!cached) {
                return false;
            }
            if (dynamicKeys != null) {
                return true;
            }
        }
        int count = 0;
        for (String value : attributes.values()) {
            if (value != null && value.indexOf('{') >= 0) {
                count++;
            }
        }
        if (count == 0) {
            hasDynamicAttributes = false;
            dynamicKeys = null;
            dynamicValues = null;
            return false;
        }
        String[] keys = new String[count];
        String[] values = new String[count];
        int index = 0;
        for (Map.Entry<String, String> entry : attributes.entrySet()) {
            String value = entry.getValue();
            if (value != null && value.indexOf('{') >= 0) {
                keys[index] = entry.getKey();
                values[index] = value;
                index++;
            }
        }
        dynamicKeys = keys;
        dynamicValues = values;
        hasDynamicAttributes = true;
        return true;
    }

    public boolean hasDynamicClass() {
        return dynamicAttribute("class") != null;
    }

    public boolean needsExpansion() {
        Boolean cached = needsExpansion;
        if (cached == null) {
            boolean result = hasDynamicClass() || attributes.containsKey("repeat");
            if (!result) {
                for (UiNode child : children) {
                    if (child.needsExpansion()) {
                        result = true;
                        break;
                    }
                }
            }
            needsExpansion = result;
            return result;
        }
        return cached;
    }

    public Map<String, Object> locals() {
        return localsView;
    }

    public Object local(String name) {
        return locals.get(name);
    }

    public UiNode withLocal(String name, Object value) {
        Map<String, Object> next = new LinkedHashMap<>(locals);
        if (value == null) {
            next.remove(name);
        } else {
            next.put(name, value);
        }
        return new UiNode(this, next);
    }

    public UiNode withLocals(Map<String, Object> nextLocals) {
        if (nextLocals == null || nextLocals.isEmpty()) {
            return this;
        }
        Map<String, Object> next = new LinkedHashMap<>(locals);
        next.putAll(nextLocals);
        return new UiNode(this, next);
    }

    public UiNode withClasses(Set<String> nextClasses) {
        Set<String> safe = nextClasses == null ? Set.of() : nextClasses;
        if (classes.equals(safe)) {
            return this;
        }
        Set<String> key = Collections.unmodifiableSet(new LinkedHashSet<>(safe));
        UiNode base = origin;
        Map<Set<String>, UiNode> variants = base.classVariants;
        if (variants == null) {
            variants = new java.util.concurrent.ConcurrentHashMap<>();
            base.classVariants = variants;
        }
        UiNode variantOrigin = variants.computeIfAbsent(key, ignored -> new UiNode(base, key));
        return new UiNode(this, key, variantOrigin);
    }

    public UiNode withChildren(List<UiNode> nextChildren) {
        if (nextChildren == null || nextChildren.isEmpty()) {
            return new UiNode(this, new ArrayList<>());
        }
        return new UiNode(this, new ArrayList<>(nextChildren));
    }

    public UiNode withAttributes(Map<String, String> nextAttributes) {
        return new UiNode(this, new LinkedHashMap<>(nextAttributes == null ? Map.of() : nextAttributes), true);
    }

    public String attribute(String name) {
        return attributes.get(name);
    }

    public String visibleExpression() {
        if (!visibleExpressionResolved) {
            visibleExpression = attributes.get("visible");
            visibleExpressionResolved = true;
        }
        return visibleExpression;
    }

    public boolean hasAttribute(String name) {
        return attributes.containsKey(name);
    }

    public boolean flag(String name) {
        String value = attributes.get(name);
        if (value == null) {
            return false;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        return !("false".equals(normalized) || "0".equals(normalized) || "no".equals(normalized) || "off".equals(normalized));
    }

    private void ensureOwnAttributes() {
        if (!sharedAttributes) {
            return;
        }
        attributes = new LinkedHashMap<>(attributes);
        attributesView = Collections.unmodifiableMap(attributes);
        hasDynamicAttributes = null;
        dynamicKeys = null;
        dynamicValues = null;
        visibleExpressionResolved = false;
        needsExpansion = null;
        classVariants = null;
        sharedAttributes = false;
    }

    private void ensureOwnChildren() {
        if (!sharedChildren) {
            return;
        }
        children = new ArrayList<>(children);
        childrenView = Collections.unmodifiableList(children);
        needsExpansion = null;
        sharedChildren = false;
    }

    public void setAttribute(String name, String value) {
        ensureOwnAttributes();
        hasDynamicAttributes = null;
        dynamicKeys = null;
        dynamicValues = null;
        visibleExpressionResolved = false;
        needsExpansion = null;
        classVariants = null;
        if (value == null) {
            attributes.remove(name);
        } else {
            attributes.put(name, value);
        }
    }

    public void removeAttribute(String name) {
        ensureOwnAttributes();
        hasDynamicAttributes = null;
        dynamicKeys = null;
        dynamicValues = null;
        visibleExpressionResolved = false;
        needsExpansion = null;
        classVariants = null;
        attributes.remove(name);
    }

    public void addChild(UiNode child) {
        if (child != null) {
            ensureOwnChildren();
            children.add(child);
        }
    }

    public void insertChild(int index, UiNode child) {
        if (child == null) {
            return;
        }
        ensureOwnChildren();
        int safe = Math.clamp(index, 0, children.size());
        children.add(safe, child);
    }

    public boolean removeChild(UiNode child) {
        if (children.isEmpty()) {
            return false;
        }
        ensureOwnChildren();
        return children.remove(child);
    }

    public boolean removeChildById(String targetId) {
        if (children.isEmpty()) {
            return false;
        }
        ensureOwnChildren();
        return children.removeIf(child -> targetId != null && targetId.equals(child.id()));
    }

    public int indexOfChild(String targetId) {
        if (targetId == null) {
            return -1;
        }
        for (int i = 0; i < children.size(); i++) {
            if (targetId.equals(children.get(i).id())) {
                return i;
            }
        }
        return -1;
    }

    public void replaceChild(int index, UiNode child) {
        if (child != null && index >= 0 && index < children.size()) {
            ensureOwnChildren();
            children.set(index, child);
        }
    }

    public void replaceChild(UiNode oldChild, UiNode nextChild) {
        int index = children.indexOf(oldChild);
        if (index >= 0 && nextChild != null) {
            ensureOwnChildren();
            children.set(index, nextChild);
        }
    }

    public boolean replaceById(String targetId, UiNode replacement) {
        if (targetId == null || replacement == null) {
            return false;
        }
        for (int i = 0; i < children.size(); i++) {
            UiNode child = children.get(i);
            if (targetId.equals(child.id())) {
                ensureOwnChildren();
                children.set(i, replacement);
                return true;
            }
            if (child.replaceById(targetId, replacement)) {
                return true;
            }
        }
        return false;
    }

    public UiNode copyWithId(String nextId) {
        return new UiNode(this, nextId);
    }

    public UiNode findById(String targetId) {
        if (targetId == null || targetId.isBlank()) {
            return null;
        }
        if (targetId.equals(id)) {
            return this;
        }
        for (UiNode child : children) {
            UiNode found = child.findById(targetId);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    public UiNode copy() {
        List<UiNode> copiedChildren = new ArrayList<>(children.size());
        for (UiNode child : children) {
            copiedChildren.add(child.copy());
        }
        return new UiNode(type, id, classes, attributes, copiedChildren, source, locals);
    }

    @Override
    public String toString() {
        return "<" + type + (id.isBlank() ? "" : " id=\"" + id + "\"") + ">";
    }
}
