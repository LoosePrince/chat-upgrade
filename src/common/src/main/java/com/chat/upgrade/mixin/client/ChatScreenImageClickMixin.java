package com.chat.upgrade.mixin.client;

import com.chat.upgrade.feature.chat.ChatUpgradeChatPipelineGate;
import com.chat.upgrade.feature.chat.ChatUpgradeInlineImageInteraction;
import com.chat.upgrade.feature.chat.interaction.ChatTextSelectionState;
import com.chat.upgrade.feature.chat.viewport.RichChatInteractionRouter;
import com.chat.upgrade.api.mc.text.McStyle;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChatScreen.class)
public abstract class ChatScreenImageClickMixin {

    @WrapOperation(
            method = "mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/ActiveTextCollector$ClickableStyleFinder;result()Lnet/minecraft/network/chat/Style;"
            )
    )
    private Style chatupgrade$styleFinderOrInlineImage(
            ActiveTextCollector.ClickableStyleFinder instance,
            Operation<Style> original,
            @Local(argsOnly = true) MouseButtonEvent event
    ) {
        if (ChatUpgradeChatPipelineGate.shouldUseRichViewportInteractions()) {
            McStyle richViewportStyle = RichChatInteractionRouter.styleForScreenClick((int) event.x(), (int) event.y());
            if (richViewportStyle != null) {
                ChatTextSelectionState.clear();
                return richViewportStyle.unwrap();
            }
            return null;
        }
        Style base = original.call(instance);
        if (base != null) {
            return base;
        }
        if (!ChatUpgradeChatPipelineGate.shouldResolveInlineChatClick()) {
            return null;
        }
        McStyle inlineStyle = ChatUpgradeInlineImageInteraction.styleForScreenClick((int) event.x(), (int) event.y());
        return inlineStyle == null ? null : inlineStyle.unwrap();
    }
}
