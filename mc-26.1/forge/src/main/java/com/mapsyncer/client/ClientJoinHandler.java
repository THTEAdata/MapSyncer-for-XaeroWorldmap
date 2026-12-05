package com.mapsyncer.client;

import net.minecraftforge.client.event.ClientPlayerNetworkEvent;

/**
 * 客户端加入/断开事件（Forge 26.x）。
 */
public final class ClientJoinHandler {

    private ClientJoinHandler() {}

    public static void register() {
        ClientPlayerNetworkEvent.LoggingIn.BUS.addListener(event -> SyncResumeHelper.onPlayerLoggingIn());
    }

    public static void clearSyncState() {
        SyncResumeHelper.clearSyncState();
    }
}
