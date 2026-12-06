package com.mapsyncer.server;

import com.mapsyncer.config.ModConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/**
 * Forge 26.x 管理动作处理：只计算并返回结果，回执由网络层发送。
 */
public final class AdminServerHandler {

    public record Result(String action, boolean ok, String message) {}

    private AdminServerHandler() {}

    public static Result handle(ServerPlayer player, String action, String arg) {
        if (!player.permissions().hasPermission(new net.minecraft.server.permissions.Permission.HasCommandLevel(
                net.minecraft.server.permissions.PermissionLevel.OWNERS))) {
            return new Result(action, false, "需要 OP 权限（等级 4）");
        }
        String a = arg == null ? "" : arg.trim();
        try {
            switch (action) {
                case "generate_all" -> {
                    run(player, "mapsyncer generate all");
                    return new Result(action, true, "已开始生成全部维度");
                }
                case "force_current" -> {
                    String dim = player.level().dimension().identifier().toString();
                    run(player, "mapsyncer generate " + dim + " --force");
                    return new Result(action, true, "已开始强制重生成 " + dim);
                }
                case "set_radius" -> {
                    int radius = Integer.parseInt(a);
                    if (radius < 0 || radius > 64) return new Result(action, false, "半径范围 0~64");
                    run(player, "mapsyncer radius " + radius);
                    return new Result(action, true, "同步半径已设为 " + radius);
                }
                case "reload_config" -> {
                    run(player, "mapsyncer reloadconfig");
                    return new Result(action, true, "配置已重载");
                }
                case "selftest" -> {
                    run(player, "mapsyncer selftest");
                    return new Result(action, true, "自检已执行，结果见聊天");
                }
                case "cancel" -> {
                    ConversionOrchestrator.requestCancel();
                    return new Result(action, true, "已请求取消当前生成（在下一个区域/维度边界生效）");
                }
                case "status" -> { return new Result(action, true, statusText()); }
                case "cache_stats" -> { return new Result(action, true, statsText()); }
                default -> { return new Result(action, false, "未知动作: " + action); }
            }
        } catch (NumberFormatException e) {
            return new Result(action, false, "半径必须是整数");
        } catch (Throwable t) {
            return new Result(action, false, "处理失败: " + t);
        }
    }

    private static void run(ServerPlayer player, String command) {
        CommandSourceStack source = player.createCommandSourceStack();
        player.level().getServer().getCommands().performPrefixedCommand(source, command);
    }

    private static String statusText() {
        try {
            Path root = ServerMapCache.snapshot().root().toAbsolutePath().normalize();
            long zips = 0;
            if (Files.isDirectory(root)) {
                try (Stream<Path> walk = Files.walk(root)) {
                    zips = walk.filter(p -> p.getFileName().toString().endsWith(".zip")).count();
                }
            }
            int radius = 8;
            try { radius = ModConfig.SERVER.syncRadiusRegions.get(); } catch (Throwable ignored) {}
            return "缓存目录: " + root + "，zip: " + zips + "，半径=" + radius;
        } catch (Throwable t) {
            return "状态读取失败: " + t;
        }
    }

    private static String statsText() {
        try {
            Path root = ServerMapCache.snapshot().root().toAbsolutePath().normalize();
            if (!Files.isDirectory(root)) return "缓存目录不存在: " + root;
            long files = 0, bytes = 0;
            try (Stream<Path> walk = Files.walk(root)) {
                for (Path p : (Iterable<Path>) walk::iterator) {
                    if (Files.isRegularFile(p)) { files++; bytes += Files.size(p); }
                }
            }
            return "缓存统计: " + files + " 个文件，" + (bytes / 1024) + " KB";
        } catch (Throwable t) {
            return "统计失败: " + t;
        }
    }
}
