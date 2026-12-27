package com.chat.upgrade.feature.screen;

import com.chat.upgrade.feature.media.model.RichAttachment;

import java.util.Map;

import com.chat.upgrade.api.mc.input.McInput;
import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.bootstrap.MinecraftGuiBridge;
import com.chat.upgrade.feature.media.model.InlineResourceType;
import com.chat.upgrade.feature.chat.state.RichChatMessage;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceRuntime;
import com.chat.upgrade.ui.api.UiMotion;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.layout.UiLayoutBox;
import com.chat.upgrade.ui.api.UiRuntime;

import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.render.McGraphics;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import com.chat.upgrade.api.mc.text.McText;
import com.chat.upgrade.api.mc.util.McUtil;

/** Modal, scrollable profile/file details view opened from the chat context menu. */
public final class ChatDetailsScreen extends Screen {
    private static final long COPIED_FEEDBACK_MS = 1_500L;

    private final @Nullable Screen parent;
    public final ChatDetailsModel model;
    public int scrollOffset;
    String copiedKey = "";
    long copiedUntilMs;

    private ChatDetailsScreen(@Nullable Screen parent, ChatDetailsModel model) {
        super(McText.translatable("chatupgrade.details.screen.title").unwrap());
        this.parent = parent;
        this.model = model;
        UiMotion.begin(UiMotion.CHAT_DETAILS);
    }

    public static void openProfile(McClient minecraft, RichChatMessage message) {
        if (minecraft == null || message == null) {
            return;
        }
        Screen parent = MinecraftGuiBridge.currentScreen(minecraft);
        MinecraftGuiBridge.setScreen(minecraft, new ChatDetailsScreen(parent, ChatDetailsModelFactory.profile(message)));
    }

    public static void openAttachment(McClient minecraft, RichChatMessage message,
            com.chat.upgrade.feature.media.model.RichAttachment attachment) {
        if (minecraft == null || message == null || attachment == null) {
            return;
        }
        Screen parent = MinecraftGuiBridge.currentScreen(minecraft);
        MinecraftGuiBridge.setScreen(
                minecraft,
                new ChatDetailsScreen(parent, ChatDetailsModelFactory.attachment(message, attachment)));
    }

    //? if >=26.4 {
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        chatupgrade$extractBackground(McGraphics.of(graphics), graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
    }
    //? } else {
     /* @Override */
    /* public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) { */
        /* chatupgrade$extractBackground(McGraphics.of(graphics), mouseX, mouseY, partialTick); */
    /* } */
    //? }

    private void chatupgrade$extractBackground(McGraphics graphics, int mouseX, int mouseY, float partialTick) {
        UiRuntime.renderSurface(
                UiDocuments.SCREEN_SCRIM,
                graphics,
                mcFont(),
                Map.of(
                        "width", width,
                        "height", height,
                        "color", ChatAppearanceRuntime.current().media().scrim()));
    }

    //? if >=26.4 {
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        chatupgrade$extractRenderState(McGraphics.of(graphics), graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
    }
    //? } else {
     /* @Override */
    /* public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) { */
        /* super.extractRenderState(graphics, mouseX, mouseY, partialTick); */
        /* chatupgrade$extractRenderState(McGraphics.of(graphics), mouseX, mouseY, partialTick); */
    /* } */
    //? }

    private void chatupgrade$extractRenderState(McGraphics graphics, int mouseX, int mouseY, float partialTick) {
        UiRuntime.renderSurface(
                UiDocuments.CHAT_DETAILS,
                graphics,
                mcFont(),
                mouseX,
                mouseY,
                partialTick,
                Map.of(
                        "screen", this,
                        "mouseX", mouseX,
                        "mouseY", mouseY,
                        "width", width,
                        "height", height));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != McInput.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        UiRuntime.dispatchPointer(
                UiDocuments.CHAT_DETAILS,
                null,
                mcFont(),
                width,
                height,
                (int) Math.round(event.x()),
                (int) Math.round(event.y()),
                event.button(),
                Map.of(
                        "screen", this,
                        "mouseX", (int) Math.round(event.x()),
                        "mouseY", (int) Math.round(event.y()),
                        "width", width,
                        "height", height));
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        boolean handled = UiRuntime.dispatchScroll(
                UiDocuments.CHAT_DETAILS,
                null,
                mcFont(),
                width,
                height,
                (int) Math.round(mouseX),
                (int) Math.round(mouseY),
                scrollY,
                Map.of(
                        "screen", this,
                        "mouseX", (int) Math.round(mouseX),
                        "mouseY", (int) Math.round(mouseY),
                        "width", width,
                        "height", height));
        return handled || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        UiMotion.end(UiMotion.CHAT_DETAILS);
        MinecraftGuiBridge.setScreen(McClient.getInstance(), parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public void scrollBy(double scrollY, float viewportHeight) {
        int max = Math.max(0, contentHeight() - Math.round(viewportHeight));
        UiLayoutBox row = UiRuntime.boundsOfNth(
                UiDocuments.CHAT_DETAILS,
                null,
                mcFont(),
                width,
                height,
                "details-row",
                0,
                Map.of(),
                Map.of("screen", this, "width", width, "height", height));
        int rowHeight = row == null ? 0 : Math.round(row.height());
        scrollOffset = Math.clamp(scrollOffset - (int) Math.round(scrollY * rowHeight * 1.5D), 0, max);
    }

    public void openPreview() {
        ChatDetailsModel.Preview preview = model.preview();
        if (preview == null) {
            return;
        }
        if (preview.type() == InlineResourceType.IMAGE) {
            ImagePreviewScreen.open(preview.url(), preview.displayName());
        } else if (preview.type() == InlineResourceType.VIDEO) {
            VideoPreviewScreen.open(preview.url(), preview.displayName());
        }
    }

    public void copy(String key, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        McClient minecraft = McClient.getInstance();
        if (minecraft == null) {
            return;
        }
        minecraft.setClipboard(value);
        copiedKey = key;
        copiedUntilMs = McUtil.millis() + COPIED_FEEDBACK_MS;
    }

    public void copyAll() {
        copy("all", model.copyText());
    }

    public boolean copied(String key) {
        return key.equals(copiedKey) && McUtil.millis() < copiedUntilMs;
    }

    public int contentHeight() {
        UiLayoutBox box = UiRuntime.boundsOfExpanded(
                UiDocuments.CHAT_DETAILS,
                null,
                mcFont(),
                width,
                height,
                "content",
                Map.of(),
                Map.of(
                        "screen", this,
                        "width", width,
                        "height", height));
        return box == null ? 0 : Math.round(box.height());
    }

    McFont mcFont() {
        return McFont.of(font);
    }
}
