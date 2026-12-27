package com.chat.upgrade.ui.api;

import com.chat.upgrade.ui.action.UiActionHandler;
import com.chat.upgrade.ui.action.UiActionHit;
import com.chat.upgrade.ui.action.UiActionRegistry;
import com.chat.upgrade.ui.binding.UiBindingFunction;
import com.chat.upgrade.ui.binding.UiBindingRegistry;
import com.chat.upgrade.ui.layout.UiLayoutBox;
import com.chat.upgrade.ui.layout.UiLayoutEngine;
import com.chat.upgrade.ui.layout.UiLayoutNode;
import com.chat.upgrade.ui.style.UiStylesheet;
import com.chat.upgrade.ui.style.UiStylesheetProvider;
import com.chat.upgrade.ui.style.UiThemeRegistry;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.chat.upgrade.ChatUpgrade;
import com.chat.upgrade.ui.render.UiBuiltins;
import com.chat.upgrade.ui.document.UiDocumentLoader;
import com.chat.upgrade.ui.document.UiDocumentMerger;
import com.chat.upgrade.ui.render.UiRenderer;
import com.chat.upgrade.ui.layout.UiRepeatExpander;
import com.chat.upgrade.ui.style.UiStyleResolver;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.render.McGraphics;
import com.chat.upgrade.api.platform.Platform;

/** Central registry, module loader and render entry point for config-driven UI. */
public final class UiRegistry {
    public static final UiRegistry INSTANCE = new UiRegistry();

    private final UiBindingRegistry bindings = new UiBindingRegistry();
    private final UiActionRegistry actions = new UiActionRegistry();
    private final UiNodeTypeRegistry nodeTypes = new UiNodeTypeRegistry();
    private final UiThemeRegistry themes = new UiThemeRegistry();
    private final List<UiStylesheetProvider> stylesheetProviders = new ArrayList<>();
    private final List<UiDocumentProvider> documentProviders = new ArrayList<>();
    private final List<UiOverrideProvider> overrideProviders = new ArrayList<>();
    private final Map<String, UiSurfaceRenderer> surfaces = new LinkedHashMap<>();
    private final Set<String> registeredModules = new LinkedHashSet<>();
    private final UiLayoutEngine layoutEngine = new UiLayoutEngine();
    private final UiRenderer renderer = new UiRenderer();
    private static final int MAX_RESOLVERS_PER_DOCUMENT = 128;
    private final Map<String, List<UiStyleResolver>> styleResolvers = new ConcurrentHashMap<>();
    private volatile Map<String, UiDocument> documents = Map.of();

    private UiRegistry() {
        UiBuiltins.register(bindings);
    }

    public synchronized void registerModule(UiModule module) {
        if (module == null || module.id() == null || module.id().isBlank()) {
            throw new IllegalArgumentException("UI module and module id are required");
        }
        if (!registeredModules.add(module.id())) {
            return;
        }
        module.register(new Registrar());
        if (!documents.isEmpty()) {
            reload();
        }
    }

    public synchronized void reload() {
        try {
            UiDocumentLoader loader = new UiDocumentLoader(uiDir());
            UiStylesheet global = UiStylesheet.empty();
            for (UiStylesheetProvider provider : stylesheetProviders) {
                if (provider != null) {
                    global = global.merge(provider.stylesheet());
                }
            }
            global = global.merge(loader.loadExternalTheme());
            Map<String, UiDocument> loaded = new LinkedHashMap<>();
            for (UiDocumentProvider provider : documentProviders) {
                if (provider == null) {
                    continue;
                }
                for (UiDocument document : provider.documents()) {
                    mergeInto(loaded, withGlobalStylesheet(document, global));
                }
            }
            for (UiDocument document : loader.loadExternalDocuments()) {
                mergeInto(loaded, withGlobalStylesheet(document, global));
            }
            for (UiDocument document : loader.loadExternalOverrides()) {
                mergeInto(loaded, withGlobalStylesheet(document, global));
            }
            for (UiOverrideProvider provider : overrideProviders) {
                if (provider == null) {
                    continue;
                }
                for (UiDocument document : provider.overrides()) {
                    mergeInto(loaded, withGlobalStylesheet(document, global));
                }
            }
            documents = Collections.unmodifiableMap(loaded);
            styleResolvers.clear();
            ChatUpgrade.LOGGER.info("chat-upgrade: loaded {} UI document(s)", documents.size());
        } catch (Exception exception) {
            ChatUpgrade.LOGGER.warn("chat-upgrade: failed to reload UI documents: {}", exception.getMessage());
        }
    }

