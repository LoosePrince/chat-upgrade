package com.chat.upgrade.ui.api;

import com.chat.upgrade.ui.action.UiActionHit;
import com.chat.upgrade.ui.layout.UiLayoutBox;

import java.util.Map;

import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.render.McGraphics;

/** Standard render entry point used by the mod and external integrations. */
public final class UiRuntime {
    private UiRuntime() {
    }

    public static boolean renderSurface(
            String surfaceId,
            McGraphics graphics,
            McFont font,
            Map<String, Object> variables) {
        if (graphics == null) {
            return renderSurface(surfaceId, null, font, 0, 0, 0.0F, variables);
        }
        return renderSurface(
                surfaceId,
                graphics,
                font,
                graphics.mouseX(),
                graphics.mouseY(),
                graphics.partialTicks(),
                variables);
    }

    public static boolean renderSurface(
            String surfaceId,
            McGraphics graphics,
            McFont font,
            int mouseX,
            int mouseY,
            float partialTick,
            Map<String, Object> variables) {
        return UiRegistry.INSTANCE.renderSurface(surfaceId, graphics, font, mouseX, mouseY, partialTick, variables);
    }

    public static boolean dispatchPointer(
            String documentId,
            McGraphics graphics,
            McFont font,
            int mouseX,
            int mouseY,
            int button,
            Map<String, Object> variables) {
        return UiRegistry.INSTANCE.dispatchPointer(documentId, graphics, font, mouseX, mouseY, button, variables);
    }

    public static boolean dispatchPointer(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            int mouseX,
            int mouseY,
            int button,
            Map<String, Object> variables) {
        return UiRegistry.INSTANCE.dispatchPointer(
                documentId,
                graphics,
                font,
                screenWidth,
                screenHeight,
                mouseX,
                mouseY,
                button,
                variables);
    }

    public static boolean dispatchPointer(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            int mouseX,
            int mouseY,
            int button,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        return UiRegistry.INSTANCE.dispatchPointer(
                documentId,
                graphics,
                font,
                screenWidth,
                screenHeight,
                mouseX,
                mouseY,
                button,
                runtimeVariables,
                variables);
    }

    public static UiActionHit actionAt(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            int mouseX,
            int mouseY,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        return UiRegistry.INSTANCE.actionAt(
                documentId,
                graphics,
                font,
                screenWidth,
                screenHeight,
                mouseX,
                mouseY,
                runtimeVariables,
                variables);
    }

    public static UiLayoutBox boundsOf(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            String targetId,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        return UiRegistry.INSTANCE.boundsOf(
                documentId,
                graphics,
                font,
                screenWidth,
                screenHeight,
                targetId,
                runtimeVariables,
                variables);
    }

    public static UiLayoutBox boundsOfExpanded(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            String targetId,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        return UiRegistry.INSTANCE.boundsOfExpanded(
                documentId,
                graphics,
                font,
                screenWidth,
                screenHeight,
                targetId,
                runtimeVariables,
                variables);
    }

    public static UiLayoutBox boundsOfNth(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            String targetId,
            int occurrence,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        return UiRegistry.INSTANCE.boundsOfNth(
                documentId,
                graphics,
                font,
                screenWidth,
                screenHeight,
                targetId,
                occurrence,
                runtimeVariables,
                variables);
    }

    public static Map<String, java.util.List<UiLayoutBox>> layoutBoxes(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            java.util.Set<String> targetIds,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        return UiRegistry.INSTANCE.layoutBoxes(
                documentId,
                graphics,
                font,
                screenWidth,
                screenHeight,
                targetIds,
                runtimeVariables,
                variables);
    }

    public static boolean dispatchScroll(
            String documentId,
            McGraphics graphics,
            McFont font,
            int mouseX,
            int mouseY,
            double scrollY,
            Map<String, Object> variables) {
        return UiRegistry.INSTANCE.dispatchScroll(documentId, graphics, font, mouseX, mouseY, scrollY, variables);
    }

    public static boolean hitTest(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            int mouseX,
            int mouseY,
            String targetId,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        return UiRegistry.INSTANCE.hitTest(
                documentId,
                graphics,
                font,
                screenWidth,
                screenHeight,
                mouseX,
                mouseY,
                targetId,
                runtimeVariables,
                variables);
    }

    public static boolean dispatchScroll(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            int mouseX,
            int mouseY,
            double scrollY,
            Map<String, String> runtimeVariables,
            Map<String, Object> variables) {
        return UiRegistry.INSTANCE.dispatchScroll(
                documentId,
                graphics,
                font,
                screenWidth,
                screenHeight,
                mouseX,
                mouseY,
                scrollY,
                runtimeVariables,
                variables);
    }

    public static boolean dispatchScroll(
            String documentId,
            McGraphics graphics,
            McFont font,
            int screenWidth,
            int screenHeight,
            int mouseX,
            int mouseY,
            double scrollY,
            Map<String, Object> variables) {
        return UiRegistry.INSTANCE.dispatchScroll(
                documentId,
                graphics,
                font,
                screenWidth,
                screenHeight,
                mouseX,
                mouseY,
                scrollY,
                variables);
    }
}
