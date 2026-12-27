package com.chat.upgrade.fabric;

import com.chat.upgrade.bootstrap.ChatUpgradeClientBootstrap;
import com.chat.upgrade.bootstrap.ChatUpgradeCommands;
import com.chat.upgrade.feature.net.servermedia.ServerMediaNetworking;
import com.chat.upgrade.api.platform.Platform;
import com.chat.upgrade.api.platform.net.Net;
import com.chat.upgrade.api.mc.client.McClient;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

/** Fabric client entry point. */
public final class ChatUpgradeClientFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Platform.bootstrap(new FabricPlatformServices());
        Net.bind(new FabricNetworkSender());
        ChatUpgradeClientBootstrap.init();

        ServerMediaNetworking.registerClientHandlers(new FabricNetworkRegistrar());

        ClientTickEvents.END_CLIENT_TICK.register(client -> ChatUpgradeClientBootstrap.onClientTick(McClient.of(client)));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> ServerMediaNetworking.onClientDisconnect());
        ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> client.execute(ServerMediaNetworking::onClientDisconnect));
        ClientPlayConnectionEvents.JOIN.register(
                (handler, sender, client) -> client.execute(ServerMediaNetworking::onClientJoin));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
                dispatcher.register(ChatUpgradeCommands.build(new FabricCommandAdapter())));
    }
}
