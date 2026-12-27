package com.chat.upgrade.ui.api;

import com.chat.upgrade.ui.action.UiActionHit;
import com.chat.upgrade.ui.action.UiActionRegistry;
import com.chat.upgrade.ui.binding.UiBindingRegistry;
import com.chat.upgrade.ui.layout.UiLayoutBox;
import com.chat.upgrade.ui.layout.UiLayoutEngine;
import com.chat.upgrade.ui.layout.UiLayoutNode;
import com.chat.upgrade.ui.style.UiColorParser;
import com.chat.upgrade.ui.style.UiComputedStyle;
import com.chat.upgrade.ui.style.UiStylesheet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.chat.upgrade.bootstrap.ChatUpgradeConfig;
import com.chat.upgrade.feature.ui.ChatUpgradeUiModule;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.feature.ui.view.ChatComposerView;
import com.chat.upgrade.feature.ui.view.ChatSurfaceView;
import com.chat.upgrade.feature.chat.input.ChatComposerToolbar;
import com.chat.upgrade.feature.chat.viewport.RichChatMediaLayout;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceSnapshot;
import com.chat.upgrade.feature.chat.surface.ChatPanelGeometry;
import com.chat.upgrade.feature.chat.surface.ChatPresentationMode;
import com.chat.upgrade.feature.chat.surface.ChatSurfaceFrame;
import com.chat.upgrade.feature.chat.surface.ChatUiPreferences;
import com.chat.upgrade.ui.layout.UiBounds;
import com.chat.upgrade.feature.settings.ChatSettingsOverlay;
import com.chat.upgrade.ui.render.UiBuiltins;
import com.chat.upgrade.ui.document.UiCssParser;
import com.chat.upgrade.ui.document.UiDocumentLoader;
import com.chat.upgrade.ui.document.UiDocumentMerger;
import com.chat.upgrade.ui.render.UiRenderer;
import com.chat.upgrade.ui.layout.UiRepeatExpander;
import com.chat.upgrade.ui.document.UiResourceDocumentProvider;
import com.chat.upgrade.ui.style.UiStyleResolver;
import com.chat.upgrade.ui.document.UiXmlParser;

final class UiFrameworkTest {

    @Test
    void builtInResourcesLoadWithSeparateXmlAndCss() {
        ChatUpgradeUiModule.register();
        UiDocument surface = UiRegistry.INSTANCE.document(UiDocuments.CHAT_SURFACE);

        assertNotNull(surface);
        assertNotNull(surface.node("chat-panel"));
        assertNotNull(surface.node("panel-background"));
        assertNotNull(surface.node("panel-content"));
        assertNotNull(surface.node("surface-title"));
        assertTrue(surface.stylesheet().rules().size() >= 6);
        assertTrue(surface.stylesheet().variables().containsKey("--panel-background"));
    }

    @Test
    void mediaCardGeometryComesFromDeclarativeLayout() {
        ChatUpgradeUiModule.register();
        UiBounds card = UiBounds.ofSize(10, 20, 132, 42);
        RichChatMediaLayout.AudioGeometry audio = RichChatMediaLayout.audio(card, false);
        assertEquals(16, audio.title().left());
        assertEquals(25, audio.title().top());
        assertEquals(142 - 56, audio.title().right());
        assertEquals(16, audio.play().left());
        assertEquals(40, audio.play().top());
        assertEquals(18, audio.play().width());
        assertEquals(142 - 52, audio.loop().left());
        assertEquals(142 - 36, audio.open().left());
        assertEquals(142 - 20, audio.popout().left());
        assertEquals(40, audio.progress().left());
        assertEquals(142 - 6, audio.progress().right());
        assertEquals(45, audio.progress().top());
        assertEquals(40, audio.currentTime().left());
        assertEquals(51, audio.currentTime().top());
        assertEquals(0, audio.durationTime().width());

        RichChatMediaLayout.AudioGeometry compact = RichChatMediaLayout.audio(card, true);
        assertEquals(16, compact.play().left());
        assertEquals(22, compact.play().top());
        assertEquals(26, compact.play().width());
        assertEquals(47, compact.title().left());
        assertEquals(142 - 19, compact.title().right());
        assertEquals(142 - 16, compact.popout().left());
        assertEquals(47, compact.progress().left());
        assertEquals(142 - 38, compact.progress().right());
        assertEquals(40, compact.progress().top());
        assertEquals(142 - 34, compact.durationTime().left());
        assertEquals(28, compact.durationTime().width());
        assertEquals(0, compact.loop().width());

        RichChatMediaLayout.VideoGeometry video = RichChatMediaLayout.video(card, null, 1000, 2000, 16, 9, false);
        assertEquals(10, video.preview().left());
        assertEquals(20, video.preview().top());
        assertEquals(142, video.preview().right());
        assertEquals(38, video.preview().bottom());
        assertEquals(16, video.play().left());
        assertEquals(41, video.play().top());
        assertEquals(18, video.play().width());
        assertEquals(142 - 6, video.open().right());
        assertEquals(20, video.titleScrim().top());
        assertEquals(38, video.titleScrim().bottom());
        assertEquals(44, video.controlsScrim().top());
        assertEquals(62, video.controlsScrim().bottom());
    }

