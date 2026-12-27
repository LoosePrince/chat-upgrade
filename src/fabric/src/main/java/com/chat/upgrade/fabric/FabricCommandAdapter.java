package com.chat.upgrade.fabric;

import com.chat.upgrade.api.platform.command.CommandAdapter;
import com.chat.upgrade.api.platform.command.CommandSink;

import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import com.chat.upgrade.api.mc.text.McText;

public final class FabricCommandAdapter implements CommandAdapter<FabricClientCommandSource> {
    @Override
    public CommandSink sink(FabricClientCommandSource source) {
        return new CommandSink() {
            @Override
            public void feedback(McText message) {
                source.sendFeedback(message.unwrap());
            }

            @Override
            public void error(McText message) {
                source.sendError(message.unwrap());
            }
        };
    }
}
