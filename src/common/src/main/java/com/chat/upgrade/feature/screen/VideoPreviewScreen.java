package com.chat.upgrade.feature.screen;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.Map;

import com.chat.upgrade.api.mc.input.McInput;
import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.bootstrap.MinecraftGuiBridge;
import com.chat.upgrade.feature.media.video.VideoEntry;
import com.chat.upgrade.feature.media.video.VideoLoader;
import com.chat.upgrade.feature.media.video.VideoPlayerService;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceRuntime;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceSnapshot;
import com.chat.upgrade.ui.api.UiMotion;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRuntime;

import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.render.McGraphics;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import com.chat.upgrade.api.mc.text.McText;

public final class VideoPreviewScreen extends Screen {

    public final String url;
    public final @Nullable String nameHint;
    private final @Nullable Screen parent;

    public VideoPreviewScreen(String url, @Nullable String nameHint) {
        super(McText.translatable("chatupgrade.screen.video_preview.title").unwrap());
        this.url = url;
        this.nameHint = nameHint;
        this.parent = MinecraftGuiBridge.currentScreen(McClient.getInstance());
        UiMotion.begin(UiMotion.VIDEO_PREVIEW);
    }

    //? if >=26.4 {
    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics) {
        UiRuntime.renderSurface(
                UiDocuments.SCREEN_SCRIM,
                McGraphics.of(guiGraphics),
                mcFont(),
                Map.of(
                        "width", width,
                        "height", height,
                        "color", ChatAppearanceRuntime.current().media().scrim()));
    }
    //? } else {
     /* @Override */
    /* public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) { */
        /* UiRuntime.renderSurface( */
                /* UiDocuments.SCREEN_SCRIM, */
                /* McGraphics.of(guiGraphics), */
                /* mcFont(), */
                /* Map.of( */
                        /* "width", width, */
                        /* "height", height, */
                        /* "color", ChatAppearanceRuntime.current().media().scrim())); */
    /* } */
    //? }

    //? if >=26.4 {
    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics) {
        super.extractRenderState(guiGraphics);
        chatupgrade$extractRenderState(McGraphics.of(guiGraphics), guiGraphics.mouseX(), guiGraphics.mouseY(), guiGraphics.partialTicks());
    }
    //? } else {
     /* @Override */
    /* public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) { */
        /* super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick); */
        /* chatupgrade$extractRenderState(McGraphics.of(guiGraphics), mouseX, mouseY, partialTick); */
    /* } */
    //? }

    private void chatupgrade$extractRenderState(McGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        UiRuntime.renderSurface(
                UiDocuments.VIDEO_PREVIEW,
                guiGraphics,
                mcFont(),
                mouseX,
                mouseY,
                partialTick,
                Map.of("screen", this, "width", width, "height", height));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != McInput.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        java.util.Map<String, Object> variables = new java.util.LinkedHashMap<>();
        variables.put("screen", this);
        variables.put("width", width);
        variables.put("height", height);
        variables.put("mouseX", (int) Math.round(event.x()));
        variables.put("mouseY", (int) Math.round(event.y()));
        if (UiRuntime.dispatchPointer(
                UiDocuments.VIDEO_PREVIEW,
                null,
                mcFont(),
                width,
                height,
                (int) Math.round(event.x()),
                (int) Math.round(event.y()),
                event.button(),
                Map.of(),
                variables)) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        UiMotion.end(UiMotion.VIDEO_PREVIEW);
        MinecraftGuiBridge.setScreen(McClient.getInstance(), parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public static void open(String url, @Nullable String nameHint) {
        McClient mc = McClient.getInstance();
        if (mc == null) {
            return;
        }
        VideoLoader.getOrLoad(url);
        MinecraftGuiBridge.setScreen(mc, new VideoPreviewScreen(url, nameHint));
    }

    public long durationMs(VideoEntry entry) {
        long durationMs = VideoPlayerService.durationMs(url);
        if (durationMs <= 0L && entry != null) {
            durationMs = entry.getDurationMs();
        }
        return Math.max(0L, durationMs);
    }

    private McFont mcFont() {
        return McFont.of(font);
    }
}
