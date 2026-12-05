package com.mapsyncer.paper;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.function.Consumer;

/**
 * Paper / Folia 调度适配层。
 *
 * <p>Folia 没有全局 Bukkit 调度器，必须用 GlobalRegionScheduler / AsyncScheduler /
 * EntityScheduler。这里用反射调用，保持同一个 jar 在 Paper 与 Folia 上都能运行。</p>
 */
public final class PlatformScheduler {

    private static final boolean FOLIA = detect();

    private PlatformScheduler() {}

    private static boolean detect() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isFolia() {
        return FOLIA;
    }

    @SuppressWarnings("unchecked")
    private static Consumer<Object> consumerOf(Runnable task) {
        return st -> task.run();
    }

    /** 主线程 / 全局区域线程执行 */
    public static void runGlobal(Plugin plugin, Runnable task) {
        if (!FOLIA) {
            Bukkit.getScheduler().runTask(plugin, task);
            return;
        }
        try {
            Object sched = Bukkit.class.getMethod("getGlobalRegionScheduler").invoke(null);
            sched.getClass().getMethod("execute", Plugin.class, Runnable.class).invoke(sched, plugin, task);
        } catch (Throwable t) {
            task.run();
        }
    }

    /** 延迟执行（tick） */
    public static void runLaterGlobal(Plugin plugin, Runnable task, long delayTicks) {
        if (!FOLIA) {
            Bukkit.getScheduler().runTaskLater(plugin, task, delayTicks);
            return;
        }
        try {
            Object sched = Bukkit.class.getMethod("getGlobalRegionScheduler").invoke(null);
            sched.getClass().getMethod("runDelayed", Plugin.class, Consumer.class, long.class)
                    .invoke(sched, plugin, consumerOf(task), Math.max(1L, delayTicks));
        } catch (Throwable t) {
            task.run();
        }
    }

    /** 异步执行 */
    public static void runAsync(Plugin plugin, Runnable task) {
        if (!FOLIA) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, task);
            return;
        }
        try {
            Object sched = Bukkit.class.getMethod("getAsyncScheduler").invoke(null);
            sched.getClass().getMethod("runNow", Plugin.class, Consumer.class)
                    .invoke(sched, plugin, consumerOf(task));
        } catch (Throwable t) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, task);
        }
    }

    /** 定时执行（tick） */
    public static void runTimer(Plugin plugin, Runnable task, long delayTicks, long periodTicks) {
        if (!FOLIA) {
            Bukkit.getScheduler().runTaskTimer(plugin, task, delayTicks, periodTicks);
            return;
        }
        try {
            Object sched = Bukkit.class.getMethod("getGlobalRegionScheduler").invoke(null);
            sched.getClass().getMethod("runAtFixedRate", Plugin.class, Consumer.class, long.class, long.class)
                    .invoke(sched, plugin, consumerOf(task), Math.max(1L, delayTicks), Math.max(1L, periodTicks));
        } catch (Throwable t) {
            Bukkit.getScheduler().runTaskTimer(plugin, task, delayTicks, periodTicks);
        }
    }

    /** 在该玩家所属区域线程执行 */
    public static void runForPlayer(Plugin plugin, Player player, Runnable task) {
        if (!FOLIA) {
            Bukkit.getScheduler().runTask(plugin, task);
            return;
        }
        try {
            Object sched = player.getClass().getMethod("getScheduler").invoke(player);
            sched.getClass().getMethod("run", Plugin.class, Consumer.class, Runnable.class)
                    .invoke(sched, plugin, consumerOf(task), (Runnable) () -> { });
        } catch (Throwable t) {
            task.run();
        }
    }
}