    @Test
    void messageLayoutDocumentComputesLanesAndStacks() {
        ChatUpgradeUiModule.register();
        Map<String, String> runtime = new java.util.LinkedHashMap<>();
        runtime.put("--text-left", "0px");
        runtime.put("--text-width", "200px");
        runtime.put("--avatar-size", "18px");
        runtime.put("--identity-gutter-extra", "6px");
        runtime.put("--content-width-percent", "90");
        runtime.put("--bubble-padding", "4px");
        runtime.put("--entry-height", "9px");
        runtime.put("--node-gap", "3px");
        runtime.put("--message-top", "10px");
        runtime.put("--metadata-label-width", "40px");
        runtime.put("--background-inset-left", "4px");
        runtime.put("--background-inset-right", "8px");
        Map<String, Object> variables = new java.util.LinkedHashMap<>();
        variables.put("messageClass", "has-identity has-metadata metadata-inline has-text");
        variables.put("metadataLabel", "Alice");
        variables.put("messageReplyLines", List.of());
        variables.put("messageTextFirstLine", List.of(Map.of("text", "hello", "width", 30, "height", 9)));
        variables.put("messageTextRestLines", List.of());
        variables.put("messageAttachments", List.of());
        Map<String, List<UiLayoutBox>> boxes = UiRuntime.layoutBoxes(
                UiDocuments.CHAT_MESSAGE,
                null,
                null,
                0,
                0,
                Set.of(
                        "message-background",
                        "message-identity",
                        "message-metadata",
                        "message-content",
                        "message-body",
                        "message-text-line"),
                runtime,
                variables);
        UiLayoutBox background = boxes.get("message-background").get(0);
        assertEquals(-4.0F, background.x(), 0.01F);
        assertEquals(10.0F, background.y(), 0.01F);
        assertEquals(212.0F, background.width(), 0.01F);
        assertEquals(18.0F, background.height(), 0.01F);
        UiLayoutBox identity = boxes.get("message-identity").get(0);
        assertEquals(0.0F, identity.x(), 0.01F);
        assertEquals(10.0F, identity.y(), 0.01F);
        assertEquals(18.0F, identity.width(), 0.01F);
        UiLayoutBox metadata = boxes.get("message-metadata").get(0);
        assertEquals(28.0F, metadata.x(), 0.01F);
        assertEquals(14.0F, metadata.y(), 0.01F);
        assertEquals(40.0F, metadata.width(), 0.01F);
        UiLayoutBox content = boxes.get("message-content").get(0);
        assertEquals(28.0F, content.x(), 0.01F);
        assertEquals(14.0F, content.y(), 0.01F);
        assertEquals(150.4F, content.width(), 0.01F);
        UiLayoutBox body = boxes.get("message-body").get(0);
        assertEquals(74.0F, body.x(), 0.01F);
        assertEquals(14.0F, body.y(), 0.01F);
        assertEquals(104.4F, body.width(), 0.01F);
        UiLayoutBox line = boxes.get("message-text-line").get(0);
        assertEquals(74.0F, line.x(), 0.01F);
        assertEquals(14.0F, line.y(), 0.01F);
        assertEquals(30.0F, line.width(), 0.01F);
        assertEquals(9.0F, line.height(), 0.01F);
    }

    @Test
    void emojiPickerLayoutUsesCssScale() {
        ChatUpgradeUiModule.register();
        Map<String, String> runtime = new java.util.LinkedHashMap<>();
        runtime.put("--emoji-scale", "100");
        runtime.put("--emoji-radius", "4px");
        runtime.put("--emoji-border-width", "1px");
        runtime.put("--emoji-anchor-x", "100");
        runtime.put("--emoji-anchor-y", "200");
        runtime.put("--emoji-anchor-width", "20");
        runtime.put("--emoji-group-scroll", "0");
        runtime.put("--emoji-grid-scroll", "0");
        UiLayoutBox panel = UiRuntime.boundsOf(
                UiDocuments.EMOJI_PICKER, null, null, 800, 600, "panel", runtime, Map.of());
        assertNotNull(panel);
        assertEquals(300.0F, panel.width(), 0.01F);
        assertEquals(172.0F, panel.height(), 0.01F);
        UiLayoutBox tabStep = UiRuntime.boundsOf(
                UiDocuments.EMOJI_PICKER, null, null, 800, 600, "tab-step", runtime, Map.of());
        assertNotNull(tabStep);
        assertEquals(28.0F, tabStep.height(), 0.01F);
        UiLayoutBox gridStep = UiRuntime.boundsOf(
                UiDocuments.EMOJI_PICKER, null, null, 800, 600, "grid-step", runtime, Map.of());
        assertNotNull(gridStep);
        assertEquals(18.0F, gridStep.height(), 0.01F);
    }

    @Test
    void allBuiltInDocumentsLoadWithStylesheets() {
        ChatUpgradeUiModule.register();
        Map<String, UiDocument> documents = UiRegistry.INSTANCE.documents();
        for (String id : UiDocuments.ALL) {
            UiDocument document = documents.get(id);
            assertNotNull(document, id);
            assertNotNull(document.root(), id);
            assertFalse(document.stylesheet().rules().isEmpty(), id);
        }
    }

    @Test
    void externalDocumentSupportsSeparateCssAndOverridesDirectory(@TempDir Path directory) throws Exception {
        Files.writeString(directory.resolve("theme.css"), ":root { --accent: #123456; }");
        Files.writeString(directory.resolve("demo.ui.xml"), """
                <ui id="demo">
                    <panel id="root">
                        <text id="title" text="Base"/>
                    </panel>
                </ui>
                """);
        Files.writeString(directory.resolve("demo.css"), "#title { color: var(--accent); }");
        Files.createDirectories(directory.resolve("overrides"));
        Files.writeString(directory.resolve("overrides/demo.ui.xml"), """
                <ui id="demo">
                    <panel id="root">
                        <text id="title" text="Override"/>
                    </panel>
                </ui>
                """);

        UiDocumentLoader loader = new UiDocumentLoader(directory);
        UiStylesheet theme = loader.loadExternalTheme();
        UiDocument demo = loader.loadExternalDocuments().get(0);
        demo = demo.withStylesheet(theme.merge(demo.stylesheet()));
        demo = UiDocumentMerger.merge(demo, loader.loadExternalOverrides().get(0));

        assertNotNull(demo);
        assertEquals("Override", demo.node("title").attribute("text"));
        assertEquals("#123456", demo.stylesheet().variables().get("--accent"));
        UiStyleResolver resolver = new UiStyleResolver(demo.stylesheet(), Map.of());
        UiComputedStyle style = resolver.resolve(demo.node("title"), List.of(demo.node("root")), UiState.EMPTY);
        assertEquals(0xFF123456, style.getColor("color", 0));
    }

