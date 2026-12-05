package com.mapsyncer.server;

import com.mapsyncer.network.NetworkManager;

/**
 * Forge 平台网络注册薄包装器。
 */
public final class ServerSyncHandler {

    private ServerSyncHandler() {}

    public static void register() {
        NetworkManager.registerHandlers(null);
        ServerSyncHandlerLogic.registerHandlers();
    }
}
