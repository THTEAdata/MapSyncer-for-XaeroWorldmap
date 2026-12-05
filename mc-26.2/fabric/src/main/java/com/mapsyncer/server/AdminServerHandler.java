package com.mapsyncer.server;

import com.mapsyncer.network.FabricPayloadAdapters;
import com.mapsyncer.network.payload.AdminActionPayload;
import com.mapsyncer.network.payload.AdminResultPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import com.mapsyncer.config.ModConfig;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/**
 * 服务端管理动作处理（Fabric 26.x）。
 *
 * <p>客户端只负责请求，权限与执行全部在服务端校验；非 OP(4) 一律拒绝。</p>
 */
public final class AdminServerHandler {

    private AdminServerHandler() {}

    public static void handle(ServerPlayer player, AdminActionPayload action) {
        MinecraftServer server = player.level().getServer();
        if (server == null) return;

        if (!player.permissions().hasPermission(new net.minecraft.server.permissions.Permission.HasCommandLevel(
                net.minecraft.server.permissions.PermissionLevel.OWNERS))) {
            send(player, action.action(), false, "需要 OP 权限（等级 4）");
            return;
        }

        String arg = action.arg() == null ? "" : action.arg().trim();

        switch (action.action()) {
            case AdminActionPayload.GENERATE_ALL -> {
                run(player, "mapsyncerserver generate all");
                send(player, action.action(), true, "已开始生成全部维度");
            }
            case AdminActionPayload.FORCE_CURRENT -> {
                String dim = player.level().dimension().identifier().toString();
                run(player, "mapsyncerserver generate " + dim + " --force");
                send(player, action.action(), true, "已开始强制重生成 " + dim);
            }
            case AdminActionPayload.SET_RADIUS -> {
                int radius;
                try {
                    radius = Integer.parseInt(arg);
                } catch (NumberFormatException e) {
                    send(player, action.action(), false, "半径必须是整数");
                    return;
                }
                if (radius < 0 || radius > 64) {
                    send(player, action.action(), false, "半径范围 0~64");
                    return;
                }
                run(player, "mapsyncerserver radius " + radius);
                send(player, action.action(), true, "同步半径已设为 " + radius);
            }
            case AdminActionPayload.RELOAD_CONFIG -> {
                run(player, "mapsyncerserver reloadconfig");
                send(player, action.action(), true, "配置已重载");
            }
            case AdminActionPayload.SELFTEST -> {
                run(player, "mapsyncerserver selftest");
                send(player, action.action(), true, "自检已执行，结果见聊天");
            }
            case AdminActionPayload.CANCEL -> {
                ConversionOrchestrator.requestCancel();
                send(player, action.action(), true, "已请求取消当前生成（在下一个区域/维度边界生效）");
            }
            case AdminActionPayload.STATUS -> send(player, action.action(), true, statusText());
            case AdminActionPayload.CACHE_STATS -> send(player, action.action(), true, statsText());
            default -> send(player, action.action(), false, "未知动作: " + action.action());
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
            try {
                radius = ModConfig.SERVER().getSyncRadiusRegions();
            } catch (Throwable ignored) {}
            return "缓存目录: " + root + "，zip: " + zips + "，半径=" + radius;
        } catch (Throwable t) {
            return "状态读取失败: " + t;
        }
    }

    private static String statsText() {
        try {
            Path root = ServerMapCache.snapshot().root().toAbsolutePath().normalize();
            if (!Files.isDirectory(root)) return "缓存目录不存在: " + root;
            long files = 0;
            long bytes = 0;
            try (Stream<Path> walk = Files.walk(root)) {
                for (Path p : (Iterable<Path>) walk::iterator) {
                    if (Files.isRegularFile(p)) {
                        files++;
                        bytes += Files.size(p);
                    }
                }
            }
            return "缓存统计: " + files + " 个文件，" + (bytes / 1024) + " KB";
        } catch (Throwable t) {
            return "统计失败: " + t;
        }
    }

    private static void send(ServerPlayer player, String action, boolean ok, String message) {
        // 聊天兜底：即使客户端回执包因版本/通道问题收不到，玩家也能看到结果
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal("[MapSyncer] " + message));
        try {
            ServerPlayNetworking.send(player,
                    new FabricPayloadAdapters.AdminResultWrapper(new AdminResultPayload(action, ok, message)));
        } catch (Throwable t) {
            // 通道未注册/客户端版本旧时忽略，聊天已给出结果
        }
    }
}