    @Test
    void externalThemeOverridesRuntimeDefaultsAndEmbeddedStyleWorks(@TempDir Path directory) throws Exception {
        Files.writeString(directory.resolve("theme.css"), ":root { --panel-background: #445566; }");
        Files.writeString(directory.resolve("single.ui.xml"), """
                <ui id="single">
                    <style>#box { background-color: #778899; }</style>
                    <panel id="box"/>
                </ui>
                """);

        UiDocumentLoader loader = new UiDocumentLoader(directory);
        UiStylesheet externalTheme = loader.loadExternalTheme();
        UiStylesheet builtinTheme = new UiResourceStylesheetProvider(
                "assets/chatupgrade/ui/",
                "theme.css").stylesheet();
        UiDocument surface = new UiResourceDocumentProvider(
                "assets/chatupgrade/ui/",
                List.of(UiDocuments.CHAT_SURFACE),
                UiDocuments.resourcePaths()).documents().get(0);
        UiDocument mergedSurface = surface.withStylesheet(
                builtinTheme.merge(externalTheme).merge(surface.stylesheet()));
        UiStyleResolver surfaceResolver = new UiStyleResolver(
                mergedSurface.stylesheet(),
                Map.of("--runtime-panel-background", "#112233"));
        assertEquals(
                0xFF445566,
                surfaceResolver.resolve(
                        mergedSurface.node("panel-background"),
                        List.of(mergedSurface.node("chat-panel")),
                        UiState.EMPTY).getBackgroundColor(0));

        UiDocument single = loader.loadExternalDocuments().get(0);
        single = single.withStylesheet(externalTheme.merge(single.stylesheet()));
        UiStyleResolver singleResolver = new UiStyleResolver(single.stylesheet(), Map.of());
        assertEquals(
                0xFF778899,
                singleResolver.resolve(single.node("box"), List.of(single.root()), UiState.EMPTY).getBackgroundColor(0));
    }

    @Test
    void malformedExternalDocumentDoesNotBreakOtherDocuments(@TempDir Path directory) throws Exception {
        Files.writeString(directory.resolve("broken.ui.xml"), "<ui id=\"broken\"><panel></ui>");
        Files.writeString(directory.resolve("good.ui.xml"), "<ui id=\"good\"><panel id=\"root\"/></ui>");

        ChatUpgradeUiModule.register();
        List<UiDocument> external = new UiDocumentLoader(directory).loadExternalDocuments();
        Map<String, UiDocument> documents = new java.util.LinkedHashMap<>(UiRegistry.INSTANCE.documents());
        for (UiDocument document : external) {
            documents.put(document.id(), document);
        }

        assertTrue(documents.containsKey(UiDocuments.CHAT_SURFACE));
        assertTrue(documents.containsKey("good"));
        assertFalse(documents.containsKey("broken"));
    }

    @Test
    void xmlParserRejectsDoctypeAndMalformedXml() {
        assertThrows(UiConfigException.class, () -> UiXmlParser.parse(
                "<!DOCTYPE ui [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]><ui id=\"x\">&xxe;</ui>",
                "test"));
        assertThrows(UiConfigException.class, () -> UiXmlParser.parse("<ui id=\"x\"><panel></ui>", "test"));
    }

    @Test
    void cssCascadeSupportsVariablesSpecificityAndStates() {
        UiStylesheet stylesheet = UiCssParser.parse("""
                :root { --accent: #ff0000; }
                .panel { background-color: #0000ff; }
                #panel { background-color: var(--accent); padding: 4px; border-color: var(--runtime-border, #000000); }
                #panel:hover { background-color: #00ff00; }
                """, "test");
        UiNode node = new UiNode("panel", "panel", Set.of("panel"), Map.of(), List.of(), "test");
        UiStyleResolver resolver = new UiStyleResolver(stylesheet, Map.of());

        UiComputedStyle normal = resolver.resolve(node, List.of(), UiState.EMPTY);
        assertEquals(0xFFFF0000, normal.getBackgroundColor(0));
        assertEquals(4, normal.getEdges("padding").left(100));

        UiComputedStyle hover = resolver.resolve(node, List.of(), UiState.of("hover"));
        assertEquals(0xFF00FF00, hover.getBackgroundColor(0));

        UiStyleResolver runtime = new UiStyleResolver(stylesheet, Map.of("--accent", "#00ff00", "--runtime-border", "#00ff00"));
        UiComputedStyle runtimeStyle = runtime.resolve(node, List.of(), UiState.EMPTY);
        assertEquals(0xFFFF0000, runtimeStyle.getBackgroundColor(0));
        assertEquals(0xFF00FF00, runtimeStyle.getColor("border-color", 0));
    }

    @Test
    void inlineStyleOverridesRulesAndKeepsDeclarationOrder() {
        UiStylesheet stylesheet = UiCssParser.parse("#panel { background-color: #333333; }", "test");
        UiNode node = new UiNode(
                "panel",
                "panel",
                Set.of(),
                Map.of("style", "background-color: #111111; background-color: #222222;"),
                List.of(),
                "test");
        UiComputedStyle style = new UiStyleResolver(stylesheet, Map.of()).resolve(node, List.of(), UiState.EMPTY);
        assertEquals(0xFF222222, style.getBackgroundColor(0));
    }

    @Test
    void selectorSupportsDescendantChildClassAndPseudo() {
        UiStylesheet stylesheet = UiCssParser.parse("""
                .row .label { color: #112233; }
                .label:hover { color: #445566; }
                """, "test");
        UiNode root = new UiNode("panel", "root", Set.of(), Map.of(), List.of(), "test");
        UiNode row = new UiNode("panel", "row", Set.of("row"), Map.of(), List.of(), "test");
        UiNode label = new UiNode("text", "label", Set.of("label"), Map.of(), List.of(), "test");
        UiStyleResolver resolver = new UiStyleResolver(stylesheet, Map.of());

        assertEquals(0xFF112233, resolver.resolve(label, List.of(root, row), UiState.EMPTY).getColor("color", 0));
        assertEquals(0xFF445566, resolver.resolve(label, List.of(root, row), UiState.of("hover")).getColor("color", 0));
    }

