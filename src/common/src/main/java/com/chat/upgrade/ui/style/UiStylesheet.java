package com.chat.upgrade.ui.style;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class UiStylesheet {
    private static final UiStylesheet EMPTY = new UiStylesheet(List.of(), Map.of());

    private final List<UiCssRule> rules;
    private final Map<String, String> variables;

    public UiStylesheet(List<UiCssRule> rules, Map<String, String> variables) {
        this.rules = Collections.unmodifiableList(new ArrayList<>(rules == null ? List.of() : rules));
        this.variables = Collections.unmodifiableMap(new LinkedHashMap<>(variables == null ? Map.of() : variables));
    }

    public static UiStylesheet empty() {
        return EMPTY;
    }

    public List<UiCssRule> rules() {
        return rules;
    }

    public Map<String, String> variables() {
        return variables;
    }

    public UiStylesheet merge(UiStylesheet other) {
        if (other == null || (other.rules.isEmpty() && other.variables.isEmpty())) {
            return this;
        }
        List<UiCssRule> mergedRules = new ArrayList<>(rules.size() + other.rules.size());
        mergedRules.addAll(rules);
        int order = rules.size();
        for (UiCssRule rule : other.rules) {
            mergedRules.add(new UiCssRule(rule.selector(), rule.declarations(), order++, rule.source()));
        }
        Map<String, String> mergedVariables = new LinkedHashMap<>(variables);
        mergedVariables.putAll(other.variables);
        return new UiStylesheet(mergedRules, mergedVariables);
    }
}
