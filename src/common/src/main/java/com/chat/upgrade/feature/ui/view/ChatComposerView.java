package com.chat.upgrade.feature.ui.view;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.chat.upgrade.ui.action.UiActionContext;
import com.chat.upgrade.ui.binding.UiBindingContext;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.feature.ui.UiAppearanceVariables;
import com.chat.upgrade.feature.chat.input.AttachmentDraft;
import com.chat.upgrade.feature.chat.input.ChatComposerActions;
import com.chat.upgrade.feature.chat.input.ChatComposerLayout;
import com.chat.upgrade.feature.chat.input.ChatComposerToolbar;
import com.chat.upgrade.feature.chat.state.ChatReplySummary;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceSnapshot;
import com.chat.upgrade.api.mc.client.McI18n;
import com.chat.upgrade.api.mc.text.McText;

/** Config-driven composer rendering: placeholder, reply preview, toolbar and attachment chips. */
public final class ChatComposerView {
    private ChatComposerView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.binding("showPlaceholder", (context, args) -> {
            Object current = context.variable("currentValue");
            Object placeholder = context.variable("placeholder");
            return placeholder instanceof McText && (current == null || String.valueOf(current).isEmpty());
        });
        registrar.binding("placeholderText", (context, args) -> {
            Object value = context.variable("placeholder");
            return value instanceof McText text ? placeholderText(text) : "";
        });
        registrar.binding("hasReply", (context, args) -> context.variable("replyTarget") instanceof ChatReplySummary);
        registrar.binding("replyDisplay", (context, args) -> context.variable("replyTarget") instanceof ChatReplySummary ? "flex" : "none");
        registrar.binding("replyLabel", (context, args) -> {
            Object value = context.variable("replyTarget");
            if (!(value instanceof ChatReplySummary target)) {
                return "";
            }
            return McText.translatable(
                    "chatupgrade.reply.composer_preview",
                    target.author().visibleName(),
                    target.excerpt()).getString();
        });
        registrar.binding("attachmentDisabled", (context, args) -> !state(context).attachmentEnabled());
        registrar.binding("voiceDisabled", (context, args) -> !state(context).voiceEnabled());
        registrar.binding("voiceRecording", (context, args) -> state(context).voiceRecording());
        registrar.binding("emojiOpen", (context, args) -> state(context).emojiOpen());
        registrar.binding("clearVisible", (context, args) -> state(context).clearVisible());
        registrar.binding("clearDisplay", (context, args) -> state(context).clearVisible() ? "flex" : "none");
        registrar.binding("clearDisabled", (context, args) -> !state(context).clearEnabled());
        registrar.binding("sendVisible", (context, args) -> state(context).sendVisible());
        registrar.binding("sendDisplay", (context, args) -> state(context).sendVisible() ? "flex" : "none");
        registrar.binding("sendDisabled", (context, args) -> !state(context).sendEnabled());
        registrar.binding("rightGroupDisplay", (context, args) -> {
            ChatComposerToolbar.State state = state(context);
            return state.clearVisible() || state.sendVisible() ? "flex" : "none";
        });
        registrar.binding("attachmentTooltip", (context, args) -> McI18n.get("chatupgrade.input.button.attachment.tooltip"));
        registrar.binding("voiceTooltip", (context, args) -> McI18n.get("chatupgrade.input.button.voice.tooltip"));
        registrar.binding("emojiTooltip", (context, args) -> McI18n.get("chatupgrade.input.button.emoji.tooltip"));
        registrar.binding("clearTooltip", (context, args) -> McI18n.get("chatupgrade.input.button.clear.tooltip"));
        registrar.binding("sendTooltip", (context, args) -> McI18n.get("chatupgrade.input.button.send.tooltip"));
        registrar.binding("attachmentChips", (context, args) -> attachmentChips(context));
        registrar.action("composer.attachment", (context, args) -> toolbar(context, ChatComposerToolbar.Action.ATTACHMENT));
        registrar.action("composer.voice", (context, args) -> toolbar(context, ChatComposerToolbar.Action.VOICE));
        registrar.action("composer.emoji", (context, args) -> toolbar(context, ChatComposerToolbar.Action.EMOJI));
        registrar.action("composer.clear", (context, args) -> toolbar(context, ChatComposerToolbar.Action.CLEAR));
        registrar.action("composer.send", (context, args) -> toolbar(context, ChatComposerToolbar.Action.SEND));
        registrar.action("composer.reply-cancel", (context, args) -> {
            if (context.variable("composerActions") instanceof ChatComposerActions actions) {
                actions.replyCancel();
            }
        });
        registrar.action("composer.chip", (context, args) -> {
            if (context.variable("composerActions") instanceof ChatComposerActions actions) {
                actions.chip(parseIndex(args));
            }
        });
        registrar.action("composer.remove-chip", (context, args) -> {
            if (context.variable("composerActions") instanceof ChatComposerActions actions) {
                actions.removeChip(parseIndex(args));
            }
        });
        registrar.surface(UiDocuments.CHAT_COMPOSER_PLACEHOLDER, ChatComposerView::renderPlaceholder);
        registrar.surface(UiDocuments.CHAT_COMPOSER, ChatComposerView::render);
    }

    private static boolean renderPlaceholder(UiSurfaceContext context) {
        Object appearanceValue = context.variable("appearance");
        Object boundsValue = context.variable("inputBounds");
        Object currentValue = context.variable("currentValue");
        Object placeholderValue = context.variable("placeholder");
        if (context.graphics() == null || context.font() == null
                || !(appearanceValue instanceof ChatAppearanceSnapshot appearance)
                || !(boundsValue instanceof UiBounds inputBounds)
                || !(currentValue instanceof String current)
                || !(placeholderValue instanceof McText placeholder)
                || !current.isEmpty()) {
            return false;
        }
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("appearance", appearance);
        variables.put("inputBounds", inputBounds);
        variables.put("currentValue", current);
        variables.put("placeholder", placeholder);
        return UiRegistry.INSTANCE.render(
                UiDocuments.CHAT_COMPOSER_PLACEHOLDER,
                context.graphics(),
                context.font(),
                context.mouseX(),
                context.mouseY(),
                context.partialTick(),
                placeholderRuntimeVariables(appearance, inputBounds),
                variables);
    }

    private static boolean render(UiSurfaceContext context) {
        Object appearanceValue = context.variable("appearance");
        Object composerValue = context.variable("composerBounds");
        Object stateValue = context.variable("toolbarState");
        if (context.graphics() == null || context.font() == null
                || !(appearanceValue instanceof ChatAppearanceSnapshot appearance)
                || !(composerValue instanceof UiBounds composerBounds)
                || !(stateValue instanceof ChatComposerToolbar.State toolbarState)) {
            return false;
        }
        int mouseX = context.variable("mouseX") instanceof Number number ? number.intValue() : context.mouseX();
        int mouseY = context.variable("mouseY") instanceof Number number ? number.intValue() : context.mouseY();
        Object replyTarget = context.variable("replyTarget");
        Object draftsValue = context.variable("drafts");
        List<AttachmentDraft> drafts = draftsValue instanceof List<?> raw && !raw.isEmpty()
                ? raw.stream().filter(AttachmentDraft.class::isInstance).map(AttachmentDraft.class::cast).toList()
                : List.of();
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("appearance", appearance);
        variables.put("composerBounds", composerBounds);
        variables.put("composerClass", Boolean.TRUE.equals(context.variable("merged")) ? "merged" : "detached");
        variables.put("replyTarget", replyTarget);
        variables.put("toolbarState", toolbarState);
        variables.put("mouseX", mouseX);
        variables.put("mouseY", mouseY);
        variables.put("drafts", drafts);
        return UiRegistry.INSTANCE.render(
                UiDocuments.CHAT_COMPOSER,
                context.graphics(),
                context.font(),
                mouseX,
                mouseY,
                context.partialTick(),
                runtimeVariables(appearance, composerBounds),
                variables);
    }

    private static ChatAppearanceSnapshot cachedRuntimeAppearance;
    private static UiBounds cachedRuntimeBounds;
    private static Map<String, String> cachedRuntimeVariables = Map.of();
    private static ChatAppearanceSnapshot cachedPlaceholderAppearance;
    private static UiBounds cachedPlaceholderBounds;
    private static Map<String, String> cachedPlaceholderRuntime = Map.of();
    private static McText cachedPlaceholderSource;
    private static String cachedPlaceholderText = "";

    private static String placeholderText(McText placeholder) {
        if (placeholder == cachedPlaceholderSource) {
            return cachedPlaceholderText;
        }
        String value = placeholder.getString();
        cachedPlaceholderSource = placeholder;
        cachedPlaceholderText = value;
        return value;
    }

    private static synchronized Map<String, String> placeholderRuntimeVariables(
            ChatAppearanceSnapshot appearance, UiBounds inputBounds) {
        boolean sameAppearance = appearance == cachedPlaceholderAppearance
                || (appearance != null && appearance.equals(cachedPlaceholderAppearance));
        boolean sameBounds = inputBounds == cachedPlaceholderBounds
                || (inputBounds != null && inputBounds.equals(cachedPlaceholderBounds));
        if (sameAppearance && sameBounds) {
            return cachedPlaceholderRuntime;
        }
        Map<String, String> runtime = new LinkedHashMap<>(UiAppearanceVariables.of(appearance));
        runtime.put("--input-x", String.valueOf(inputBounds.left()));
        runtime.put("--input-y", String.valueOf(inputBounds.top()));
        runtime.put("--input-width", String.valueOf(inputBounds.width()));
        cachedPlaceholderAppearance = appearance;
        cachedPlaceholderBounds = inputBounds;
        cachedPlaceholderRuntime = java.util.Collections.unmodifiableMap(runtime);
        return cachedPlaceholderRuntime;
    }

    public static synchronized Map<String, String> runtimeVariables(
            ChatAppearanceSnapshot appearance, UiBounds composerBounds) {
        boolean sameAppearance = appearance == cachedRuntimeAppearance
                || (appearance == null
                        ? cachedRuntimeAppearance == null
                        : appearance.equals(cachedRuntimeAppearance));
        boolean sameBounds = composerBounds == cachedRuntimeBounds
                || (composerBounds == null
                        ? cachedRuntimeBounds == null
                        : composerBounds.equals(cachedRuntimeBounds));
        if (sameAppearance && sameBounds) {
            return cachedRuntimeVariables;
        }
        Map<String, String> runtime = new LinkedHashMap<>(UiAppearanceVariables.of(appearance));
        runtime.put("--composer-x", composerBounds.left() + "px");
        runtime.put("--composer-y", composerBounds.top() + "px");
        runtime.put("--composer-width", composerBounds.width() + "px");
        runtime.put("--composer-height", composerBounds.height() + "px");
        cachedRuntimeAppearance = appearance;
        cachedRuntimeBounds = composerBounds;
        cachedRuntimeVariables = java.util.Collections.unmodifiableMap(runtime);
        return cachedRuntimeVariables;
    }

    private static void toolbar(UiActionContext context, ChatComposerToolbar.Action action) {
        if (context.variable("composerActions") instanceof ChatComposerActions actions) {
            actions.toolbar(action);
        }
    }

    private static int parseIndex(List<String> args) {
        if (args == null || args.isEmpty()) {
            return -1;
        }
        try {
            return Integer.parseInt(args.get(0).trim());
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private static boolean merged(UiBindingContext context) {
        return context.variable("merged") instanceof Boolean value ? value : true;
    }

    private static ChatComposerToolbar.State state(UiBindingContext context) {
        return context.variable("toolbarState") instanceof ChatComposerToolbar.State state
                ? state
                : ChatComposerToolbar.State.idle();
    }

    private static List<AttachmentChipView> attachmentChips(UiBindingContext context) {
        Object draftsValue = context.variable("drafts");
        if (!(draftsValue instanceof List<?> rawDrafts) || rawDrafts.isEmpty()) {
            return List.of();
        }
        List<AttachmentChipView> chips = new ArrayList<>();
        int index = 0;
        for (Object value : rawDrafts) {
            if (!(value instanceof AttachmentDraft draft)) {
                continue;
            }
            chips.add(new AttachmentChipView(
                    index++,
                    ChatComposerLayout.chipLabel(draft),
                    draft.status() == AttachmentDraft.Status.FAILED,
                    draft.status() == AttachmentDraft.Status.UPLOADING,
                    draft.status() == AttachmentDraft.Status.UPLOADED,
                    draft.status() != AttachmentDraft.Status.UPLOADING));
        }
        return chips;
    }

    public record AttachmentChipView(
            int index,
            String label,
            boolean failed,
            boolean uploading,
            boolean uploaded,
            boolean removable) {
    }
}
