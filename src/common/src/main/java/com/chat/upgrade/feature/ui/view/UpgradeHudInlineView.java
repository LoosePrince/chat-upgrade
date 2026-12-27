package com.chat.upgrade.feature.ui.view;

import com.chat.upgrade.feature.media.image.ImageLoader;
import com.chat.upgrade.ui.binding.UiBindingContext;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.LinkedHashMap;
import java.util.Map;

import com.chat.upgrade.feature.media.model.RichAttachment;
import com.chat.upgrade.mixin.access.ImageAttachable;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.feature.chat.ChatUpgradeRenderScope;
import com.chat.upgrade.feature.chat.viewport.RichChatMediaBox;
import com.chat.upgrade.feature.chat.viewport.RichChatMediaSizing;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceRuntime;
import com.chat.upgrade.feature.chat.viewport.RichChatRenderNodeKind;
import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.render.McGraphics;

import net.minecraft.client.multiplayer.chat.GuiMessage;

/** Config-driven HUD inline attachment preview rendering. */
public final class UpgradeHudInlineView {
    private UpgradeHudInlineView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.binding("hudBounds", (context, args) -> UiBounds.ofSize(0, 0, 1, 1));
        registrar.binding("attachmentBounds", (context, args) -> {
            RichChatMediaBox box = mediaBox(context);
            return box == null ? UiBounds.ofSize(0, 0, 0, 0) : box.at(0, messageY(context));
        });
        registrar.binding("attachmentKind", (context, args) -> {
            RichChatMediaBox box = mediaBox(context);
            return box == null ? RichChatRenderNodeKind.ATTACHMENT_PENDING : box.kind();
        });
        registrar.binding("attachment", (context, args) -> attachment(context));
        registrar.binding("attachmentOpacity", (context, args) -> opacity(context));
        registrar.binding("hasMedia", (context, args) -> mediaBox(context) != null);
        registrar.binding("media", (context, args) -> {
            RichChatMediaBox box = mediaBox(context);
            if (box == null) {
                return null;
            }
            UiBounds bounds = box.at(0, messageY(context));
            return ChatTimelineView.mediaCard(
                    box.kind(),
                    attachment(context),
                    bounds,
                    opacity(context),
                    ChatAppearanceRuntime.current(),
                    context.render() == null ? null : context.render().font());
        });
        registrar.surface(UiDocuments.UPGRADE_HUD_INLINE, UpgradeHudInlineView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        Object lineValue = context.variable("line");
        if (!(lineValue instanceof GuiMessage.Line line)
                || !(((Object) line) instanceof ImageAttachable attachable)) {
            return false;
        }
        String resourceUrl = attachable.chatupgrade$getImageUrl();
        if (resourceUrl == null) {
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
        return UiRegistry.INSTANCE.render(
                UiDocuments.UPGRADE_HUD_INLINE,
                gfx,
                font,
                context.mouseX(),
                context.mouseY(),
                context.partialTick(),
                Map.of(),
                variables);
    }

    private static RichChatMediaBox mediaBox(com.chat.upgrade.ui.binding.UiBindingContext context) {
        RichAttachment attachment = attachment(context);
        if (attachment == null) {
            return null;
        }
        return RichChatMediaSizing.measure(
                com.chat.upgrade.feature.media.image.ImageLoader.MAX_PREVIEW_WIDTH,
                9,
                attachment);
    }

    private static RichAttachment attachment(com.chat.upgrade.ui.binding.UiBindingContext context) {
        Object lineValue = context.variable("line");
        if (!(lineValue instanceof GuiMessage.Line line)
                || !(((Object) line) instanceof ImageAttachable attachable)) {
            return null;
        }
        String resourceUrl = attachable.chatupgrade$getImageUrl();
        if (resourceUrl == null) {
            return null;
        }
        RichAttachment attachment = attachable.chatupgrade$getAttachment();
        if (attachment == null) {
            attachment = RichAttachment.bracketProtocol(
                    resourceUrl,
                    attachable.chatupgrade$getResourceName(),
                    attachable.chatupgrade$getResourceType());
        }
        return attachment;
    }

    private static int messageY(com.chat.upgrade.ui.binding.UiBindingContext context) {
        return context.variable("messageY") instanceof Number number ? number.intValue() : 0;
    }

    private static float opacity(com.chat.upgrade.ui.binding.UiBindingContext context) {
        return context.variable("opacity") instanceof Number number ? number.floatValue() : 1.0F;
    }
}
