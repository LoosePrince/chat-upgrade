package com.chat.upgrade.mixin.client;

import com.chat.upgrade.ui.layout.UiBounds;
import java.util.Map;

import com.chat.upgrade.bootstrap.MinecraftGuiBridge;
import com.chat.upgrade.feature.chat.ChatGraphicsAccessBridge;
import com.chat.upgrade.feature.chat.ChatUpgradeChatPipelineGate;
import com.chat.upgrade.feature.chat.ChatUpgradeChatRenderState;
import com.chat.upgrade.ui.api.UiMotion;
import com.chat.upgrade.feature.chat.scene.ChatScene;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRuntime;
import com.chat.upgrade.feature.chat.surface.ChatPresentationMode;
import com.chat.upgrade.feature.chat.surface.ChatSurfaceController;
import com.chat.upgrade.feature.chat.surface.ChatSurfaceFrame;
import com.chat.upgrade.feature.chat.viewport.RichChatInteractionRouter;
import com.chat.upgrade.feature.chat.viewport.RichChatMediaHoverState;
import com.chat.upgrade.feature.chat.viewport.RichChatLayout;
import com.chat.upgrade.feature.chat.viewport.RichChatLayoutEngine;
import com.chat.upgrade.feature.chat.viewport.RichChatViewport;
import com.chat.upgrade.feature.chat.viewport.RichChatViewportMetrics;
import com.chat.upgrade.feature.chat.viewport.RichChatViewportState;
import com.chat.upgrade.ui.render.UiPrimitives;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.cursor.CursorTypes;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ActiveTextCollector;
import com.chat.upgrade.api.mc.render.McChatGraphics;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.render.McGraphics;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;

import org.joml.Matrix3x2f;
import org.joml.Vector2f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChatComponent.class)
public abstract class ChatComponentRichViewportMixin {
    @Unique
    private static final RichChatLayoutEngine chatupgrade$layoutEngine = new RichChatLayoutEngine();

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private boolean newMessageSinceScroll;

    @Shadow
    protected abstract int getWidth();

    @Shadow
    protected abstract int getHeight();

    @Shadow
    protected abstract double getScale();

