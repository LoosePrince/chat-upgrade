package com.chat.upgrade.api.mc.text;

import net.minecraft.network.chat.MessageSignature;

public final class McMessageSignature {
    private final MessageSignature mc;

    private McMessageSignature(MessageSignature mc) {
        this.mc = mc;
    }

    public static McMessageSignature of(MessageSignature signature) {
        return signature == null ? null : new McMessageSignature(signature);
    }

    public MessageSignature unwrap() {
        return mc;
    }
}