    @Test
    void documentMergerSupportsIdMergeInsertAndRemove() {
        UiDocument base = UiXmlParser.parse("""
                <ui id="demo">
                    <panel id="root">
                        <text id="title" text="A"/>
                        <panel id="remove-me"/>
                    </panel>
                </ui>
                """, "base");
        UiDocument override = UiXmlParser.parse("""
                <ui id="demo">
                    <panel id="root">
                        <text id="title" text="B"/>
                        <panel id="remove-me" remove="true"/>
                        <panel id="extra" insert-after="title"/>
                    </panel>
                </ui>
                """, "override");

        UiDocument merged = UiDocumentMerger.merge(base, override);

        assertEquals("B", merged.node("title").attribute("text"));
        assertNull(merged.node("remove-me"));
        assertNotNull(merged.node("extra"));
        assertEquals(1, merged.node("root").indexOfChild("extra"));
    }

    @Test
    void expressionsResolveBindingsAndVariables() {
        UiDocument document = UiXmlParser.parse("<ui id=\"demo\"><text id=\"t\" text=\"Hello {var:name}\"/></ui>", "test");
        UiBindingRegistry bindings = new UiBindingRegistry();
        UiBuiltins.register(bindings);
        UiRenderContext context = context(document, bindings, Map.of("name", "World"));
        UiNode node = document.node("t");

        assertEquals("Hello World", context.evaluateString(node.attribute("text"), node, new UiComputedStyle(Map.of())));
        assertEquals("fallback", context.evaluateString("{default:{var:missing},fallback}", node, new UiComputedStyle(Map.of())));
    }

    @Test
    void layoutEngineSupportsRowGapPaddingAndAbsoluteBounds() {
        UiDocument document = UiXmlParser.parse("""
                <ui id="layout">
                    <panel id="root" style="width: 200px; height: 100px; padding: 10px; flex-direction: row; gap: 5px;">
                        <panel id="a" style="width: 50px; height: 20px;"/>
                        <panel id="b" style="width: 30px; height: 20px;"/>
                        <panel id="floating" bounds="{literalBounds}" style="position: absolute;"/>
                    </panel>
                </ui>
                """, "test");
        UiBindingRegistry bindings = new UiBindingRegistry();
        bindings.register("literalBounds", (context, args) -> new UiLayoutBox(12, 34, 56, 78));
        UiRenderContext context = context(document, bindings, Map.of());
        UiLayoutNode root = new UiLayoutEngine().layout(document.root(), context, new UiLayoutBox(0, 0, 400, 300));

        UiLayoutNode panel = find(root, "root");
        UiLayoutNode a = find(root, "a");
        UiLayoutNode b = find(root, "b");
        UiLayoutNode floating = find(root, "floating");

        assertNotNull(panel);
        assertEquals(200.0F, panel.box().width());
        assertEquals(10.0F, a.box().x());
        assertEquals(10.0F, a.box().y());
        assertEquals(50.0F, a.box().width());
        assertEquals(65.0F, b.box().x());
        assertEquals(12.0F, floating.box().x());
        assertEquals(34.0F, floating.box().y());
        assertEquals(56.0F, floating.box().width());
        assertEquals(78.0F, floating.box().height());
    }

    @Test
    void builtInChatSurfaceDocumentLaysOutWithRegisteredBindings() {
        ChatUpgradeUiModule.register();
        UiRegistry manager = UiRegistry.INSTANCE;
        UiDocument document = manager.document(UiDocuments.CHAT_SURFACE);
        assertNotNull(document);
        ChatUpgradeConfig config = ChatUpgradeConfig.get();
        ChatSurfaceFrame frame = new ChatSurfaceFrame(
                ChatPresentationMode.OPEN_PANEL,
                new ChatPanelGeometry(4, 100, 360, 220),
                false,
                ChatAppearanceSnapshot.from(config),
                ChatUiPreferences.from(config),
                false,
                800,
                600);
        Map<String, String> runtime = new java.util.LinkedHashMap<>(ChatSurfaceView.runtimeVariables(frame));
        runtime.put("--runtime-panel-background", "#112233");
        runtime.put("--surface-panel-background", "#112233");
        UiRenderContext context = manager.createContext(
                UiDocuments.CHAT_SURFACE,
                null,
                null,
                0,
                0,
                0.0F,
                runtime,
                Map.of("frame", frame, "empty", false));
        assertNotNull(context);
        UiLayoutNode root = context.layoutEngine().layout(document.root(), context, new UiLayoutBox(0, 0, 800, 600));

        assertEquals(800.0F, root.box().width());
        assertEquals(600.0F, root.box().height());
        UiLayoutNode panel = find(root, "chat-panel");
        UiLayoutNode background = find(root, "panel-background");
        UiLayoutNode content = find(root, "panel-content");
        UiLayoutNode contentArea = find(root, "content-area");
        UiLayoutNode timeline = find(root, "timeline-background");
        UiLayoutNode title = find(root, "surface-title");
        UiLayoutNode timelineState = find(root, "timeline-state");

        assertNotNull(panel);
        assertNotNull(background);
        assertNotNull(content);
        assertNotNull(contentArea);
        assertNotNull(timeline);
        assertNotNull(title);
        assertNotNull(timelineState);
        assertEquals(4.0F, panel.box().x());
        assertEquals(100.0F, panel.box().y());
        assertEquals(360.0F, panel.box().width());
        assertEquals(220.0F, panel.box().height());
        assertEquals(360.0F, background.box().width());
        assertEquals(360.0F, content.box().width());
        assertEquals(360.0F, contentArea.box().width());
        assertEquals(220.0F, contentArea.box().height());
        assertEquals(360.0F, timeline.box().width());
        assertEquals(
                frame.appearance().vanillaStyleInput() ? 202.0F : 140.0F,
                timeline.box().height());
        assertTrue(title.box().width() > 0.0F);
        assertEquals(0xFF112233, context.resolveStyle(background.node(), List.of(panel.node()), UiState.EMPTY).getBackgroundColor(0));
    }

