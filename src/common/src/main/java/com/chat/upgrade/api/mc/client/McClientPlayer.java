package com.chat.upgrade.api.mc.client;

import com.chat.upgrade.api.mc.server.McTeam;
import com.chat.upgrade.api.mc.text.McText;
import com.chat.upgrade.api.mc.util.McSound;

import java.util.UUID;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;

public final class McClientPlayer {
    private final AbstractClientPlayer mc;

    private McClientPlayer(AbstractClientPlayer mc) {
        this.mc = mc;
    }

    public static McClientPlayer of(AbstractClientPlayer player) {
        return player == null ? null : new McClientPlayer(player);
    }

    public AbstractClientPlayer unwrap() {
        return mc;
    }

    public UUID uuid() {
        return mc.getUUID();
    }

    public McText displayName() {
        return McText.fromNullable(mc.getDisplayName());
    }

    public String scoreboardName() {
        return mc.getScoreboardName();
    }

    public McTeam team() {
        return McTeam.of(mc.getTeam());
    }

    public McResourceId skinTexture() {
        if (mc.getSkin() == null || mc.getSkin().body() == null) {
            return null;
        }
        return McResourceId.of(mc.getSkin().body().texturePath());
    }

    public void sendChat(String message) {
        if (mc instanceof LocalPlayer local && local.connection != null) {
            local.connection.sendChat(message);
        }
    }

    public void sendSystemMessage(McText text) {
        if (text != null) {
            mc.sendSystemMessage(text.unwrap());
        }
    }

    public void playSound(McSound sound, float volume, float pitch) {
        if (sound != null) {
            mc.playSound(sound.unwrap(), volume, pitch);
        }
    }
}
