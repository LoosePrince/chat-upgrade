package com.chat.upgrade.ui.document;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import com.chat.upgrade.ui.api.UiConfigException;
import com.chat.upgrade.ui.api.UiDocument;
import com.chat.upgrade.ui.api.UiNode;
import com.chat.upgrade.ui.style.UiStylesheet;

/** Secure XML parser for declarative UI documents. */
public final class UiXmlParser {
    private UiXmlParser() {
    }

    public static UiDocument parse(String xml, String source) {
        if (xml == null || xml.isBlank()) {
            throw new UiConfigException("empty UI XML: " + source);
        }
        return parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)), source);
    }

    public static UiDocument parse(InputStream input, String source) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setEntityResolver((publicId, systemId) -> new InputSource(new java.io.StringReader("")));
            InputSource inputSource = new InputSource(input);
            inputSource.setSystemId(source);
            Document document = builder.parse(inputSource);
            Element rootElement = document.getDocumentElement();
            if (rootElement == null) {
                throw new UiConfigException("missing root element in " + source);
            }
            if (!"ui".equals(rootElement.getTagName())) {
                throw new UiConfigException("root element must be <ui> in " + source);
            }
            String id = rootElement.getAttribute("id");
            if (id == null || id.isBlank()) {
                id = "ui";
            }
            int schemaVersion = parseInt(rootElement.getAttribute("schemaVersion"), 1);
            List<String> styleBlocks = new ArrayList<>();
            UiNode root = parseElement(rootElement, source, styleBlocks, true);
            UiStylesheet stylesheet = UiStylesheet.empty();
            for (String style : styleBlocks) {
                stylesheet = stylesheet.merge(UiCssParser.parse(style, source + "#style"));
            }
            return new UiDocument(id, schemaVersion, root, stylesheet, source);
        } catch (UiConfigException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new UiConfigException("failed to parse UI XML " + source + ": " + exception.getMessage(), exception);
        }
    }

    private static UiNode parseElement(Element element, String source, List<String> styleBlocks, boolean root) {
        String tag = element.getTagName();
        if ("style".equals(tag)) {
            styleBlocks.add(element.getTextContent());
            return null;
        }
        Map<String, String> attributes = new LinkedHashMap<>();
        Set<String> classes = new LinkedHashSet<>();
        NamedNodeMap attributeNodes = element.getAttributes();
        for (int i = 0; i < attributeNodes.getLength(); i++) {
            Node attribute = attributeNodes.item(i);
            String name = attribute.getNodeName();
            String value = attribute.getNodeValue();
            attributes.put(name, value);
            if ("class".equals(name) && value != null) {
                for (String part : value.trim().split("\\s+")) {
                    if (!part.isBlank()) {
                        classes.add(part);
                    }
                }
            }
        }
        String id = attributes.getOrDefault("id", "");
        List<UiNode> children = new ArrayList<>();
        NodeList childNodes = element.getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            Node child = childNodes.item(i);
            if (child.getNodeType() == Node.ELEMENT_NODE) {
                UiNode parsed = parseElement((Element) child, source, styleBlocks, false);
                if (parsed != null) {
                    children.add(parsed);
                }
            }
        }
        if ("text".equals(tag) && !attributes.containsKey("text")) {
            String text = element.getTextContent();
            if (text != null && !text.isBlank()) {
                attributes.put("text", text.trim());
            }
        }
        return new UiNode(tag, id, classes, attributes, children, source);
    }

    private static int parseInt(String value, int defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }
}
