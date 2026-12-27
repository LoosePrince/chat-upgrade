package com.chat.upgrade.mixin.client;

import java.util.Map;

import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRuntime;
import com.chat.upgrade.feature.media.audio.VoiceShortcutService;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.render.McGraphics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds passthrough notifications after the active screen has submitted its render state. */
@Mixin(Screen.class)
public abstract class ScreenGlobalChatOverlayMixin {
    //? if >=26.4 {
    @Inject(
            method = "extractRenderStateWithTooltipAndSubtitles(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
            at = @At("TAIL"))
    private void chatupgrade$renderGlobalChatOverlay(
            GuiGraphicsExtractor graphics,
            CallbackInfo ci) {
        chatupgrade$renderGlobalChatOverlayImpl(graphics);
    }
    //? } else {
    /* @Inject( */
            /* method = "extractRenderStateWithTooltipAndSubtitles(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", */
            /* at = @At("TAIL")) */
    /* private void chatupgrade$renderGlobalChatOverlay( */
            /* GuiGraphicsExtractor graphics, */
            /* int mouseX, */
            /* int mouseY, */
            /* float partialTick, */
            /* CallbackInfo ci) { */
        /* chatupgrade$renderGlobalChatOverlayImpl(graphics); */
    /* } */
    //? }

    private void chatupgrade$renderGlobalChatOverlayImpl(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if ((Object) this instanceof ChatScreen || minecraft == null || minecraft.font == null) {
            return;
        }
        McGraphics gfx = McGraphics.of(graphics);
        McFont font = McFont.of(minecraft.font);
        VoiceShortcutService.renderPrompt(gfx, font, graphics.guiWidth(), graphics.guiHeight());
        UiRuntime.renderSurface(
                UiDocuments.MENTION_NOTIFICATION,
                gfx,
                font,
                Map.of(
                        "width", graphics.guiWidth(),
                        "height", graphics.guiHeight(),
                        "mode", "passthrough"));
    }
}