package com.chat.upgrade.api.platform.net;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

@FunctionalInterface
public interface ClientReceiver<P extends CustomPacketPayload> {
    void receive(P payload, ClientPlayContext context);
}
