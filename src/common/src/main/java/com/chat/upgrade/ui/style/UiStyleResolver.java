package com.chat.upgrade.ui.style;

import com.chat.upgrade.ui.document.UiCssParser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.chat.upgrade.ui.api.UiNode;
import com.chat.upgrade.ui.api.UiState;

/** Resolves CSS cascade, variables and inline styles for a node. */
public final class UiStyleResolver {
    private static final int MAX_CACHE_ENTRIES = 32768;
    private static final Comparator<CompiledDeclaration> CASCADE_ORDER = Comparator
            .comparing((CompiledDeclaration entry) -> entry.declaration().important())
            .thenComparingInt(CompiledDeclaration::specificity)
            .thenComparingInt(CompiledDeclaration::order);
    private static final Comparator<CompiledDeclaration> CASCADE_INDEX =
            Comparator.comparingInt(CompiledDeclaration::cascadeIndex);

    private final UiStylesheet stylesheet;
    private final Map<String, String> runtimeVariables;
    private final Map<String, String> variables;
    private Map<String, String> lastRuntimeInput;
    private Map<String, String> lastThemeInput;
    private Map<String, String> runtimeInput;
    private Map<String, String> themeInput;
    private Map<String, String> runtimeInputRef;
    private Map<String, String> themeInputRef;
    private List<CompiledDeclaration> compiled;
    private Map<String, List<CompiledDeclaration>> buckets;
    private final Map<UiNode, StyleEntry> cache = new IdentityHashMap<>();
    private final Map<UiNode, List<CompiledDeclaration>> inlineCache = new IdentityHashMap<>();
    private final Map<UiNode, List<CompiledDeclaration>> candidateCache = new IdentityHashMap<>();
    private int cacheEntries;

    public UiStyleResolver(UiStylesheet stylesheet, Map<String, String> runtimeVariables) {
        this.stylesheet = stylesheet == null ? UiStylesheet.empty() : stylesheet;
        this.runtimeVariables = new LinkedHashMap<>();
        if (runtimeVariables != null) {
            this.runtimeVariables.putAll(runtimeVariables);
        }
        this.variables = new LinkedHashMap<>();
        rebuildVariables();
        CompiledStylesheet compiledStylesheet = compileStylesheet(this.stylesheet, this.variables);
        this.compiled = compiledStylesheet.declarations();
        this.buckets = compiledStylesheet.buckets();
    }

    public UiStyleResolver(
            UiStylesheet stylesheet,
            Map<String, String> runtimeInput,
            Map<String, String> themeInput) {
        this(stylesheet, mergeRuntime(runtimeInput, themeInput));
        Map<String, String> safeRuntime = runtimeInput == null ? Map.of() : runtimeInput;
        Map<String, String> safeTheme = themeInput == null ? Map.of() : themeInput;
        this.runtimeInputRef = safeRuntime;
        this.themeInputRef = safeTheme;
        this.runtimeInput = new LinkedHashMap<>(safeRuntime);
        this.themeInput = new LinkedHashMap<>(safeTheme);
    }

    private static Map<String, String> mergeRuntime(
            Map<String, String> runtimeInput, Map<String, String> themeInput) {
        Map<String, String> merged = new LinkedHashMap<>();
        if (runtimeInput != null) {
            merged.putAll(runtimeInput);
        }
        if (themeInput != null) {
            merged.putAll(themeInput);
        }
        return merged;
    }

    public boolean matchesRuntime(Map<String, String> runtimeInput, Map<String, String> themeInput) {
        if (this.runtimeInput == null || this.themeInput == null) {
            return false;
        }
        Map<String, String> safeRuntime = runtimeInput == null ? Map.of() : runtimeInput;
        Map<String, String> safeTheme = themeInput == null ? Map.of() : themeInput;
        if (safeRuntime == runtimeInputRef && safeTheme == themeInputRef) {
            return true;
        }
        return this.runtimeInput.equals(safeRuntime) && this.themeInput.equals(safeTheme);
    }

    public UiStylesheet stylesheet() {
        return stylesheet;
    }

    public Map<String, String> runtimeVariables() {
        return Collections.unmodifiableMap(runtimeVariables);
    }

    public void updateRuntimeVariables(Map<String, String> runtimeInput, Map<String, String> themeInput) {
        if (runtimeInput == lastRuntimeInput && themeInput == lastThemeInput) {
            return;
        }
        Map<String, String> merged = new LinkedHashMap<>();
        if (runtimeInput != null) {
            merged.putAll(runtimeInput);
        }
        if (themeInput != null) {
            merged.putAll(themeInput);
        }
        lastRuntimeInput = runtimeInput;
        lastThemeInput = themeInput;
        updateRuntimeVariables(merged);
    }

    public void updateRuntimeVariables(Map<String, String> nextRuntimeVariables) {
        Map<String, String> next = nextRuntimeVariables == null ? Map.of() : nextRuntimeVariables;
        if (next.equals(runtimeVariables)) {
            return;
        }
        runtimeVariables.clear();
        runtimeVariables.putAll(next);
        rebuildVariables();
        CompiledStylesheet compiledStylesheet = compileStylesheet(stylesheet, variables);
        compiled = compiledStylesheet.declarations();
        buckets = compiledStylesheet.buckets();
        cache.clear();
        inlineCache.clear();
        candidateCache.clear();
        cacheEntries = 0;
    }

