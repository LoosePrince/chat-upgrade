package com.chat.upgrade.feature.ui.view;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.chat.upgrade.ui.api.UiMotion;
import com.chat.upgrade.ui.action.UiActionContext;
import com.chat.upgrade.ui.binding.UiBindingContext;
import com.chat.upgrade.ui.style.UiColorParser;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.feature.ui.UiAppearanceVariables;
import com.chat.upgrade.feature.chat.state.ChatAvatar;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceRuntime;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceSnapshot;
import com.chat.upgrade.ui.render.UiPrimitives;
import com.chat.upgrade.feature.screen.ChatDetailsModel;
import com.chat.upgrade.feature.screen.ChatDetailsScreen;
import com.chat.upgrade.api.mc.client.McI18n;

/** Config-driven chat details screen rendering. */
public final class ChatDetailsView {
    private ChatDetailsView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.action("details.backdrop", (context, args) -> close(context));
        registrar.action("details.panel", (context, args) -> {
        });
        registrar.action("details.close", (context, args) -> close(context));
        registrar.action("details.copy-all", (context, args) -> {
            if (context.variable("screen") instanceof ChatDetailsScreen screen) {
                screen.copyAll();
            }
        });
        registrar.action("details.preview", (context, args) -> {
            if (context.variable("screen") instanceof ChatDetailsScreen screen) {
                screen.openPreview();
            }
        });
        registrar.action("details.copy", (context, args) -> {
            if (context.variable("screen") instanceof ChatDetailsScreen screen
                    && context.variable("field") instanceof ChatDetailsModel.Field field) {
                screen.copy(field.key(), field.copyValue());
            }
        });
        registrar.action("details.scroll", (context, args) -> {
            if (context.variable("screen") instanceof ChatDetailsScreen screen) {
                double scrollY = context.variable("scrollY") instanceof Number number ? number.doubleValue() : 0.0D;
                screen.scrollBy(scrollY, context.box() == null ? 0.0F : context.box().height());
            }
        });
        registrar.binding("detailsSections", (context, args) -> screen(context) == null
                ? List.of()
                : screen(context).model.sections());
        registrar.binding("detailsStats", (context, args) -> stats(context));
        registrar.binding("detailsTitle", (context, args) -> screen(context) == null ? "" : screen(context).model.title());
        registrar.binding("detailsSubtitle", (context, args) -> screen(context) == null ? "" : screen(context).model.subtitle());
        registrar.binding("detailsBadge", (context, args) -> screen(context) == null ? "" : screen(context).model.badge());
        registrar.binding("detailsAvatarTexture", (context, args) -> {
            ChatAvatar avatar = avatar(context);
            return avatar == null ? null : avatar.skinTexture();
        });
        registrar.binding("detailsHasSkin", (context, args) -> {
            ChatAvatar avatar = avatar(context);
            return avatar != null && avatar.skinTexture() != null;
        });
        registrar.binding("detailsAvatarGlyph", (context, args) -> {
            ChatAvatar avatar = avatar(context);
            return avatar == null ? "" : avatar.glyph();
        });
        registrar.binding("detailsHasGlyph", (context, args) -> {
            ChatAvatar avatar = avatar(context);
            return avatar != null && avatar.skinTexture() == null;
        });
        registrar.binding("detailsHeroIcon", (context, args) -> {
            ChatDetailsScreen screen = screen(context);
            if (screen == null || screen.model.hero().mediaType() == null) {
                return "";
            }
            return screen.model.hero().mediaType().name();
        });
        registrar.binding("detailsHasMediaIcon", (context, args) -> avatar(context) == null);
        registrar.binding("detailsCopyLabel", (context, args) -> {
            ChatDetailsScreen screen = screen(context);
            ChatDetailsModel.Field field = field(context);
            if (screen == null || field == null || field.copyValue().isBlank()) {
                return "";
            }
            return screen.copied(field.key())
                    ? McI18n.get("chatupgrade.details.copied")
                    : McI18n.get("chatupgrade.details.copy");
        });
        registrar.binding("detailsCopySelected", (context, args) -> {
            ChatDetailsScreen screen = screen(context);
            ChatDetailsModel.Field field = field(context);
            return screen != null && field != null && screen.copied(field.key());
        });
        registrar.binding("detailsCopyAllLabel", (context, args) -> {
            ChatDetailsScreen screen = screen(context);
            return screen != null && screen.copied("all")
                    ? McI18n.get("chatupgrade.details.copied")
                    : McI18n.get("chatupgrade.details.copy_all");
        });
        registrar.binding("detailsPreviewVisible", (context, args) -> {
            ChatDetailsScreen screen = screen(context);
            return screen != null && screen.model.preview() != null;
        });
        registrar.binding("detailsScrollOffset", (context, args) -> screen(context) == null ? 0 : screen(context).scrollOffset);
        registrar.binding("detailsContentHeight", (context, args) -> screen(context) == null ? 0 : screen(context).contentHeight());
        registrar.surface(UiDocuments.CHAT_DETAILS, ChatDetailsView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        Object screenValue = context.variable("screen");
        if (context.graphics() == null || context.font() == null
                || !(screenValue instanceof ChatDetailsScreen screen)) {
            return false;
        }
        int mouseX = context.variable("mouseX") instanceof Number number ? number.intValue() : context.mouseX();
        int mouseY = context.variable("mouseY") instanceof Number number ? number.intValue() : context.mouseY();
        int width = context.variable("width") instanceof Number number ? number.intValue() : 0;
        int height = context.variable("height") instanceof Number number ? number.intValue() : 0;
        ChatAppearanceSnapshot appearance = ChatAppearanceRuntime.current();
        Map<String, String> runtime = new LinkedHashMap<>(UiAppearanceVariables.of(appearance));
        ChatDetailsModel model = screen.model;
        ChatAvatar avatar = model.hero().playerAvatar();
        runtime.put("--accent", UiColorParser.toCss(model.accentColor()));
        runtime.put("--details-avatar-bg", UiColorParser.toCss(avatar == null
                ? UiPrimitives.withOpacity(model.accentColor(), 0.34F)
                : 0xFF000000 | avatar.backgroundRgb()));
        runtime.put("--details-avatar-fg", UiColorParser.toCss(avatar == null
                ? 0xFFFFFFFF
                : 0xFF000000 | avatar.foregroundRgb()));
        runtime.put("--details-badge-bg", UiColorParser.toCss(UiPrimitives.withOpacity(model.accentColor(), 0.22F)));
        runtime.put("--details-enter-offset", String.valueOf(UiMotion.enterFromBottom(UiMotion.CHAT_DETAILS, 16)));
        runtime.put("--details-copy-right", model.preview() == null ? "12px" : "130px");
        runtime.put("--details-scroll-offset", String.valueOf(screen.scrollOffset));
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("screen", screen);
        variables.put("mouseX", mouseX);
        variables.put("mouseY", mouseY);
        variables.put("width", width);
        variables.put("height", height);
        return UiRegistry.INSTANCE.render(
                UiDocuments.CHAT_DETAILS,
                context.graphics(),
                context.font(),
                mouseX,
                mouseY,
                context.partialTick(),
                runtime,
                variables);
    }

