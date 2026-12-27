package com.chat.upgrade.feature.screen;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.Map;

import com.chat.upgrade.api.mc.input.McInput;
import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.bootstrap.MinecraftGuiBridge;
import com.chat.upgrade.feature.media.image.ImageLoader;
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

public final class ImagePreviewScreen extends Screen {
    private static final float ZOOM_STEP = 1.15f;
    private static final float MIN_ZOOM = 0.1f;
    private static final float MAX_ZOOM = 20.0f;

    public final String url;
    public final @Nullable String nameHint;
    private final @Nullable Screen parent;
    public float scale = 1.0f;
    public float rotationDeg = 0.0f;
    public double panX = 0.0;
    public double panY = 0.0;

    public ImagePreviewScreen(String url, @Nullable String nameHint) {
        super(McText.translatable("chatupgrade.screen.image_preview.title").unwrap());
        this.url = url;
        this.nameHint = nameHint;
        this.parent = MinecraftGuiBridge.currentScreen(McClient.getInstance());
        UiMotion.begin(UiMotion.IMAGE_PREVIEW);
    }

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
                UiDocuments.IMAGE_PREVIEW,
                guiGraphics,
                mcFont(),
                mouseX,
                mouseY,
                partialTick,
                Map.of("screen", this, "width", width, "height", height));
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

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (event.button() == McInput.MOUSE_BUTTON_LEFT) {
            panX += dragX;
            panY += dragY;
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY > 0.0) {
            zoomBy(ZOOM_STEP);
            return true;
        }
        if (scrollY < 0.0) {
            zoomBy(1.0f / ZOOM_STEP);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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
                UiDocuments.IMAGE_PREVIEW,
                null,
                mcFont(),
                width,
                height,
                (int) Math.round(event.x()),
                (int) Math.round(event.y()),
                event.button(),
                Map.of(
                        "--image-zoom", String.valueOf(scale),
                        "--image-rotation", String.valueOf(rotationDeg),
                        "--image-pan-x", String.valueOf(panX),
                        "--image-pan-y", String.valueOf(panY)),
                variables)) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        UiMotion.end(UiMotion.IMAGE_PREVIEW);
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
        ImageLoader.getOrLoad(url);
        MinecraftGuiBridge.setScreen(mc, new ImagePreviewScreen(url, nameHint));
    }

    public void resetTransform() {
        scale = 1.0f;
        rotationDeg = 0.0f;
        panX = 0.0;
        panY = 0.0;
    }

    public void zoomBy(float factor) {
        scale = Math.clamp(scale * factor, MIN_ZOOM, MAX_ZOOM);
    }

    public void zoomIn() {
        zoomBy(ZOOM_STEP);
    }

    public void zoomOut() {
        zoomBy(1.0f / ZOOM_STEP);
    }

    public void rotate() {
        rotationDeg += 90.0f;
    }

    private McFont mcFont() {
        return McFont.of(font);
    }
}