    @Test
    void builtInChatSurfaceReservesSidebarWidthWhenGroupingVisible() {
        ChatUpgradeUiModule.register();
        UiRegistry manager = UiRegistry.INSTANCE;
        UiDocument document = manager.document(UiDocuments.CHAT_SURFACE);
        assertNotNull(document);
        ChatUpgradeConfig config = ChatUpgradeConfig.get();
        ChatUiPreferences preferences = new ChatUiPreferences(
                "",
                false,
                false,
                ChatUpgradeConfig.MentionNotificationMode.SOUND,
                false,
                true,
                ChatUpgradeConfig.MessageGroupPosition.LEFT,
                ChatUpgradeConfig.DEFAULT_PRIVATE_MESSAGE_COMMAND);
        ChatSurfaceFrame frame = new ChatSurfaceFrame(
                ChatPresentationMode.OPEN_PANEL,
                new ChatPanelGeometry(4, 100, 360, 220),
                false,
                ChatAppearanceSnapshot.from(config),
                preferences,
                true,
                800,
                600);
        UiRenderContext context = manager.createContext(
                UiDocuments.CHAT_SURFACE,
                null,
                null,
                0,
                0,
                0.0F,
                ChatSurfaceView.runtimeVariables(frame),
                Map.of("frame", frame, "empty", false));
        assertNotNull(context);
        UiLayoutNode root = context.layoutEngine().layout(document.root(), context, new UiLayoutBox(0, 0, 800, 600));
        UiLayoutNode sidebar = find(root, "message-group-sidebar");
        UiLayoutNode contentArea = find(root, "content-area");
        UiLayoutNode sidebarContent = find(root, "sidebar-content");
        UiLayoutNode headerFill = find(root, "header-fill");
        UiLayoutNode headerHit = find(root, "header-background");
        UiLayoutNode settingsButton = find(root, "settings-button");
        UiLayoutNode title = find(root, "surface-title");

        assertNotNull(sidebar);
        assertNotNull(contentArea);
        assertNotNull(sidebarContent);
        assertNotNull(headerFill);
        assertNotNull(headerHit);
        assertNotNull(settingsButton);
        assertNotNull(title);
        assertEquals(104.0F, sidebar.box().width());
        assertEquals(220.0F, sidebar.box().height());
        assertEquals(256.0F, contentArea.box().width());
        assertEquals(220.0F, contentArea.box().height());
        assertEquals(94.0F, sidebarContent.box().width());
        assertEquals(4.0F, headerFill.box().x());
        assertEquals(360.0F, headerFill.box().width());
        assertEquals(108.0F, headerHit.box().x());
        assertEquals(256.0F, headerHit.box().width());
        assertEquals(7.0F, settingsButton.box().x());
        assertEquals(102.0F, settingsButton.box().y());
        assertEquals(25.0F, title.box().x());
        assertEquals(7.0F, frame.settingsButtonBounds().left());
        assertEquals(102.0F, frame.settingsButtonBounds().top());
        assertEquals(108.0F, frame.headerBounds().left());
        assertEquals(256.0F, frame.headerBounds().width());
    }

    @Test
    void cssSupportsLonghandEdgesAndFunctionBorderRadius() {
        UiStylesheet stylesheet = UiCssParser.parse("""
                #panel {
                    padding: 1px 2px;
                    padding-left: 7px;
                    margin: 2px;
                    margin-top: 5px;
                    border-radius: min(4px, 10px);
                    border-color: rgba(24, 29, 38, 0.878);
                }
                """, "test");
        UiNode node = new UiNode("panel", "panel", Set.of(), Map.of(), List.of(), "test");
        UiComputedStyle style = new UiStyleResolver(stylesheet, Map.of()).resolve(node, List.of(), UiState.EMPTY);
        assertEquals(7, style.getEdges("padding").left(100));
        assertEquals(2, style.getEdges("padding").right(100));
        assertEquals(5, style.getEdges("margin").top(100));
        assertEquals(2, style.getEdges("margin").bottom(100));
        assertEquals(4, style.getBorderRadius(0));
        assertEquals(0xE0181D26, style.getBorderColor(0));
    }

    @Test
    void builtInComposerDocumentLaysOutToolbarAndAttachments() {
        ChatUpgradeUiModule.register();
        UiRegistry manager = UiRegistry.INSTANCE;
        UiDocument document = manager.document(UiDocuments.CHAT_COMPOSER);
        assertNotNull(document);
        Map<String, Object> variables = new java.util.LinkedHashMap<>();
        variables.put("composerBounds", UiBounds.ofSize(10, 200, 300, 62));
        variables.put("composerClass", "merged");
        variables.put("toolbarState", new ChatComposerToolbar.State(true, true, false, false, true, true, true, true));
        variables.put("drafts", List.of());
        variables.put("replyTarget", null);
        UiRenderContext context = manager.createContext(
                UiDocuments.CHAT_COMPOSER,
                null,
                null,
                0,
                0,
                0.0F,
                Map.of(
                        "--composer-x", "10px",
                        "--composer-y", "200px",
                        "--composer-width", "300px",
                        "--composer-height", "62px"),
                variables);
        assertNotNull(context);
        UiDocument expanded = UiRepeatExpander.expand(document, context);
        UiLayoutNode root = context.layoutEngine().layout(expanded.root(), context, new UiLayoutBox(0, 0, 800, 600));
        UiLayoutNode composer = find(root, "composer");
        UiLayoutNode toolbar = find(root, "toolbar-row");
        UiLayoutNode emoji = find(root, "toolbar-emoji");
        UiLayoutNode attachments = find(root, "attachments");
        UiLayoutNode right = find(root, "toolbar-right");

        assertNotNull(composer);
        assertNotNull(toolbar);
        assertNotNull(emoji);
        assertNotNull(attachments);
        assertNotNull(right);
        assertEquals(10.0F, composer.box().x());
        assertEquals(200.0F, composer.box().y());
        assertEquals(300.0F, composer.box().width());
        assertEquals(62.0F, composer.box().height());
        assertEquals(16.0F, toolbar.box().x());
        assertEquals(204.0F, toolbar.box().y(), "toolbar=" + toolbar.box() + " composer=" + composer.box());
        assertEquals(288.0F, toolbar.box().width());
        assertEquals(18.0F, toolbar.box().height());
        assertEquals(60.0F, emoji.box().x());
        assertEquals(204.0F, emoji.box().y());
        assertEquals(82.0F, attachments.box().x());
        assertEquals(178.0F, attachments.box().width());
        assertEquals(264.0F, right.box().x());
        assertEquals(40.0F, right.box().width());
    }

