package com.chat.upgrade.client.ui.chat;
import com.chat.upgrade.client.mixin.ChatDrawingGraphicsAccessor;
import com.chat.upgrade.mc.McGraphics;
import org.jetbrains.annotations.Nullable;

public final class ChatGraphicsAccessBridge {
    private ChatGraphicsAccessBridge() {}

    public static @Nullable McGraphics unwrap(@Nullable net.minecraft.client.gui.components.ChatComponent.ChatGraphicsAccess access) {
        if (access == null) return null;
        if (access instanceof ChatDrawingGraphicsAccessor a) {
            return McGraphics.of(a.chatupgrade$graphics());
        }
        return null;
    }
}
