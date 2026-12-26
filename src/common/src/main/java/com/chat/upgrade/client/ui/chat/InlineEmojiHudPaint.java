package com.chat.upgrade.client.ui.chat;

import java.util.List;

import com.chat.upgrade.client.media.image.ImageEntry;
import com.chat.upgrade.client.media.image.ImageLoader;
import com.chat.upgrade.client.ui.render.GuiPipelines;
import com.chat.upgrade.mc.McClient;
import com.chat.upgrade.mc.McColor;
import com.chat.upgrade.mc.McFont;
import com.chat.upgrade.mc.McFormattedText;
import com.chat.upgrade.mc.McGraphics;
import com.chat.upgrade.mc.McPipelines;
import com.chat.upgrade.mc.McResourceId;
import com.chat.upgrade.mc.McUtil;

import net.minecraft.client.multiplayer.chat.GuiMessage;

public final class InlineEmojiHudPaint {

    private InlineEmojiHudPaint() {
    }

    public static void paintLineEmoji(GuiMessage.Line line, int messageY, float opacity) {
        if (!(((Object) line) instanceof com.chat.upgrade.client.mixininterface.ImageAttachable attachable)) {
            return;
        }
        List<InlineEmojiSlot> slots = attachable.chatupgrade$getInlineEmojiSlots();
        if (slots == null || slots.isEmpty()) {
            return;
        }
        McGraphics gfx = ChatUpgradeRenderScope.current();
        if (gfx == null) {
            return;
        }
        McFont font = McClient.getInstance().font();
        McFormattedText content = McFormattedText.of(line.content());
        for (InlineEmojiSlot slot : slots) {
            InlineEmojiLayout.Placement placement = InlineEmojiLayout.place(
                    font,
                    content,
                    slot.charIndex(),
                    0,
                    messageY);
            paintSingle(
                    gfx,
                    slot.iconUrl(),
                    placement.x(),
                    placement.y(),
                    placement.size(),
                    opacity);
        }
    }

    private static void paintSingle(McGraphics gfx, String url, int x, int y, int size, float opacity) {
        ImageEntry entry = ImageLoader.getOrLoad(url);
        switch (entry.getState()) {
            case FAILED -> {
                return;
            }
            case LOADING -> gfx.fill(x, y, x + size, y + size, argb(opacity * 0.85f, 28, 28, 32));
            case LOADED -> {
                McResourceId textureId = entry.isAnimated() ? entry.textureIdAtMillis(McUtil.millis())
                        : entry.getTextureId();
                if (textureId == null) {
                    return;
                }
                gfx.blit(
                        McPipelines.TEXTURED,
                        textureId,
                        x, y,
                        0.0f, 0.0f,
                        size, size,
                        entry.getTextureWidth(), entry.getTextureHeight(),
                        entry.getTextureWidth(), entry.getTextureHeight(),
                        McColor.white(opacity));
            }
        }
    }

    private static int argb(float opacity, int r, int g, int b) {
        int a = Math.clamp(Math.round(opacity * 255.0f), 0, 255);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
