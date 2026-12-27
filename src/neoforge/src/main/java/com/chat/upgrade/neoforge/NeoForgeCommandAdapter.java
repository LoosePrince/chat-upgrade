package com.chat.upgrade.neoforge;

import com.chat.upgrade.api.platform.command.CommandAdapter;
import com.chat.upgrade.api.platform.command.CommandSink;

import net.minecraft.commands.CommandSourceStack;
import com.chat.upgrade.api.mc.text.McText;

public final class NeoForgeCommandAdapter implements CommandAdapter<CommandSourceStack> {
    @Override
    public CommandSink sink(CommandSourceStack source) {
        return new CommandSink() {
            @Override
            public void feedback(McText message) {
                source.sendSuccess(message::unwrap, false);
            }

            @Override
            public void error(McText message) {
                source.sendFailure(message.unwrap());
            }
        };
    }
}
