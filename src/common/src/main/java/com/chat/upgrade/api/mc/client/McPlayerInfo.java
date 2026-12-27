package com.chat.upgrade.api.mc.client;

import com.chat.upgrade.api.mc.text.McText;

import java.util.UUID;

import net.minecraft.client.multiplayer.PlayerInfo;

public final class McPlayerInfo {
    private final PlayerInfo mc;

    private McPlayerInfo(PlayerInfo mc) {
        this.mc = mc;
    }

    public static McPlayerInfo of(PlayerInfo info) {
        return info == null ? null : new McPlayerInfo(info);
    }

    public PlayerInfo unwrap() {
        return mc;
    }

    public UUID id() {
        return mc.getProfile() == null ? null : mc.getProfile().id();
    }

    public String name() {
        return mc.getProfile() == null ? "" : mc.getProfile().name();
    }

    public McText tabListDisplayName() {
        return McText.of(mc.getTabListDisplayName());
    }

    public McResourceId skinTexture() {
        if (mc.getSkin() == null || mc.getSkin().body() == null) {
            return null;
        }
        return McResourceId.of(mc.getSkin().body().texturePath());
    }
}
