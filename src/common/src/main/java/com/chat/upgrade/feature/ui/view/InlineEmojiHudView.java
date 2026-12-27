package com.chat.upgrade.feature.ui.view;

import com.chat.upgrade.ui.binding.UiBindingContext;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.chat.upgrade.feature.media.image.ImageEntry;
import com.chat.upgrade.feature.media.image.ImageLoader;
import com.chat.upgrade.mixin.access.ImageAttachable;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.feature.ui.UiAppearanceVariables;
import com.chat.upgrade.feature.chat.ChatUpgradeRenderScope;
import com.chat.upgrade.feature.chat.InlineEmojiLayout;
import com.chat.upgrade.feature.chat.InlineEmojiSlot;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceRuntime;
import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.text.McFormattedText;
import com.chat.upgrade.api.mc.render.McGraphics;
import com.chat.upgrade.api.mc.client.McResourceId;
import com.chat.upgrade.api.mc.util.McUtil;

import net.minecraft.client.multiplayer.chat.GuiMessage;

/** Config-driven inline emoji HUD rendering. */
public final class InlineEmojiHudView {
    private InlineEmojiHudView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.binding("hudBounds", (context, args) -> UiBounds.ofSize(0, 0, 1, 1));
        registrar.binding("inlineEmojiSlots", (context, args) -> slots(context));
        registrar.surface(UiDocuments.INLINE_EMOJI_HUD, InlineEmojiHudView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        Object lineValue = context.variable("line");
        if (!(lineValue instanceof GuiMessage.Line line)
                || !(((Object) line) instanceof ImageAttachable attachable)) {
            return false;
        }
        List<InlineEmojiSlot> slots = attachable.chatupgrade$getInlineEmojiSlots();
        if (slots == null || slots.isEmpty()) {
            return false;
        }
        McGraphics gfx = context.graphics() != null ? context.graphics() : ChatUpgradeRenderScope.current();
        McFont font = context.font() != null ? context.font()
                : McClient.getInstance() == null ? null : McClient.getInstance().font();
        if (gfx == null || font == null) {
            return false;
        }
        int messageY = context.variable("messageY") instanceof Number number ? number.intValue() : 0;
        float opacity = context.variable("opacity") instanceof Number number ? number.floatValue() : 1.0F;
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("line", line);
        variables.put("messageY", messageY);
        variables.put("opacity", opacity);
        Map<String, String> runtime = new LinkedHashMap<>(UiAppearanceVariables.of(ChatAppearanceRuntime.current()));
        runtime.put("--inline-emoji-opacity", String.valueOf(Math.clamp(opacity, 0.0F, 1.0F)));
        return UiRegistry.INSTANCE.render(
                UiDocuments.INLINE_EMOJI_HUD,
                gfx,
                font,
                context.mouseX(),
                context.mouseY(),
                context.partialTick(),
                runtime,
                variables);
    }

    private static List<SlotView> slots(com.chat.upgrade.ui.binding.UiBindingContext context) {
        Object lineValue = context.variable("line");
        if (!(lineValue instanceof GuiMessage.Line line)
                || !(((Object) line) instanceof ImageAttachable attachable)
                || context.render() == null || context.render().font() == null) {
            return List.of();
        }
        List<InlineEmojiSlot> slots = attachable.chatupgrade$getInlineEmojiSlots();
        if (slots == null || slots.isEmpty()) {
            return List.of();
        }
        McFont font = context.render().font();
        int messageY = context.variable("messageY") instanceof Number number ? number.intValue() : 0;
        McFormattedText content = McFormattedText.of(line.content());
        List<SlotView> result = new ArrayList<>(slots.size());
        for (InlineEmojiSlot slot : slots) {
            InlineEmojiLayout.Placement placement = InlineEmojiLayout.place(
                    font,
                    content,
                    slot.charIndex(),
                    0,
                    messageY);
            ImageEntry entry = ImageLoader.getOrLoad(slot.iconUrl());
            McResourceId texture = entry.getState() == ImageEntry.State.LOADED
                    ? entry.isAnimated() ? entry.textureIdAtMillis(McUtil.millis()) : entry.getTextureId()
                    : null;
            boolean loading = entry.getState() == ImageEntry.State.LOADING;
            boolean loaded = texture != null;
            result.add(new SlotView(
                    UiBounds.ofSize(placement.x(), placement.y(), placement.size(), placement.size()),
                    texture,
                    loading,
                    loaded,
                    loading || loaded));
        }
        return result;
    }

    public record SlotView(
            UiBounds bounds,
            McResourceId texture,
            boolean loading,
            boolean loaded,
            boolean visible) {
    }
}
