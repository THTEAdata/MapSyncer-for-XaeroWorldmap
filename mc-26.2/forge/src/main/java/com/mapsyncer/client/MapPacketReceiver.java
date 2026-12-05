package com.mapsyncer.client;

/**
 * Forge 服务端包不包含客户端接收器；共享代码只在客户端路径引用它。
 */
public final class MapPacketReceiver {
    private MapPacketReceiver() {}

    public static boolean isServerInstalled() {
        return false;
    }

    public static void onDisconnect() {}
}