    private static void close(UiActionContext context) {
        if (context.variable("screen") instanceof ChatDetailsScreen screen) {
            screen.onClose();
        }
    }

    private static ChatDetailsScreen screen(UiBindingContext context) {
        return context.variable("screen") instanceof ChatDetailsScreen screen ? screen : null;
    }

    private static ChatAvatar avatar(UiBindingContext context) {
        ChatDetailsScreen screen = screen(context);
        return screen == null ? null : screen.model.hero().playerAvatar();
    }

    private static ChatDetailsModel.Field field(UiBindingContext context) {
        return context.variable("field") instanceof ChatDetailsModel.Field field ? field : null;
    }

    private static List<Map<String, String>> stats(UiBindingContext context) {
        ChatDetailsScreen screen = screen(context);
        if (screen == null) {
            return List.of();
        }
        ChatDetailsModel.HeroStats values = screen.model.stats();
        String[] labels = screen.model.kind() == ChatDetailsModel.Kind.PROFILE
                ? new String[] {
                        McI18n.get("chatupgrade.details.stat.messages"),
                        McI18n.get("chatupgrade.details.stat.media"),
                        McI18n.get("chatupgrade.details.stat.sources")
                }
                : new String[] {
                        McI18n.get("chatupgrade.details.stat.related"),
                        McI18n.get("chatupgrade.details.stat.size"),
                        McI18n.get("chatupgrade.details.stat.media_info")
                };
        String[] texts = { values.primary(), values.secondary(), values.tertiary() };
        List<Map<String, String>> result = new ArrayList<>(3);
        for (int index = 0; index < 3; index++) {
            Map<String, String> stat = new LinkedHashMap<>();
            stat.put("value", texts[index]);
            stat.put("label", labels[index]);
            result.add(stat);
        }
        return result;
    }
}