    private void rebuildVariables() {
        variables.clear();
        variables.putAll(runtimeVariables);
        variables.putAll(stylesheet.variables());
    }

    public UiComputedStyle resolve(UiNode node, List<UiNode> ancestors, UiState state) {
        if (node == null) {
            return new UiComputedStyle(Map.of());
        }
        List<UiNode> safeAncestors = ancestors == null ? List.of() : ancestors;
        UiState safeState = state == null ? UiState.EMPTY : state;
        UiNode origin = node.origin();
        StyleEntry entry = cache.get(origin);
        for (; entry != null; entry = entry.next) {
            if ((entry.state == safeState || entry.state.equals(safeState))
                    && sameAncestors(entry.ancestorOrigins, safeAncestors)) {
                return entry.style;
            }
        }
        UiComputedStyle resolved = compute(node, safeAncestors, safeState);
        if (cacheEntries >= MAX_CACHE_ENTRIES) {
            cache.clear();
            inlineCache.clear();
            candidateCache.clear();
            cacheEntries = 0;
        }
        StyleEntry next = new StyleEntry(safeState, ancestorOrigins(safeAncestors), resolved);
        next.next = cache.get(origin);
        cache.put(origin, next);
        cacheEntries++;
        return resolved;
    }

    private static UiNode[] ancestorOrigins(List<UiNode> ancestors) {
        if (ancestors.isEmpty()) {
            return new UiNode[0];
        }
        UiNode[] origins = new UiNode[ancestors.size()];
        for (int i = 0; i < origins.length; i++) {
            origins[i] = ancestors.get(i).origin();
        }
        return origins;
    }

    private static boolean sameAncestors(UiNode[] origins, List<UiNode> ancestors) {
        if (origins.length != ancestors.size()) {
            return false;
        }
        for (int i = 0; i < origins.length; i++) {
            if (origins[i] != ancestors.get(i).origin()) {
                return false;
            }
        }
        return true;
    }

    private UiComputedStyle compute(UiNode node, List<UiNode> ancestors, UiState state) {
        Map<String, String> values = new LinkedHashMap<>();
        applyPresentationAttributes(node, values);
        List<CompiledDeclaration> candidates = candidatesFor(node);
        String inline = node.attribute("style");
        if (inline == null || inline.isBlank()) {
            for (CompiledDeclaration entry : candidates) {
                if (!entry.selector().matches(node, ancestors, state)) {
                    continue;
                }
                UiDeclaration declaration = entry.declaration();
                values.put(declaration.property(), entry.resolvedValue());
            }
            return new UiComputedStyle(values, false);
        }
        List<CompiledDeclaration> inlineDeclarations = inlineCache.computeIfAbsent(node.origin(), this::compileInline);
        int stylesheetIndex = 0;
        int inlineIndex = 0;
        while (stylesheetIndex < candidates.size() || inlineIndex < inlineDeclarations.size()) {
            CompiledDeclaration next;
            if (inlineIndex >= inlineDeclarations.size()
                    || (stylesheetIndex < candidates.size()
                            && CASCADE_ORDER.compare(candidates.get(stylesheetIndex), inlineDeclarations.get(inlineIndex)) <= 0)) {
                next = candidates.get(stylesheetIndex++);
            } else {
                next = inlineDeclarations.get(inlineIndex++);
            }
            if (next.selector() != null && !next.selector().matches(node, ancestors, state)) {
                continue;
            }
            UiDeclaration declaration = next.declaration();
            values.put(declaration.property(), next.resolvedValue());
        }
        return new UiComputedStyle(values, false);
    }

    private void applyPresentationAttributes(UiNode node, Map<String, String> values) {
        for (Map.Entry<String, String> entry : node.attributes().entrySet()) {
            String name = entry.getKey();
            String value = entry.getValue();
            if (value == null || value.isBlank() || "style".equals(name) || value.indexOf('{') >= 0) {
                continue;
            }
            values.put(name, resolveVariables(value, variables, 0));
        }
    }

    private List<CompiledDeclaration> candidatesFor(UiNode node) {
        UiNode origin = node.origin();
        List<CompiledDeclaration> cached = candidateCache.get(origin);
        if (cached != null) {
            return cached;
        }
        List<CompiledDeclaration> candidates = new ArrayList<>();
        addBucket(candidates, "*");
        if (!node.id().isBlank()) {
            addBucket(candidates, "id:" + node.id());
        }
        for (String className : node.classes()) {
            addBucket(candidates, "class:" + className);
        }
        addBucket(candidates, "type:" + node.type());
        candidates.sort(CASCADE_INDEX);
        List<CompiledDeclaration> result = List.copyOf(candidates);
        candidateCache.put(origin, result);
        return result;
    }

    private void addBucket(List<CompiledDeclaration> target, String key) {
        List<CompiledDeclaration> bucket = buckets.get(key);
        if (bucket != null) {
            target.addAll(bucket);
        }
    }