    @WrapOperation(
            //? if >=26.4 {
            method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;ILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
            //? } else {
            /* method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V", */
            //? }
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/ChatComponent;extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V"
            )
    )
    private void chatupgrade$renderRichViewport(
            ChatComponent instance,
            ChatComponent.ChatGraphicsAccess graphics,
            int screenHeight,
            int ticks,
            ChatComponent.DisplayMode displayMode,
            Operation<Void> original) {
        if (!ChatUpgradeChatPipelineGate.isTakeoverMode()) {
            RichChatMediaHoverState.clear();
            RichChatInteractionRouter.cancelPointerCapture();
            RichChatInteractionRouter.clearActiveLayout();
            original.call(instance, graphics, screenHeight, ticks, displayMode);
            return;
        }

        McGraphics extractor = ChatGraphicsAccessBridge.unwrap(graphics);
        int screenWidth = extractor == null
                ? minecraft.getWindow().getGuiScaledWidth()
                : extractor.guiWidth();
        ChatSurfaceFrame surfaceFrame = ChatSurfaceController.synchronize(
                screenWidth,
                screenHeight,
                displayMode.foreground,
                MinecraftGuiBridge.showRestrictedPrompt(displayMode));
        McFont font = McFont.of(minecraft.font);
        McGraphics gfx = extractor;
        RichChatViewportMetrics metrics = chatupgrade$metrics(screenHeight, displayMode, surfaceFrame);
        RichChatLayout layout = chatupgrade$layoutEngine.layoutFromStore(
                font,
                metrics,
                surfaceFrame.appearance(),
                surfaceFrame.presentationMode());
        ChatScene scene = new ChatScene(surfaceFrame, metrics, layout);
        boolean paintsTimeline = !surfaceFrame.restricted() && layout.totalHeight() > 0;

        if (extractor != null) {
            UiRuntime.renderSurface(UiDocuments.CHAT_SURFACE, gfx, font, Map.of("scene", scene));
        }

        RichChatViewportState state = RichChatViewport.state();
        state.updateContentBounds(paintsTimeline ? layout.totalHeight() : 0, metrics.visibleHeight());
        state.tickSmoothOffset();
        int contentToLocalY = metrics.chatBottom() - (layout.totalHeight() - state.visualScrollPx());

        boolean ownsClip = false;
        if (extractor != null) {
            chatupgrade$beginClip(gfx, screenHeight, metrics, surfaceFrame);
            ownsClip = true;
        }

        int surfaceTranslateX = surfaceFrame.presentationMode() == ChatPresentationMode.OPEN_PANEL
                ? surfaceFrame.messageViewportBounds().left() + 4 + UiMotion.enterFromLeft(UiMotion.CHAT_PANEL, 28)
                : 4;
        graphics.updatePose(pose -> {
            pose.scale((float) metrics.scale(), (float) metrics.scale());
            pose.translate(surfaceTranslateX, 0.0F);
        });
        try {
            Matrix3x2f activePose = chatupgrade$activePose(graphics, extractor);
            UiBounds viewportBounds = chatupgrade$viewportBounds(metrics);
            if (displayMode.foreground && paintsTimeline && activePose != null) {
                RichChatInteractionRouter.setActiveLayout(
                        layout,
                        state,
                        activePose,
                        contentToLocalY,
                        viewportBounds,
                        surfaceFrame.appearance(),
                        surfaceFrame.presentationMode() == ChatPresentationMode.OPEN_PANEL
                                && surfaceFrame.appearance().vanillaStyleInput());
            } else {
                RichChatInteractionRouter.clearActiveLayout();
            }
            if (displayMode.foreground && graphics instanceof ChatUpgradeDrawingFocusedAccessor focused) {
                Vector2f localMouse = focused.chatupgrade$localMousePos();
                RichChatMediaHoverState.update(localMouse.x, localMouse.y);
            } else {
                RichChatMediaHoverState.clear();
            }
            if (paintsTimeline) {
                Runnable paintTimeline = () -> {
                    Map<String, Object> variables = new java.util.LinkedHashMap<>();
                    variables.put("chatGraphics", McChatGraphics.of(graphics));
                    variables.put("extractor", gfx);
                    variables.put("scene", scene);
                    variables.put("state", state);
                    variables.put("contentToLocalY", contentToLocalY);
                    variables.put("ticks", ticks);
                    variables.put("foreground", displayMode.foreground);
                    variables.put("newMessageSinceScroll", newMessageSinceScroll);
                    UiRuntime.renderSurface(UiDocuments.CHAT_TIMELINE, gfx, font, variables);
                };
                if (extractor != null
                        && surfaceFrame.presentationMode() == ChatPresentationMode.OPEN_PANEL
                        && surfaceFrame.appearance().vanillaStyleInput()
                        && surfaceFrame.appearance().cornerRadius() > 0) {
                    UiPrimitives.withBottomRoundedClip(
                            gfx,
                            viewportBounds,
                            surfaceFrame.appearance().cornerRadius(),
                            paintTimeline);
                } else {
                    paintTimeline.run();
                }
            }
            if (displayMode.foreground && paintsTimeline) {
                chatupgrade$showRichHover(graphics, gfx, font);
            }
        } finally {
            if (ownsClip && extractor != null) {
                ChatUpgradeChatRenderState.endRenderPass(gfx);
            }
        }
    }

    @Unique
    private void chatupgrade$beginClip(
            McGraphics extractor,
            int screenHeight,
            RichChatViewportMetrics metrics,
            ChatSurfaceFrame surfaceFrame) {
        if (surfaceFrame.presentationMode() == ChatPresentationMode.OPEN_PANEL) {
            UiBounds viewport = surfaceFrame.messageViewportBounds();
            ChatUpgradeChatRenderState.beginSurfaceRenderPass(
                    extractor,
                    viewport.left(),
                    viewport.top(),
                    viewport.right(),
                    viewport.bottom());
            return;
        }
        ChatUpgradeChatRenderState.beginRenderPass(
                extractor,
                screenHeight,
                metrics.scale(),
                metrics.visibleHeight(),
                metrics.maxWidth());
    }

    @Unique
    private Matrix3x2f chatupgrade$activePose(
            ChatComponent.ChatGraphicsAccess graphics,
            McGraphics extractor) {
        if (extractor != null) {
            return new Matrix3x2f(extractor.pose().unwrap());
        }
        if (graphics instanceof ChatUpgradeClickableTextOnlyGraphicsAccessor clickable) {
            ActiveTextCollector output = clickable.chatupgrade$output();
            if (output != null) {
                return new Matrix3x2f(output.defaultParameters().pose());
            }
        }
        return null;
    }

    @Unique
    private UiBounds chatupgrade$viewportBounds(RichChatViewportMetrics metrics) {
        return UiBounds.ofSize(
                metrics.backgroundLeft(),
                metrics.chatBottom() - metrics.visibleHeight(),
                metrics.backgroundRight() - metrics.backgroundLeft(),
                metrics.visibleHeight());
    }

    @Unique
    private void chatupgrade$showRichHover(
            ChatComponent.ChatGraphicsAccess graphics,
            McGraphics extractor,
            McFont font) {
        if (extractor == null || !(graphics instanceof ChatUpgradeDrawingFocusedAccessor focused)) {
            return;
        }
        Vector2f local = focused.chatupgrade$localMousePos();
        boolean tooltip = RichChatInteractionRouter.showTooltipForLocalHover(
                extractor,
                font,
                local.x,
                local.y,
                focused.chatupgrade$globalMouseX(),
                focused.chatupgrade$globalMouseY());
        if (tooltip || RichChatInteractionRouter.styleForLocalClick(local.x, local.y) != null) {
            extractor.unwrap().requestCursor(CursorTypes.POINTING_HAND);
        }
    }

    @Unique
    private RichChatViewportMetrics chatupgrade$metrics(
            int screenHeight,
            ChatComponent.DisplayMode displayMode,
            ChatSurfaceFrame surfaceFrame) {
        float textOpacity = minecraft.options.chatOpacity().get().floatValue() * 0.9F + 0.1F;
        float backgroundOpacity = minecraft.options.textBackgroundOpacity().get().floatValue();
        if (surfaceFrame.presentationMode() == ChatPresentationMode.OPEN_PANEL) {
            UiBounds viewport = surfaceFrame.messageViewportBounds();
            int contentInset = 12;
            return RichChatViewportMetrics.forSurface(
                    screenHeight,
                    Math.max(1, viewport.width() - contentInset),
                    viewport.height(),
                    viewport.bottom(),
                    0.0D,
                    textOpacity,
                    backgroundOpacity,
                    true);
        }
        return RichChatViewportMetrics.fromVanilla(
                screenHeight,
                getScale(),
                getWidth(),
                getHeight(),
                0.0D,
                textOpacity,
                backgroundOpacity,
                displayMode.foreground);
    }

}