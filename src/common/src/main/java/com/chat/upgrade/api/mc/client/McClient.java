package com.chat.upgrade.api.mc.client;

import com.chat.upgrade.api.mc.text.McFont;

import com.chat.upgrade.bootstrap.MinecraftGuiBridge;

import com.chat.upgrade.mixin.client.MouseHandlerActiveButtonAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public final class McClient {
    private final Minecraft mc;

    private McClient(Minecraft mc) {
        this.mc = mc;
    }

    public static McClient getInstance() {
        return of(Minecraft.getInstance());
    }

    public static McClient of(Minecraft mc) {
        return mc == null ? null : new McClient(mc);
    }

    public Minecraft unwrap() {
        return mc;
    }

    public McFont font() {
        return McFont.of(mc.font);
    }

    public McClientPlayer player() {
        return McClientPlayer.of(mc.player);
    }

    public McClientLevel level() {
        return McClientLevel.of(mc.level);
    }

    public McClientConnection connection() {
        return McClientConnection.of(mc.getConnection());
    }

    public McWindow window() {
        return McWindow.of(mc.getWindow());
    }

    public void execute(Runnable task) {
        mc.execute(task);
    }

    public void setClipboard(String value) {
        mc.keyboardHandler.setClipboard(value);
    }

    public void setIgnoreFirstMove() {
        mc.mouseHandler.setIgnoreFirstMove();
    }

    public void releaseAllKeys() {
        KeyMapping.releaseAll();
    }

    public void clearActiveMouseButton() {
        if (mc.mouseHandler instanceof MouseHandlerActiveButtonAccessor access) {
            access.chatupgrade$setActiveButton(null);
        }
    }

    public int guiTicks() {
        return MinecraftGuiBridge.guiTicks(mc);
    }

    public String singleplayerWorldPath() {
        return mc.getSingleplayerServer() == null
                ? null
                : mc.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                        .toAbsolutePath().normalize().toString();
    }

    public String currentServerIp() {
        return mc.getCurrentServer() == null ? null : mc.getCurrentServer().ip;
    }
}