    private List<CompiledDeclaration> compileInline(UiNode node) {
        String inline = node.attribute("style");
        if (inline == null || inline.isBlank()) {
            return List.of();
        }
        Map<String, UiDeclaration> declarations = UiCssParser.parseDeclarations(inline, node.source());
        List<CompiledDeclaration> result = new ArrayList<>(declarations.size());
        int order = Integer.MAX_VALUE - 10000;
        for (UiDeclaration declaration : declarations.values()) {
            if (declaration.property().startsWith("--")) {
                continue;
            }
            result.add(new CompiledDeclaration(
                    null,
                    declaration,
                    1000,
                    order++,
                    resolveVariables(declaration.value(), variables, 0),
                    -1));
        }
        result.sort(CASCADE_ORDER);
        return List.copyOf(result);
    }

    private static CompiledStylesheet compileStylesheet(
            UiStylesheet stylesheet, Map<String, String> variables) {
        List<CompiledDeclaration> result = new ArrayList<>();
        for (UiCssRule rule : stylesheet.rules()) {
            for (UiDeclaration declaration : rule.declarations().values()) {
                if (declaration.property().startsWith("--")) {
                    continue;
                }
                result.add(new CompiledDeclaration(
                        rule.selector(),
                        declaration,
                        rule.selector().specificity(),
                        rule.order(),
                        resolveVariables(declaration.value(), variables, 0),
                        -1));
            }
        }
        result.sort(CASCADE_ORDER);
        List<CompiledDeclaration> indexed = new ArrayList<>(result.size());
        Map<String, List<CompiledDeclaration>> buckets = new HashMap<>();
        for (int index = 0; index < result.size(); index++) {
            CompiledDeclaration entry = result.get(index);
            CompiledDeclaration indexedEntry = new CompiledDeclaration(
                    entry.selector(),
                    entry.declaration(),
                    entry.specificity(),
                    entry.order(),
                    entry.resolvedValue(),
                    index);
            indexed.add(indexedEntry);
            addToBucket(buckets, indexedEntry);
        }
        return new CompiledStylesheet(List.copyOf(indexed), buckets);
    }

    private static void addToBucket(
            Map<String, List<CompiledDeclaration>> buckets, CompiledDeclaration entry) {
        List<UiSelector.Segment> segments = entry.selector().segments();
        UiSelector.Segment last = segments.get(segments.size() - 1);
        String key;
        if (last.id() != null && !last.id().isBlank()) {
            key = "id:" + last.id();
        } else if (!last.classes().isEmpty()) {
            key = "class:" + last.classes().iterator().next();
        } else if (last.type() != null && !"*".equals(last.type())) {
            key = "type:" + last.type();
        } else {
            key = "*";
        }
        buckets.computeIfAbsent(key, ignored -> new ArrayList<>()).add(entry);
    }

    public String resolveVariables(String value, Map<String, String> variables) {
        return resolveVariables(value, variables, 0);
    }

    private static String resolveVariables(String value, Map<String, String> variables, int depth) {
        if (value == null || depth > 16) {
            return value;
        }
        int index = value.indexOf("var(");
        if (index < 0) {
            return value;
        }
        StringBuilder out = new StringBuilder();
        int cursor = 0;
        while (index >= 0) {
            out.append(value, cursor, index);
            int open = index + 3;
            int close = findMatchingParen(value, open);
            if (close < 0) {
                out.append(value.substring(index));
                return out.toString();
            }
            String inside = value.substring(open + 1, close).trim();
            int comma = findTopLevelComma(inside);
            String name;
            String fallback = null;
            if (comma >= 0) {
                name = inside.substring(0, comma).trim();
                fallback = inside.substring(comma + 1).trim();
            } else {
                name = inside;
            }
            String resolved = variables.get(name);
            if (resolved == null || resolved.isBlank()) {
                resolved = fallback == null ? "" : fallback;
            }
            out.append(resolveVariables(resolved, variables, depth + 1));
            cursor = close + 1;
            index = value.indexOf("var(", cursor);
        }
        out.append(value.substring(cursor));
        return out.toString();
    }

    private static int findMatchingParen(String text, int open) {
        int depth = 0;
        for (int i = open; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static int findTopLevelComma(String text) {
        int depth = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth = Math.max(0, depth - 1);
            } else if (c == ',' && depth == 0) {
                return i;
            }
        }
        return -1;
    }

    private record CompiledDeclaration(
            UiSelector selector,
            UiDeclaration declaration,
            int specificity,
            int order,
            String resolvedValue,
            int cascadeIndex) {
    }

    private record CompiledStylesheet(
            List<CompiledDeclaration> declarations,
            Map<String, List<CompiledDeclaration>> buckets) {
    }

    private static final class StyleEntry {
        private final UiState state;
        private final UiNode[] ancestorOrigins;
        private final UiComputedStyle style;
        private StyleEntry next;

        private StyleEntry(UiState state, UiNode[] ancestorOrigins, UiComputedStyle style) {
            this.state = state;
            this.ancestorOrigins = ancestorOrigins;
            this.style = style;
        }
    }
}
