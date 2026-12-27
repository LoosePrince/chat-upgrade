package com.chat.upgrade.api.mc.server;

import com.chat.upgrade.api.mc.text.McText;

import net.minecraft.world.scores.PlayerTeam;

public final class McTeam {
    private final PlayerTeam mc;

    private McTeam(PlayerTeam mc) {
        this.mc = mc;
    }

    public static McTeam of(PlayerTeam team) {
        return team == null ? null : new McTeam(team);
    }

    public PlayerTeam unwrap() {
        return mc;
    }

    public String name() {
        return mc.getName();
    }

    public McText prefix() {
        return McText.fromNullable(mc.getPlayerPrefix());
    }

    public McText suffix() {
        return McText.fromNullable(mc.getPlayerSuffix());
    }

    public int colorRgb() {
        //? if >=26.2 {
        return mc.getColor().map(net.minecraft.world.scores.TeamColor::rgb).orElse(-1);
        //? } else {
        /* return mc.getColor().getColor() == null ? -1 : mc.getColor().getColor(); */
        //? }
    }
}
