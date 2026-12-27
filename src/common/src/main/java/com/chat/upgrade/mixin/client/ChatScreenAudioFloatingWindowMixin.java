package com.chat.upgrade.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRuntime;
import com.chat.upgrade.feature.chat.AudioFloatingWindow;
import com.chat.upgrade.feature.chat.ChatUpgradeChatPipelineGate;
import com.chat.upgrade.feature.chat.interaction.ChatTextSelectionState;
import com.chat.upgrade.feature.chat.surface.ChatSurfaceController;
import com.chat.upgrade.feature.chat.surface.ChatSurfaceState;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.render.McGraphics;
import com.chat.upgrade.api.mc.input.McMouseEvent;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;

@Mixin(ChatScreen.class)
public abstract class ChatScreenAudioFloatingWindowMixin {

    //? if >=26.4 {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", at = @At("TAIL"))
    private void chatupgrade$renderAudioFloatingWindow(
            GuiGraphicsExtractor graphics,
            CallbackInfo ci) {
        chatupgrade$renderAudioFloatingWindowImpl(graphics);
    }
    //? } else {
    /* @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", at = @At("TAIL")) */
    /* private void chatupgrade$renderAudioFloatingWindow( */
            /* GuiGraphicsExtractor graphics, */
            /* int mouseX, */
            /* int mouseY, */
            /* float partialTick, */
            /* CallbackInfo ci) { */
        /* chatupgrade$renderAudioFloatingWindowImpl(graphics); */
    /* } */
    //? }

    private void chatupgrade$renderAudioFloatingWindowImpl(GuiGraphicsExtractor graphics) {
        if (ChatUpgradeChatPipelineGate.isTakeoverMode()
                && ChatSurfaceController.state().overlay() != ChatSurfaceState.Overlay.NONE) {
            return;
        }
        UiRuntime.renderSurface(
                UiDocuments.AUDIO_FLOATING_WINDOW,
                McGraphics.of(graphics),
                McFont.of(((ChatScreen) (Object) this).getFont()),
                Map.of("screenWidth", graphics.guiWidth(), "screenHeight", graphics.guiHeight()));
    }

    @Inject(method = "mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z", at = @At("HEAD"), cancellable = true)
    private void chatupgrade$handleAudioFloatingMouseClick(
            MouseButtonEvent event,
            boolean doubleClick,
            CallbackInfoReturnable<Boolean> cir) {
        if (ChatUpgradeChatPipelineGate.isTakeoverMode()
                && ChatSurfaceController.state().overlay() != ChatSurfaceState.Overlay.NONE) {
            return;
        }
        if (AudioFloatingWindow.mouseClicked(McMouseEvent.of(event), ((ChatScreen) (Object) this).width, ((ChatScreen) (Object) this).height)) {
            ChatTextSelectionState.clear();
            cir.setReturnValue(true);
        }
    }

}
