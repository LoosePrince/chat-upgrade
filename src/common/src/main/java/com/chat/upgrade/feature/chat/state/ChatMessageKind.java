package com.chat.upgrade.feature.chat.state;

public enum ChatMessageKind {
    PLAYER,
    SYSTEM,
    GAME,
    ANNOUNCEMENT,
    ERROR;

    public boolean playerAuthored() {
        return this == PLAYER;
    }

    public boolean systemLike() {
        return this != PLAYER;
    }
}