    @Test
    void composerToolbarActionsHitAtRenderedComposerPosition() {
        ChatUpgradeUiModule.register();
        UiBounds composerBounds = UiBounds.ofSize(10, 200, 300, 62);
        Map<String, Object> variables = new java.util.LinkedHashMap<>();
        variables.put("appearance", null);
        variables.put("composerBounds", composerBounds);
        variables.put("composerClass", "merged");
        variables.put("toolbarState", new ChatComposerToolbar.State(true, true, false, false, true, true, true, true));
        variables.put("drafts", List.of());
        variables.put("replyTarget", null);
        Map<String, String> runtime = ChatComposerView.runtimeVariables(null, composerBounds);

        UiActionHit hit = UiRuntime.actionAt(
                UiDocuments.CHAT_COMPOSER,
                null,
                null,
                800,
                600,
                69,
                213,
                runtime,
                variables);

        assertNotNull(hit);
        assertEquals("composer.emoji", hit.action());
    }

    @Test
    void layoutEngineStretchesFlexChildrenToContainerCrossSize() {
        UiDocument document = UiXmlParser.parse("""
                <ui id="layout">
                    <panel id="root" style="width: 200px; height: 100px; flex-direction: column;">
                        <panel id="row" style="height: 20px; flex-direction: column;">
                            <panel id="inner" style="position: absolute; left: 0; top: 0; right: 0; bottom: 0;"/>
                        </panel>
                    </panel>
                </ui>
                """, "test");
        UiRenderContext context = context(document, new UiBindingRegistry(), Map.of());
        UiLayoutNode root = new UiLayoutEngine().layout(document.root(), context, new UiLayoutBox(0, 0, 400, 300));

        UiLayoutNode row = find(root, "row");
        assertNotNull(row);
        assertEquals(200.0F, row.box().width());
        assertEquals(20.0F, row.box().height());
    }

    @Test
    void layoutEngineWrapsFlexRowsAcrossLines() {
        UiDocument document = UiXmlParser.parse("""
                <ui id="layout">
                    <panel id="root" style="width: 100px; height: 100px; flex-direction: row; flex-wrap: wrap; gap: 4px;">
                        <panel id="a" style="width: 30px; height: 20px;"/>
                        <panel id="b" style="width: 30px; height: 20px;"/>
                        <panel id="c" style="width: 30px; height: 20px;"/>
                        <panel id="d" style="width: 30px; height: 20px;"/>
                    </panel>
                </ui>
                """, "test");
        UiRenderContext context = context(document, new UiBindingRegistry(), Map.of());
        UiLayoutNode root = new UiLayoutEngine().layout(document.root(), context, new UiLayoutBox(0, 0, 400, 300));

        UiLayoutNode a = find(root, "a");
        UiLayoutNode b = find(root, "b");
        UiLayoutNode c = find(root, "c");
        UiLayoutNode d = find(root, "d");
        assertNotNull(a);
        assertNotNull(b);
        assertNotNull(c);
        assertNotNull(d);
        assertEquals(0.0F, a.box().y());
        assertEquals(34.0F, b.box().x());
        assertEquals(68.0F, c.box().x());
        assertEquals(0.0F, d.box().x());
        assertEquals(24.0F, d.box().y());
    }

    @Test
    void builtInVoiceShortcutPromptLaysOutWithRegisteredBindings() {
        ChatUpgradeUiModule.register();
        UiRegistry manager = UiRegistry.INSTANCE;
        UiDocument document = manager.document(UiDocuments.VOICE_SHORTCUT_PROMPT);
        assertNotNull(document);
        UiBounds promptBounds = UiBounds.ofSize(4, 100, 120, 18);
        UiBounds textBounds = UiBounds.ofSize(8, 105, 112, 9);
        UiRenderContext context = manager.createContext(
                UiDocuments.VOICE_SHORTCUT_PROMPT,
                null,
                null,
                0,
                0,
                0.0F,
                Map.of(),
                Map.of("promptBounds", promptBounds, "promptTextBounds", textBounds, "text", "Recording"));
        assertNotNull(context);
        UiLayoutNode root = context.layoutEngine().layout(document.root(), context, new UiLayoutBox(0, 0, 800, 600));
        UiLayoutNode background = find(root, "prompt-background");
        UiLayoutNode text = find(root, "prompt-text");

        assertNotNull(background);
        assertNotNull(text);
        assertEquals(4.0F, background.box().x());
        assertEquals(576.0F, background.box().y());
        assertEquals(18.0F, background.box().height());
        assertEquals(8.0F, background.box().width());
        assertEquals(8.0F, text.box().x());
        assertEquals(585.0F, text.box().y());
    }

