package com.chat.upgrade.platform.net;

import com.chat.upgrade.mc.McServer;
import com.chat.upgrade.mc.McServerPlayer;

/** Context handed to a server-side payload handler. */
public interface ServerPlayContext {
    /** Run the task on the server thread. */
    void execute(Runnable task);

    /** The player that sent the payload. */
    McServerPlayer player();

    /** The server the payload was received on. */
    McServer server();
}
