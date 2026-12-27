package com.chat.upgrade.feature.chat;

import com.chat.upgrade.feature.net.servermedia.ServerMediaNetworking;
import com.chat.upgrade.feature.chat.interaction.ChatTextSelectionState;
import com.chat.upgrade.feature.chat.notification.MentionNotificationService;
import com.chat.upgrade.feature.chat.state.ChatMessageGroupStore;
import com.chat.upgrade.feature.chat.state.ChatPrivateMessageResolver;
import com.chat.upgrade.feature.chat.state.RichChatIngress;
import com.chat.upgrade.feature.chat.state.RichChatProjectionCoordinator;
import com.chat.upgrade.feature.chat.surface.ChatMessageGroupSidebar;
import com.chat.upgrade.feature.chat.viewport.RichChatInteractionRouter;
import com.chat.upgrade.feature.chat.viewport.RichChatViewport;

/** Coordinates state owned by the vanilla and rich chat pipelines. */
public final class ChatMessageClearService {
    private ChatMessageClearService() {
    }

    public static void clearRuntimeState() {
        RichChatIngress.clear();
        RichChatProjectionCoordinator.clear();
        ChatMessageGroupStore.clearSession();
        ChatMessageGroupSidebar.clearSession();
        ChatPrivateMessageResolver.clearSession();
        RichChatInteractionRouter.clear();
        ChatTextSelectionState.clear();
        MentionNotificationService.clear();
        RichChatViewport.invalidateAll();
        RichChatViewport.state().clear();
        ChatUpgradeChatRenderState.cancelWheelOverscroll();
        UpgradePhantomCoordinator.clear();
        UpgradePhantomHudLayout.clearLayoutRegistrations();
    }

    public static void clearMessagesAndHistory() {
        clearRuntimeState();
        ServerMediaNetworking.clearClientChatHistory();
    }
}