    @Test
    void layoutEngineSupportsMargin() {
        UiDocument document = UiXmlParser.parse("""
                <ui id="layout">
                    <panel id="root" style="width: 200px; height: 100px; padding: 10px; flex-direction: row; gap: 5px;">
                        <panel id="a" style="width: 50px; height: 20px; margin: 2px 3px;"/>
                        <panel id="b" style="width: 30px; height: 20px;"/>
                    </panel>
                </ui>
                """, "test");
        UiRenderContext context = context(document, new UiBindingRegistry(), Map.of());
        UiLayoutNode root = new UiLayoutEngine().layout(document.root(), context, new UiLayoutBox(0, 0, 400, 300));

        UiLayoutNode a = find(root, "a");
        UiLayoutNode b = find(root, "b");
        assertNotNull(a);
        assertNotNull(b);
        assertEquals(13.0F, a.box().x());
        assertEquals(12.0F, a.box().y());
        assertEquals(50.0F, a.box().width());
        assertEquals(71.0F, b.box().x());
        assertEquals(10.0F, b.box().y());
    }

    @Test
    void repeatExpanderEvaluatesDynamicClasses() {
        UiDocument document = UiXmlParser.parse("""
                <ui id="test">
                    <panel id="root">
                        <panel id="row" class="row {prop:item.classes}" repeat="{items}" repeat-as="item"/>
                    </panel>
                </ui>
                """, "test");
        UiBindingRegistry bindings = new UiBindingRegistry();
        UiBuiltins.register(bindings);
        bindings.register("items", (context, args) -> List.of(
                Map.of("classes", "heading"),
                Map.of("classes", "described")));
        UiRenderContext context = context(document, bindings, Map.of());
        UiDocument expanded = UiRepeatExpander.expand(document, context);
        List<UiNode> rows = expanded.root().children().get(0).children();
        assertEquals(2, rows.size());
        assertTrue(rows.get(0).classes().contains("row"));
        assertTrue(rows.get(0).classes().contains("heading"));
        assertTrue(rows.get(1).classes().contains("row"));
        assertTrue(rows.get(1).classes().contains("described"));
    }

    @Test
    void cssHexColorsUseRgbaOrder() {
        assertEquals(0xF2181818, UiColorParser.parse("#181818F2", 0));
        assertEquals(0x18F21818, UiColorParser.parse("#F2181818", 0));
    }

    @Test
    void xmlPresentationAttributesResolveIntoStyleAndCssOverrides() {
        UiDocument document = UiXmlParser.parse("""
                <ui id="demo">
                    <style>#avatar { texture-width: 32; }</style>
                    <image id="avatar" source-x="8" source-y="8" source-width="8" source-height="8" texture-width="64" texture-height="64" object-fit="contain"/>
                </ui>
                """, "test");
        UiStyleResolver resolver = new UiStyleResolver(document.stylesheet(), Map.of());
        UiComputedStyle style = resolver.resolve(document.node("avatar"), List.of(document.root()), UiState.EMPTY);
        assertEquals(8, style.getInt("source-x", 0));
        assertEquals(8, style.getInt("source-y", 0));
        assertEquals(8, style.getInt("source-width", 0));
        assertEquals(8, style.getInt("source-height", 0));
        assertEquals(32, style.getInt("texture-width", 0));
        assertEquals(64, style.getInt("texture-height", 0));
        assertEquals("contain", style.get("object-fit", "fill"));
    }

    @Test
    void cssHalfTransparentBlackColorIsNotTreatedAsInvalid() {
        assertEquals(0x80000000, UiColorParser.parse("rgba(0,0,0,0.502)", 0));
        assertEquals(0x80000000, UiColorParser.parse("#00000080", 0));
    }

    @Test
    void styleCacheDistinguishesAncestorClassVariants() {
        UiStylesheet stylesheet = UiCssParser.parse("""
                .root.active .child { display: none; }
                .child { display: block; }
                """, "test");
        UiNode root = new UiNode("panel", "root", Set.of("root"), Map.of(), List.of(), "test");
        UiNode child = new UiNode("panel", "child", Set.of("child"), Map.of(), List.of(), "test");
        UiNode activeRoot = root.withClasses(Set.of("root", "active"));
        UiStyleResolver resolver = new UiStyleResolver(stylesheet, Map.of());

        assertEquals("block", resolver.resolve(child, List.of(root), UiState.EMPTY).getDisplay());
        assertEquals("none", resolver.resolve(child, List.of(activeRoot), UiState.EMPTY).getDisplay());
    }

    @Test
    void builtInChatSurfaceExpandsSidebarRowsAndSettingsButton() {
        ChatUpgradeUiModule.register();
        UiDocument document = UiRegistry.INSTANCE.document(UiDocuments.CHAT_SURFACE);
        ChatUpgradeConfig config = ChatUpgradeConfig.get();
        ChatUiPreferences preferences = new ChatUiPreferences(
                "",
                false,
                false,
                ChatUpgradeConfig.MentionNotificationMode.SOUND,
                false,
                true,
                ChatUpgradeConfig.MessageGroupPosition.LEFT,
                ChatUpgradeConfig.DEFAULT_PRIVATE_MESSAGE_COMMAND);
        ChatSurfaceFrame frame = new ChatSurfaceFrame(
                ChatPresentationMode.OPEN_PANEL,
                new ChatPanelGeometry(4, 100, 360, 220),
                false,
                ChatAppearanceSnapshot.from(config),
                preferences,
                true,
                800,
                600);
        UiRenderContext context = UiRegistry.INSTANCE.createContext(
                UiDocuments.CHAT_SURFACE,
                null,
                null,
                0,
                0,
                0.0F,
                ChatSurfaceView.runtimeVariables(frame),
                Map.of("frame", frame, "empty", false));
        assertNotNull(context);
        UiDocument expanded = UiRepeatExpander.expand(document, context);
        UiLayoutNode root = context.layoutEngine().layout(expanded.root(), context, new UiLayoutBox(0, 0, 800, 600));
        assertNotNull(find(root, "chat-panel"));
        assertNotNull(find(root, "settings-button"));
        assertNotNull(find(root, "message-group-toggle"));
    }

