package com.chat.upgrade.ui.style;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import com.chat.upgrade.ui.api.UiConfigException;
import com.chat.upgrade.ui.api.UiNode;
import com.chat.upgrade.ui.api.UiState;

/** A small CSS selector chain supporting #id, .class, type, descendant/child and pseudo states. */
public final class UiSelector {
    public enum Combinator {
        DESCENDANT,
        CHILD
    }

    public record Segment(String type, String id, Set<String> classes, Set<String> pseudos) {
        public Segment {
            classes = classes == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(classes));
            pseudos = pseudos == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(pseudos));
        }
    }

    private final List<Segment> segments;
    private final List<Combinator> combinators;
    private final int specificity;
    private final String text;

    private UiSelector(List<Segment> segments, List<Combinator> combinators, String text) {
        this.segments = Collections.unmodifiableList(segments);
        this.combinators = Collections.unmodifiableList(combinators);
        this.text = text;
        int score = 0;
        for (Segment segment : segments) {
            if (segment.id() != null && !segment.id().isBlank()) {
                score += 100;
            }
            score += (segment.classes().size() + segment.pseudos().size()) * 10;
            if (segment.type() != null && !"*".equals(segment.type())) {
                score += 1;
            }
        }
        this.specificity = score;
    }

    public static UiSelector parse(String selectorText) {
        String text = selectorText == null ? "" : selectorText.trim();
        if (text.isEmpty()) {
            throw new UiConfigException("empty CSS selector");
        }
        List<String> tokens = tokenize(text);
        List<Segment> segments = new ArrayList<>();
        List<Combinator> combinators = new ArrayList<>();
        Combinator pending = null;
        for (String token : tokens) {
            if (">".equals(token)) {
                pending = Combinator.CHILD;
                continue;
            }
            Segment segment = parseSegment(token);
            if (!segments.isEmpty()) {
                combinators.add(pending == null ? Combinator.DESCENDANT : pending);
            }
            segments.add(segment);
            pending = null;
        }
        if (segments.isEmpty()) {
            throw new UiConfigException("invalid CSS selector: " + text);
        }
        return new UiSelector(segments, combinators, text);
    }

    private static List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '>') {
                flush(tokens, current);
                tokens.add(">");
            } else if (Character.isWhitespace(c)) {
                flush(tokens, current);
            } else {
                current.append(c);
            }
        }
        flush(tokens, current);
        return tokens;
    }

    private static void flush(List<String> tokens, StringBuilder current) {
        if (current.length() > 0) {
            tokens.add(current.toString());
            current.setLength(0);
        }
    }

    private static Segment parseSegment(String token) {
        String type = null;
        String id = null;
        Set<String> classes = new LinkedHashSet<>();
        Set<String> pseudos = new LinkedHashSet<>();
        int index = 0;
        int length = token.length();
        while (index < length) {
            char c = token.charAt(index);
            if (c == '#') {
                int start = ++index;
                while (index < length && isNameChar(token.charAt(index))) {
                    index++;
                }
                id = token.substring(start, index);
            } else if (c == '.') {
                int start = ++index;
                while (index < length && isNameChar(token.charAt(index))) {
                    index++;
                }
                classes.add(token.substring(start, index));
            } else if (c == ':') {
                index++;
                if (index < length && token.charAt(index) == ':') {
                    index++;
                }
                int start = index;
                while (index < length && isNameChar(token.charAt(index))) {
                    index++;
                }
                pseudos.add(token.substring(start, index).toLowerCase(java.util.Locale.ROOT));
            } else if (c == '*') {
                type = "*";
                index++;
            } else {
                int start = index;
                while (index < length && isNameChar(token.charAt(index))) {
                    index++;
                }
                if (start == index) {
                    throw new UiConfigException("invalid CSS selector segment: " + token);
                }
                type = token.substring(start, index);
            }
        }
        return new Segment(type, id, classes, pseudos);
    }

    private static boolean isNameChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == '|';
    }

    public boolean matches(UiNode node, List<UiNode> ancestors, UiState state) {
        if (node == null || segments.isEmpty()) {
            return false;
        }
        List<UiNode> safeAncestors = ancestors == null ? List.of() : ancestors;
        int segmentIndex = segments.size() - 1;
        if (!matchesSegment(segments.get(segmentIndex), node, safeAncestors, safeAncestors.size(), state)) {
            return false;
        }
        int ancestorIndex = safeAncestors.size() - 1;
        for (int i = segmentIndex - 1; i >= 0; i--) {
            Combinator combinator = combinators.get(i);
            Segment segment = segments.get(i);
            if (combinator == Combinator.CHILD) {
                if (ancestorIndex < 0
                        || !matchesSegment(segment, safeAncestors.get(ancestorIndex), safeAncestors, ancestorIndex, state)) {
                    return false;
                }
                ancestorIndex--;
            } else {
                boolean found = false;
                while (ancestorIndex >= 0) {
                    if (matchesSegment(segment, safeAncestors.get(ancestorIndex), safeAncestors, ancestorIndex, state)) {
                        found = true;
                        ancestorIndex--;
                        break;
                    }
                    ancestorIndex--;
                }
                if (!found) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean matchesSegment(
            Segment segment,
            UiNode node,
            List<UiNode> ancestors,
            int ancestorCount,
            UiState state) {
        if (segment.type() != null && !"*".equals(segment.type()) && !segment.type().equals(node.type())) {
            return false;
        }
        if (segment.id() != null && !segment.id().equals(node.id())) {
            return false;
        }
        if (!segment.classes().isEmpty()) {
            for (String required : segment.classes()) {
                if (!node.hasClass(required)) {
                    return false;
                }
            }
        }
        for (String pseudo : segment.pseudos()) {
            if ("root".equals(pseudo)) {
                if (ancestorCount > 0) {
                    return false;
                }
            } else if (state == null || !state.has(pseudo)) {
                return false;
            }
        }
        return true;
    }

    public int specificity() {
        return specificity;
    }

    public List<Segment> segments() {
        return segments;
    }

    public String text() {
        return text;
    }

    @Override
    public String toString() {
        return text;
    }
}
