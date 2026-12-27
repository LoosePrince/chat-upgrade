package com.chat.upgrade.api.mc.input;

import net.minecraft.client.input.CharacterEvent;

public final class McCharEvent {
    private final CharacterEvent mc;

    private McCharEvent(CharacterEvent mc) {
        this.mc = mc;
    }

    public static McCharEvent of(CharacterEvent event) {
        return event == null ? null : new McCharEvent(event);
    }

    public CharacterEvent unwrap() {
        return mc;
    }

    public int codepoint() {
        return mc.codepoint();
    }

    public String codepointAsString() {
        return mc.codepointAsString();
    }

    public boolean isAllowedChatCharacter() {
        return mc.isAllowedChatCharacter();
    }
}