    @Test
    void builtInTimelineDocumentExpandsMessagesAndText() {
        ChatUpgradeUiModule.register();
        UiDocument document = UiRegistry.INSTANCE.document(UiDocuments.CHAT_TIMELINE);
        UiBindingRegistry bindings = new UiBindingRegistry();
        UiBuiltins.register(bindings);
        bindings.register("timelineMessages", (context, args) -> {
            Map<String, Object> message = new java.util.LinkedHashMap<>();
            message.put("left", 10);
            message.put("top", 20);
            message.put("width", 200);
            message.put("height", 40);
            message.put("hasBubble", true);
            message.put("bubbleBackground", "#112233");
            message.put("bubbleBorder", "#445566");
            message.put("bubbleBorderWidth", 1);
            message.put("bubbleRadius", 4);
            message.put("vanillaRows", List.of());
            message.put("reply", null);
            message.put("hasReply", false);
            Map<String, Object> node = new java.util.LinkedHashMap<>();
            node.put("selection", false);
            node.put("textNode", true);
            node.put("inlineEmoji", false);
            node.put("attachmentNode", false);
            node.put("left", 12);
            node.put("top", 22);
            node.put("width", 150);
            node.put("height", 10);
            node.put("text", "hello");
            node.put("color", "#FFFFFF");
            message.put("nodes", List.of(node));
            message.put("identity", null);
            message.put("hasIdentity", false);
            message.put("metadata", null);
            message.put("hasMetadata", false);
            return List.of(message);
        });
        bindings.register("timelineHasScrollbar", (context, args) -> false);
        UiRenderContext context = context(document, bindings, Map.of());
        UiDocument expanded = UiRepeatExpander.expand(document, context);
        UiLayoutNode root = context.layoutEngine().layout(expanded.root(), context, new UiLayoutBox(0, 0, 800, 600));
        UiLayoutNode text = findClass(root, "timeline-text");
        assertNotNull(text);
        assertEquals(12.0F, text.box().x());
        assertEquals(22.0F, text.box().y());
        assertEquals(150.0F, text.box().width());
        assertEquals(10.0F, text.box().height());
    }

    @Test
    void builtInSettingsButtonDocumentUsesBoundsVariables() {
        ChatUpgradeUiModule.register();
        UiDocument document = UiRegistry.INSTANCE.document(UiDocuments.CHAT_SETTINGS_BUTTON);
        UiRenderContext context = UiRegistry.INSTANCE.createContext(
                UiDocuments.CHAT_SETTINGS_BUTTON,
                null,
                null,
                0,
                0,
                0.0F,
                Map.of(),
                Map.of(
                        "settingsButtonBounds", UiBounds.ofSize(7, 102, 14, 14),
                        "settingsIconBounds", UiBounds.ofSize(8, 103, 12, 12)));
        assertNotNull(context);
        UiDocument expanded = UiRepeatExpander.expand(document, context);
        UiLayoutNode root = context.layoutEngine().layout(expanded.root(), context, new UiLayoutBox(0, 0, 800, 600));
        UiLayoutNode button = find(root, "settings-button");
        UiLayoutNode icon = find(root, "settings-icon");
        assertNotNull(button);
        assertNotNull(icon);
        assertEquals(7.0F, button.box().x());
        assertEquals(102.0F, button.box().y());
        assertEquals(14.0F, button.box().width());
        assertEquals(14.0F, button.box().height());
        assertEquals(8.0F, icon.box().x());
        assertEquals(103.0F, icon.box().y());
        assertEquals(12.0F, icon.box().width());
        assertEquals(12.0F, icon.box().height());
    }

    @Test
    void settingsOverlayContentHeightComesFromXmlLayout() {
        ChatUpgradeUiModule.register();
        ChatSettingsOverlay overlay = new ChatSettingsOverlay();
        overlay.open(null, 800, 600);
        try {
            int height = overlay.contentHeight();
            assertTrue(height > 0);
            UiLayoutBox box = UiRuntime.boundsOfExpanded(
                    UiDocuments.SETTINGS_OVERLAY,
                    null,
                    null,
                    800,
                    600,
                    "options-content",
                    Map.of("--settings-enter-offset", "0", "--settings-scroll-offset", "0"),
                    Map.of("overlay", overlay, "width", 800, "height", 600));
            assertNotNull(box);
            assertEquals(height, Math.round(box.height()));
        } finally {
            overlay.cancel();
        }
    }

    @Test
    void openRegistriesAllowCustomBindingsActionsAndNodeTypes() {
        UiBindingRegistry bindings = new UiBindingRegistry();
        UiActionRegistry actions = new UiActionRegistry();
        UiNodeTypeRegistry nodeTypes = new UiNodeTypeRegistry();
        bindings.register("custom", (context, args) -> "value:" + String.join(",", args));
        actions.register("custom-action", (context, args) -> {
        });
        nodeTypes.register("custom:node", (context, node, style, box) -> {
        });

        assertEquals("value:a,b", bindings.resolve("custom", null, List.of("a", "b")));
        assertTrue(actions.contains("custom-action"));
        assertNotNull(nodeTypes.renderer("custom:node"));
        assertThrows(UiConfigException.class, () -> bindings.resolve("missing", null, List.of()));
    }

    private static UiRenderContext context(UiDocument document, UiBindingRegistry bindings, Map<String, Object> variables) {
        UiRenderContext context = new UiRenderContext(
                null,
                null,
                0,
                0,
                0.0F,
                document,
                new UiStyleResolver(document.stylesheet(), Map.of()),
                bindings,
                new UiActionRegistry(),
                new UiNodeTypeRegistry(),
                new UiLayoutEngine(),
                new UiRenderer(),
                new UiPointerEvent(0, 0, 0, 0));
        variables.forEach(context::putVariable);
        return context;
    }

    private static UiLayoutNode find(UiLayoutNode node, String id) {
        if (node == null) {
            return null;
        }
        if (id.equals(node.node().id())) {
            return node;
        }
        for (UiLayoutNode child : node.children()) {
            UiLayoutNode found = find(child, id);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static UiLayoutNode findClass(UiLayoutNode node, String className) {
        if (node == null) {
            return null;
        }
        if (node.node().classes().contains(className)) {
            return node;
        }
        for (UiLayoutNode child : node.children()) {
            UiLayoutNode found = findClass(child, className);
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}
