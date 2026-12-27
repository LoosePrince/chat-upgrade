package com.chat.upgrade.api.mc.server;

import java.nio.file.Path;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

public final class McServer {
    private final MinecraftServer mc;

    private McServer(MinecraftServer mc) {
        this.mc = mc;
    }

    public static McServer of(MinecraftServer server) {
        return server == null ? null : new McServer(server);
    }

    public MinecraftServer unwrap() {
        return mc;
    }

    public McPlayerList playerList() {
        return McPlayerList.of(mc.getPlayerList());
    }

    public Path worldPath() {
        return mc.getWorldPath(LevelResource.ROOT);
    }

    public void execute(Runnable task) {
        mc.execute(task);
    }
}