    private static UiDocument withGlobalStylesheet(UiDocument document, UiStylesheet global) {
        if (document == null) {
            return null;
        }
        return document.withStylesheet(global.merge(document.stylesheet()));
    }

    public synchronized void ensureLoaded() {
        if (documents.isEmpty()) {
            reload();
        }
    }

    public Map<String, UiDocument> documents() {
        Map<String, UiDocument> current = documents;
        if (current.isEmpty()) {
            ensureLoaded();
            current = documents;
        }
        return current;
    }

    public UiDocument document(String id) {
        Map<String, UiDocument> current = documents;
        if (current.isEmpty()) {
            ensureLoaded();
            current = documents;
        }
        return current.get(id);
    }

    public Path uiDir() {
        try {
            return Platform.configDir().resolve("chat-upgrade").resolve("ui");
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private UiStyleResolver resolverFor(
            String documentId,
            UiStylesheet stylesheet,
            Map<String, String> runtimeVariables,
            Map<String, String> themeVariables) {
        List<UiStyleResolver> resolvers = styleResolvers.computeIfAbsent(documentId, ignored -> new ArrayList<>());
        synchronized (resolvers) {
            for (int i = resolvers.size() - 1; i >= 0; i--) {
                UiStyleResolver candidate = resolvers.get(i);
                if (candidate.stylesheet() == stylesheet
                        && candidate.matchesRuntime(runtimeVariables, themeVariables)) {
                    if (i != resolvers.size() - 1) {
                        resolvers.remove(i);
                        resolvers.add(candidate);
                    }
                    return candidate;
                }
            }
            UiStyleResolver created = new UiStyleResolver(stylesheet, runtimeVariables, themeVariables);
            resolvers.add(created);
            if (resolvers.size() > MAX_RESOLVERS_PER_DOCUMENT) {
                resolvers.remove(0);
            }
            return created;
        }
    }

    public UiRenderContext createContext(
            String documentId,
            McGraphics graphics,
            McFont font,
            int mouseX,
            int mouseY,
            float partialTick,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        UiDocument document = document(documentId);
        if (document == null) {
            return null;
        }
        UiStyleResolver resolver = resolverFor(documentId, document.stylesheet(), runtimeVariables, themes.variables());
        UiRenderContext context = new UiRenderContext(
                graphics,
                font,
                mouseX,
                mouseY,
                partialTick,
                document,
                resolver,
                bindings,
                actions,
                nodeTypes,
                layoutEngine,
                renderer,
                new UiPointerEvent(mouseX, mouseY, 0, 0));
        if (variables != null) {
            variables.forEach(context::putVariable);
        }
        return context;
    }

    public boolean render(
            String documentId,
            McGraphics graphics,
            McFont font,
            int mouseX,
            int mouseY,
            float partialTick,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        UiRenderContext context = createContext(
                documentId,
                graphics,
                font,
                mouseX,
                mouseY,
                partialTick,
                runtimeVariables,
                variables);
        if (context == null) {
            return false;
        }
        try {
            UiDocument expanded = UiRepeatExpander.expand(context.document(), context);
            renderer.render(expanded, context);
            return true;
        } catch (Exception exception) {
            ChatUpgrade.LOGGER.warn("chat-upgrade: failed to render UI document {}: {}", documentId, exception.getMessage());
            return false;
        }
    }

    public boolean renderSurface(
            String surfaceId,
            McGraphics graphics,
            McFont font,
            int mouseX,
            int mouseY,
            float partialTick,
            Map<String, Object> variables) {
        UiSurfaceRenderer surface = surfaces.get(surfaceId);
        if (surface == null) {
            ChatUpgrade.LOGGER.warn("chat-upgrade: no UI surface registered for {}", surfaceId);
            return false;
        }
        try {
            return surface.render(new UiSurfaceContext(graphics, font, mouseX, mouseY, partialTick, variables));
        } catch (Exception exception) {
            ChatUpgrade.LOGGER.warn("chat-upgrade: failed to render UI surface {}: {}", surfaceId, exception.getMessage());
            return false;
        }
    }

    public boolean dispatchPointer(
            String documentId,
            McGraphics graphics,
            McFont font,
            int mouseX,
            int mouseY,
            int button,
            Map<String, Object> variables) {
        return dispatchPointer(
                documentId,
                graphics,
                font,
                graphics == null ? 0 : graphics.guiWidth(),
                graphics == null ? 0 : graphics.guiHeight(),
                mouseX,
                mouseY,
                button,
                variables);
    }

    public boolean dispatchPointer(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            int mouseX,
            int mouseY,
            int button,
            Map<String, Object> variables) {
        return dispatchPointer(
                documentId,
                graphics,
                font,
                screenWidth,
                screenHeight,
                mouseX,
                mouseY,
                button,
                Map.of(),
                variables);
    }

    public boolean dispatchPointer(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            int mouseX,
            int mouseY,
            int button,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        UiRenderContext context = createContext(
                documentId,
                graphics,
                font,
                mouseX,
                mouseY,
                0.0F,
                runtimeVariables,
                variables);
        if (context == null) {
            return false;
        }
        UiDocument expanded = UiRepeatExpander.expand(context.document(), context);
        UiLayoutBox available = new UiLayoutBox(
                0.0F,
                0.0F,
                Math.max(0, screenWidth),
                Math.max(0, screenHeight));
        UiLayoutNode root = layoutEngine.layout(expanded.root(), context, available);
        int localsDepth = context.localsDepth();
        UiLayoutNode hit = findActionNode(root, context, mouseX, mouseY, "action");
        try {
            if (hit == null) {
                return false;
            }
            String action = context.evaluateString(hit.node().attribute("action"), hit.node(), hit.style());
            String args = hit.node().hasAttribute("action-args")
                    ? context.evaluateString(hit.node().attribute("action-args"), hit.node(), hit.style())
                    : "";
            context.executeAction(
                    action,
                    args,
                    hit.node(),
                    hit.style(),
                    hit.box(),
                    new UiPointerEvent(mouseX, mouseY, button, 0));
            return true;
        } finally {
            context.restoreLocals(localsDepth);
        }
    }

    public UiActionHit actionAt(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            int mouseX,
            int mouseY,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        UiRenderContext context = createContext(
                documentId,
                graphics,
                font,
                mouseX,
                mouseY,
                0.0F,
                runtimeVariables,
                variables);
        if (context == null) {
            return null;
        }
        UiDocument expanded = UiRepeatExpander.expand(context.document(), context);
        UiLayoutBox available = new UiLayoutBox(
                0.0F,
                0.0F,
                Math.max(0, screenWidth),
                Math.max(0, screenHeight));
        UiLayoutNode root = layoutEngine.layout(expanded.root(), context, available);
        int localsDepth = context.localsDepth();
        UiLayoutNode hit = findActionNode(root, context, mouseX, mouseY, "action");
        try {
            if (hit == null) {
                return null;
            }
            String action = context.evaluateString(hit.node().attribute("action"), hit.node(), hit.style());
            String args = hit.node().hasAttribute("action-args")
                    ? context.evaluateString(hit.node().attribute("action-args"), hit.node(), hit.style())
                    : "";
            return new UiActionHit(action, args, hit.box());
        } finally {
            context.restoreLocals(localsDepth);
        }
    }

    public boolean dispatchScroll(
            String documentId,
            McGraphics graphics,
            McFont font,
            int mouseX,
            int mouseY,
            double scrollY,
            Map<String, Object> variables) {
        return dispatchScroll(
                documentId,
                graphics,
                font,
                graphics == null ? 0 : graphics.guiWidth(),
                graphics == null ? 0 : graphics.guiHeight(),
                mouseX,
                mouseY,
                scrollY,
                variables);
    }

    public boolean dispatchScroll(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            int mouseX,
            int mouseY,
            double scrollY,
            Map<String, Object> variables) {
        return dispatchScroll(
                documentId,
                graphics,
                font,
                screenWidth,
                screenHeight,
                mouseX,
                mouseY,
                scrollY,
                Map.of(),
                variables);
    }

    public boolean dispatchScroll(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            int mouseX,
            int mouseY,
            double scrollY,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        UiRenderContext context = createContext(
                documentId,
                graphics,
                font,
                mouseX,
                mouseY,
                0.0F,
                runtimeVariables,
                variables);
        if (context == null) {
            return false;
        }
        context.putVariable("scrollY", scrollY);
        UiDocument expanded = UiRepeatExpander.expand(context.document(), context);
        UiLayoutBox available = new UiLayoutBox(
                0.0F,
                0.0F,
                Math.max(0, screenWidth),
                Math.max(0, screenHeight));
        UiLayoutNode root = layoutEngine.layout(expanded.root(), context, available);
        int localsDepth = context.localsDepth();
        UiLayoutNode hit = findActionNode(root, context, mouseX, mouseY, "action-scroll");
        try {
            if (hit == null) {
                return false;
            }
            String action = context.evaluateString(hit.node().attribute("action-scroll"), hit.node(), hit.style());
            String args = hit.node().hasAttribute("action-args")
                    ? context.evaluateString(hit.node().attribute("action-args"), hit.node(), hit.style())
                    : "";
            context.executeAction(
                    action,
                    args,
                    hit.node(),
                    hit.style(),
                    hit.box(),
                    new UiPointerEvent(mouseX, mouseY, 0, 0));
            return true;
        } finally {
            context.restoreLocals(localsDepth);
        }
    }

    public boolean hitTest(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            int mouseX,
            int mouseY,
            String targetId,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        UiRenderContext context = createContext(
                documentId,
                graphics,
                font,
                mouseX,
                mouseY,
                0.0F,
                runtimeVariables,
                variables);
        if (context == null) {
            return false;
        }
        UiDocument expanded = UiRepeatExpander.expand(context.document(), context);
        UiLayoutBox available = new UiLayoutBox(
                0.0F,
                0.0F,
                Math.max(0, screenWidth),
                Math.max(0, screenHeight));
        UiLayoutNode root = layoutEngine.layout(expanded.root(), context, available);
        return findNodeById(root, targetId, mouseX, mouseY) != null;
    }

    public UiLayoutBox boundsOf(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            String targetId,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        return boundsOfInternal(
                documentId,
                graphics,
                font,
                screenWidth,
                screenHeight,
                targetId,
                0,
                false,
                runtimeVariables,
                variables);
    }

    public UiLayoutBox boundsOfExpanded(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            String targetId,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        return boundsOfInternal(
                documentId,
                graphics,
                font,
                screenWidth,
                screenHeight,
                targetId,
                0,
                true,
                runtimeVariables,
                variables);
    }

    public UiLayoutBox boundsOfNth(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            String targetId,
            int occurrence,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        return boundsOfInternal(
                documentId,
                graphics,
                font,
                screenWidth,
                screenHeight,
                targetId,
                occurrence,
                true,
                runtimeVariables,
                variables);
    }

    private UiLayoutBox boundsOfInternal(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            String targetId,
            int occurrence,
            boolean expandRepeat,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        UiRenderContext context = createContext(
                documentId,
                graphics,
                font,
                0,
                0,
                0.0F,
                runtimeVariables,
                variables);
        if (context == null) {
            return null;
        }
        UiDocument document = expandRepeat
                ? UiRepeatExpander.expand(context.document(), context)
                : context.document();
        UiLayoutBox available = new UiLayoutBox(
                0.0F,
                0.0F,
                Math.max(0, screenWidth),
                Math.max(0, screenHeight));
        UiLayoutNode root = layoutEngine.layout(document.root(), context, available);
        UiLayoutNode node = occurrence <= 0
                ? findNodeById(root, targetId)
                : findNthNodeById(root, targetId, new int[] {occurrence});
        return node == null ? null : node.box();
    }

    public Map<String, List<UiLayoutBox>> layoutBoxes(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            Set<String> targetIds,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        UiRenderContext context = createContext(
                documentId,
                graphics,
                font,
                0,
                0,
                0.0F,
                runtimeVariables,
                variables);
        if (context == null || targetIds == null || targetIds.isEmpty()) {
            return Map.of();
        }
        UiDocument expanded = UiRepeatExpander.expand(context.document(), context);
        UiLayoutBox available = new UiLayoutBox(
                0.0F,
                0.0F,
                Math.max(0, screenWidth),
                Math.max(0, screenHeight));
        UiLayoutNode root = layoutEngine.layout(expanded.root(), context, available);
        Map<String, List<UiLayoutBox>> result = new LinkedHashMap<>();
        collectBoxes(root, targetIds, result);
        return result;
    }

    private void collectBoxes(
            UiLayoutNode node,
            Set<String> targetIds,
            Map<String, List<UiLayoutBox>> result) {
        if (node == null) {
            return;
        }
        String id = node.node().id();
        if (id != null && targetIds.contains(id)) {
            result.computeIfAbsent(id, key -> new ArrayList<>()).add(node.box());
        }
        for (UiLayoutNode child : node.children()) {
            collectBoxes(child, targetIds, result);
        }
    }

    private UiLayoutNode findNthNodeById(UiLayoutNode node, String targetId, int[] remaining) {
        if (node == null) {
            return null;
        }
        if (targetId != null && targetId.equals(node.node().id())) {
            if (remaining[0] == 0) {
                return node;
            }
            remaining[0]--;
        }
        for (UiLayoutNode child : node.children()) {
            UiLayoutNode found = findNthNodeById(child, targetId, remaining);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private UiLayoutNode findNodeById(UiLayoutNode node, String targetId) {
        if (node == null) {
            return null;
        }
        if (targetId != null && targetId.equals(node.node().id())) {
            return node;
        }
        for (UiLayoutNode child : node.children()) {
            UiLayoutNode found = findNodeById(child, targetId);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private UiLayoutNode findNodeById(UiLayoutNode node, String targetId, int mouseX, int mouseY) {
        if (node == null) {
            return null;
        }
        if (targetId != null && targetId.equals(node.node().id())
                && !node.box().isEmpty()
                && node.box().contains(mouseX, mouseY)) {
            return node;
        }
        for (UiLayoutNode child : node.children()) {
            UiLayoutNode found = findNodeById(child, targetId, mouseX, mouseY);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private UiLayoutNode findActionNode(
            UiLayoutNode node,
            UiRenderContext context,
            int mouseX,
            int mouseY,
            String attribute) {
        if (node == null || node.box().isEmpty() || !node.box().contains(mouseX, mouseY)) {
            return null;
        }
        int localsDepth = context.localsDepth();
        context.pushLocals(node.node());
        boolean found = false;
        try {
            UiNode uiNode = node.node();
            if (uiNode.hasAttribute("visible")
                    && !context.evaluateBoolean(uiNode.visibleExpression(), uiNode, node.style(), false)) {
                return null;
            }
            if ("none".equalsIgnoreCase(node.style().get("pointer-events", "auto"))) {
                return null;
            }
            List<UiLayoutNode> children = node.children();
            for (int i = children.size() - 1; i >= 0; i--) {
                UiLayoutNode hit = findActionNode(children.get(i), context, mouseX, mouseY, attribute);
                if (hit != null) {
                    found = true;
                    return hit;
                }
            }
            if (uiNode.hasAttribute(attribute) && !uiNode.attribute(attribute).isBlank()) {
                found = true;
                return node;
            }
            return null;
        } finally {
            if (!found) {
                context.restoreLocals(localsDepth);
            }
        }
    }

    public void registerBinding(String name, UiBindingFunction function) {
        bindings.register(name, function);
    }

    public void registerAction(String name, UiActionHandler handler) {
        actions.register(name, handler);
    }

    public void registerNodeType(String type, UiNodeRenderer renderer) {
        nodeTypes.register(type, renderer);
    }

    public void registerStylesheetProvider(UiStylesheetProvider provider) {
        if (provider != null) {
            stylesheetProviders.add(provider);
        }
    }

    public void registerDocumentProvider(UiDocumentProvider provider) {
        if (provider != null) {
            documentProviders.add(provider);
        }
    }

    public void registerOverrideProvider(UiOverrideProvider provider) {
        if (provider != null) {
            overrideProviders.add(provider);
        }
    }

    public void registerThemeVariable(String name, String value) {
        themes.register(name, value);
    }

    public void registerSurface(String id, UiSurfaceRenderer renderer) {
        if (id == null || id.isBlank() || renderer == null) {
            throw new IllegalArgumentException("surface id and renderer are required");
        }
        surfaces.put(id, renderer);
    }

    public UiBindingRegistry bindings() {
        return bindings;
    }

    public UiActionRegistry actions() {
        return actions;
    }

    public UiNodeTypeRegistry nodeTypes() {
        return nodeTypes;
    }

    public UiThemeRegistry themes() {
        return themes;
    }

    public Map<String, UiSurfaceRenderer> surfaces() {
        return Collections.unmodifiableMap(surfaces);
    }

    private static void mergeInto(Map<String, UiDocument> documents, UiDocument document) {
        if (document == null) {
            return;
        }
        UiDocument existing = documents.get(document.id());
        if (existing == null) {
            documents.put(document.id(), document);
        } else {
            documents.put(document.id(), UiDocumentMerger.merge(existing, document));
        }
    }

    private final class Registrar implements UiRegistrar {
        @Override
        public void globalStylesheet(UiStylesheetProvider provider) {
            registerStylesheetProvider(provider);
        }

        @Override
        public void documentProvider(UiDocumentProvider provider) {
            registerDocumentProvider(provider);
        }

        @Override
        public void overrideProvider(UiOverrideProvider provider) {
            registerOverrideProvider(provider);
        }

        @Override
        public void binding(String name, UiBindingFunction function) {
            registerBinding(name, function);
        }

        @Override
        public void action(String name, UiActionHandler handler) {
            registerAction(name, handler);
        }

        @Override
        public void nodeType(String type, UiNodeRenderer renderer) {
            registerNodeType(type, renderer);
        }

        @Override
        public void themeVariable(String name, String value) {
            registerThemeVariable(name, value);
        }

        @Override
        public void surface(String id, UiSurfaceRenderer renderer) {
            registerSurface(id, renderer);
        }
    }
}
