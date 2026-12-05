package com.mapsyncer.client;

import com.mapsyncer.network.NetworkManager;

/**
 * 客户端地图数据包接收器（Forge 26.x）。
 * 业务逻辑在共享的 MapPacketHandler。
 */
public final class MapPacketReceiver {

    private MapPacketReceiver() {}

    public static void register() {
        NetworkManager.registerHandlers(null);
        MapPacketHandler.registerHandlers();
    }

    public static boolean isSyncInProgress() { return MapPacketHandler.isSyncInProgress(); }
    public static boolean isServerInstalled() { return MapPacketHandler.isServerInstalled(); }
    public static void resetServerStatus() { MapPacketHandler.resetServerStatus(); }
    public static void clearSyncData() { MapPacketHandler.clearSyncData(); }
    public static void clearReceivedChunks() { MapPacketHandler.clearReceivedChunks(); }
    public static boolean isSyncStale() { return MapPacketHandler.isSyncStale(); }
    public static void prepareSyncForDimension(String targetDimension) { MapPacketHandler.prepareSyncForDimension(targetDimension); }
    public static void onDisconnect() { MapPacketHandler.onDisconnect(); }
}
