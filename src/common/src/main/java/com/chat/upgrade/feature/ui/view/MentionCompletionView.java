package com.chat.upgrade.feature.ui.view;

import com.chat.upgrade.ui.binding.UiBindingContext;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.feature.ui.UiAppearanceVariables;
import com.chat.upgrade.feature.chat.input.MentionCompletionPopover;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceRuntime;
import com.chat.upgrade.api.mc.client.McEditBox;
import com.chat.upgrade.api.mc.text.McFont;

/** Config-driven mention completion popover rendering. */
public final class MentionCompletionView {
    private MentionCompletionView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.action("mention-completion.select", (context, args) -> {
            if (context.variable("popover") instanceof MentionCompletionPopover popover
                    && context.variable("input") instanceof McEditBox input
                    && !args.isEmpty()) {
                try {
                    popover.select(Integer.parseInt(args.get(0)), input);
                } catch (NumberFormatException ignored) {
                    popover.close();
                }
            }
        });
        registrar.binding("mentionCandidates", (context, args) -> candidates(context));
        registrar.surface(UiDocuments.MENTION_COMPLETION, MentionCompletionView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        Object popoverValue = context.variable("popover");
        Object inputValue = context.variable("input");
        if (!(popoverValue instanceof MentionCompletionPopover popover)
                || !(inputValue instanceof McEditBox input)
                || !popover.isVisible()
                || context.graphics() == null
                || context.font() == null) {
            return false;
        }
        int mouseX = context.variable("mouseX") instanceof Number number ? number.intValue() : context.mouseX();
        int mouseY = context.variable("mouseY") instanceof Number number ? number.intValue() : context.mouseY();
        int screenWidth = context.variable("screenWidth") instanceof Number number ? number.intValue() : 0;
        int screenHeight = context.variable("screenHeight") instanceof Number number ? number.intValue() : 0;
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("popover", popover);
        variables.put("input", input);
        variables.put("mouseX", mouseX);
        variables.put("mouseY", mouseY);
        variables.put("screenWidth", screenWidth);
        variables.put("screenHeight", screenHeight);
        Map<String, String> runtime = new LinkedHashMap<>(UiAppearanceVariables.of(ChatAppearanceRuntime.current()));
        runtime.putAll(popover.runtimeVariables(context.font(), input));
        return UiRegistry.INSTANCE.render(
                UiDocuments.MENTION_COMPLETION,
                context.graphics(),
                context.font(),
                mouseX,
                mouseY,
                context.partialTick(),
                runtime,
                variables);
    }

    private static List<CandidateView> candidates(com.chat.upgrade.ui.binding.UiBindingContext context) {
        Object popoverValue = context.variable("popover");
        if (!(popoverValue instanceof MentionCompletionPopover popover) || !popover.isVisible()) {
            return List.of();
        }
        List<CandidateView> result = new ArrayList<>();
        for (int index = 0; index < popover.candidates.size(); index++) {
            result.add(new CandidateView(
                    "@" + popover.candidates.get(index),
                    index,
                    index == popover.selectedIndex));
        }
        return result;
    }

    public record CandidateView(String label, int index, boolean selected) {
    }
}
