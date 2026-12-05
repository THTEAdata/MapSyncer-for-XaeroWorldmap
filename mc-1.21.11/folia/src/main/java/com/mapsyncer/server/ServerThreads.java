package com.mapsyncer.server;

import net.minecraft.server.MinecraftServer;

/**
 * 平台无关的“回到服务器线程”入口。
 *
 * <p>Paper：{@link MinecraftServer#execute(Runnable)}；
 * Folia：该方法会抛 {@link UnsupportedOperationException}，需改走
 * GlobalRegionScheduler。由平台层在启动时注入 runner。</p>
 */
public final class ServerThreads {

    public interface Runner {
        void run(MinecraftServer server, Runnable task);
    }

    private static volatile Runner runner;

    private ServerThreads() {}

    public static void setRunner(Runner r) {
        runner = r;
    }

    public static void execute(MinecraftServer server, Runnable task) {
        Runner r = runner;
        if (r != null) {
            r.run(server, task);
            return;
        }
        server.execute(task);
    }
}
