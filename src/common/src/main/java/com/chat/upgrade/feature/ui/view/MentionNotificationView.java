package com.chat.upgrade.feature.ui.view;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.chat.upgrade.bootstrap.ChatClientConfigRuntime;
import com.chat.upgrade.bootstrap.MinecraftGuiBridge;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRegistrar;
import com.chat.upgrade.ui.api.UiRegistry;
import com.chat.upgrade.ui.api.UiSurfaceContext;
import com.chat.upgrade.feature.chat.notification.MentionNotificationService;
import com.chat.upgrade.feature.chat.state.RichChatMessage;
import com.chat.upgrade.feature.chat.state.RichChatMessageStatus;
import com.chat.upgrade.feature.chat.state.RichChatStateStore;
import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.client.McI18n;
import com.chat.upgrade.api.mc.util.McUtil;

/** Config-driven mention notification rendering. */
public final class MentionNotificationView {
    private MentionNotificationView() {
    }

    public static void register(UiRegistrar registrar) {
        registrar.binding("mentionTitleVisible", (context, args) -> titleVisible());
        registrar.binding("mentionTitleText", (context, args) -> titleText());
        registrar.binding("mentionTitleOpacity", (context, args) -> titleOpacity());
        registrar.binding("showPreview", (context, args) -> Boolean.TRUE.equals(context.variable("preview"))
                && ChatClientConfigRuntime.uiPreferences().messagePassthroughEnabled());
        registrar.binding("mentionPreviewRows", (context, args) -> previewRows());
        registrar.surface(UiDocuments.MENTION_NOTIFICATION, MentionNotificationView::render);
    }

    private static boolean render(UiSurfaceContext context) {
        if (context.graphics() == null || context.font() == null) {
            return false;
        }
        String mode = context.variable("mode") instanceof String value ? value : "chat";
        boolean preview = "passthrough".equals(mode);
        if ("hud".equals(mode)) {
            McClient minecraft = McClient.getInstance();
            if (minecraft == null || MinecraftGuiBridge.currentScreen(minecraft) != null) {
                return false;
            }
        } else if (preview && !ChatClientConfigRuntime.uiPreferences().messagePassthroughEnabled()) {
            return false;
        }
        boolean hasTitle = titleVisible();
        if (!hasTitle && (!preview || previewRows().isEmpty())) {
            return false;
        }
        int width = context.variable("width") instanceof Number number ? number.intValue() : 0;
        int height = context.variable("height") instanceof Number number ? number.intValue() : 0;
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("width", width);
        variables.put("height", height);
        variables.put("preview", preview);
        return UiRegistry.INSTANCE.render(
                UiDocuments.MENTION_NOTIFICATION,
                context.graphics(),
                context.font(),
                context.mouseX(),
                context.mouseY(),
                context.partialTick(),
                Map.of(),
                variables);
    }

    private static boolean titleVisible() {
        MentionNotificationService.TitleNotification title = MentionNotificationService.activeTitle;
        if (title == null) {
            return false;
        }
        if (title.expiresAtMs() - McUtil.millis() <= 0L) {
            MentionNotificationService.activeTitle = null;
            return false;
        }
        return true;
    }

    private static String titleText() {
        MentionNotificationService.TitleNotification title = MentionNotificationService.activeTitle;
        return title == null ? "" : McI18n.get("chatupgrade.mention.title", title.senderName());
    }

    private static float titleOpacity() {
        MentionNotificationService.TitleNotification title = MentionNotificationService.activeTitle;
        if (title == null) {
            return 0.0F;
        }
        long remaining = title.expiresAtMs() - McUtil.millis();
        return fadeAlpha(remaining, MentionNotificationService.TITLE_DURATION_MS) / 255.0F;
    }

    private static List<PreviewRowView> previewRows() {
        McClient minecraft = McClient.getInstance();
        if (minecraft == null) {
            return List.of();
        }
        int ticks = MinecraftGuiBridge.guiTicks(minecraft);
        List<RichChatMessage> visible = RichChatStateStore.snapshotNewestFirst().stream()
                .filter(message -> message.status() == RichChatMessageStatus.VISIBLE)
                .filter(message -> ticks - message.addedTime() >= 0
                        && ticks - message.addedTime() <= MentionNotificationService.PREVIEW_DURATION_TICKS)
                .limit(MentionNotificationService.MAX_PREVIEW_MESSAGES)
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        Collections.reverse(visible);
        List<PreviewRowView> rows = new ArrayList<>();
        for (int index = visible.size() - 1; index >= 0; index--) {
            RichChatMessage message = visible.get(index);
            int age = Math.max(0, ticks - message.addedTime());
            int alpha = Math.clamp(255 - Math.max(0, age - 70) * 255 / 30, 0, 255);
            rows.add(new PreviewRowView(previewText(message), alpha / 255.0F));
        }
        return rows;
    }

    private static String previewText(RichChatMessage message) {
        String body = message.plainText().isBlank() ? message.component().getString() : message.plainText();
        String author = MentionNotificationService.senderName(message);
        return message.kind().playerAuthored() && !author.isBlank() ? author + ": " + body : body;
    }

    private static int fadeAlpha(long remainingMs, long durationMs) {
        long elapsed = durationMs - remainingMs;
        if (elapsed < 150L) {
            return Math.clamp((int) (elapsed * 255L / 150L), 0, 255);
        }
        if (remainingMs < 400L) {
            return Math.clamp((int) (remainingMs * 255L / 400L), 0, 255);
        }
        return 255;
    }

    public record PreviewRowView(String text, float opacity) {
    }
}
