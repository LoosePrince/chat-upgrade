package com.chat.upgrade.api.mc.render;

import com.chat.upgrade.api.mc.text.McFormattedText;

import java.util.function.Consumer;

import org.joml.Matrix3x2f;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;

public final class McChatGraphics {
    private final ChatComponent.ChatGraphicsAccess mc;

    private McChatGraphics(ChatComponent.ChatGraphicsAccess mc) {
        this.mc = mc;
    }

    public static McChatGraphics of(ChatComponent.ChatGraphicsAccess graphics) {
        return graphics == null ? null : new McChatGraphics(graphics);
    }

    public ChatComponent.ChatGraphicsAccess unwrap() {
        return mc;
    }

    public void updatePose(Consumer<Matrix3x2f> consumer) {
        mc.updatePose(consumer);
    }

    public void fill(int x1, int y1, int x2, int y2, int color) {
        mc.fill(x1, y1, x2, y2, color);
    }

    public boolean handleMessage(int y, float opacity, McFormattedText text) {
        return mc.handleMessage(y, opacity, text == null ? McFormattedText.EMPTY.unwrap() : text.unwrap());
    }

    public void handleTag(int x, int y, int width, int height, float opacity, GuiMessageTag tag) {
        mc.handleTag(x, y, width, height, opacity, tag);
    }

    public void handleTagIcon(int x, int y, boolean bl, GuiMessageTag tag, GuiMessageTag.Icon icon) {
        mc.handleTagIcon(x, y, bl, tag, icon);
    }
}
