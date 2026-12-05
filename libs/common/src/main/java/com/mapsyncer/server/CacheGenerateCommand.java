package com.mapsyncer.server;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mapsyncer.server.ConversionOrchestrator.DimensionCacheStats;
import com.mapsyncer.server.ConversionOrchestrator.SingleRegionResult;
import com.mapsyncer.util.ChatUtils;
import com.mapsyncer.util.CommandPermissionHelper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 缓存生成命令 - 注册和处理/mapsyncer命令
 *
 * 提供以下命令：
 * - /mapsyncer help - 显示帮助信息
 * - /mapsyncer generate - 生成所有维度的地图缓存
 * - /mapsyncer generate <dimension> - 生成指定维度的地图缓存
 * - /mapsyncer generate <dimension> --force - 强制重新生成指定维度
 * - /mapsyncer generate <dimension> <x> <z> - 生成指定区域的地图缓存
 * - /mapsyncer status - 显示当前生成状态
 * - /{prefix} incremental - 查看当前增量更新模式
 * - /{prefix} incremental off/tick/scheduled - 配置增量更新模式
 *
 * 维度参数使用原版 {@link DimensionArgument}，支持 namespace:path 且可安全序列化。
 *
 * 需要管理员权限（permission level 4）才能执行。
 * 命令前缀由各 Loader 传入：Fabric 为 {@code mapsyncerserver}，Forge/NeoForge 为 {@code mapsyncer}。
 */
public class CacheGenerateCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, String prefix) {
        dispatcher.register(Commands.literal(prefix)
                .requires(CommandPermissionHelper.admin())
                .executes(ctx -> showHelp(ctx, prefix))
                .then(Commands.literal("generate")
                        .executes(CacheGenerateCommand::generateAll)
                        .then(Commands.literal("all")
                                .executes(CacheGenerateCommand::generateAll))
                        .then(Commands.argument("dimension", DimensionArgument.dimension())
                                .executes(CacheGenerateCommand::generateDimension)
                                .then(Commands.literal("--force")
                                        .executes(CacheGenerateCommand::generateDimensionForce))
                                .then(Commands.argument("x", IntegerArgumentType.integer())
                                        .then(Commands.argument("z", IntegerArgumentType.integer())
                                                .executes(CacheGenerateCommand::generateSingleRegion)))))
                .then(Commands.literal("radius")
                        .executes(CacheGenerateCommand::showRadius)
                        .then(Commands.argument("regions", IntegerArgumentType.integer(0))
                                .executes(CacheGenerateCommand::setRadius)))
                .then(Commands.literal("status")
                        .executes(CacheGenerateCommand::showStatus))
                .then(Commands.literal("incremental")
                        .executes(CacheGenerateCommand::showIncrementalMode)
                        .then(Commands.literal("off")
                                .executes(CacheGenerateCommand::setIncrementalOff))
                        .then(Commands.literal("tick")
                                .executes(CacheGenerateCommand::setIncrementalTick)
                                .then(Commands.argument("interval", IntegerArgumentType.integer(2400, 72000))
                                        .executes(CacheGenerateCommand::setIncrementalTickInterval)))
                        .then(Commands.literal("scheduled")
                                .executes(CacheGenerateCommand::setIncrementalScheduled)
                                .then(Commands.argument("hour", IntegerArgumentType.integer(0, 23))
                                        .executes(CacheGenerateCommand::setScheduledTimeDefaultMinute)
                                        .then(Commands.argument("minute", IntegerArgumentType.integer(0, 59))
                                                .executes(CacheGenerateCommand::setScheduledTime)))))
                .then(Commands.literal("reloadconfig")
                        .executes(CacheGenerateCommand::reloadConfig))
                .then(Commands.literal("selftest")
                        .executes(CacheGenerateCommand::runSelfTest))
                .then(Commands.literal("help")
                        .executes(ctx -> showHelp(ctx, prefix))));
    }


    /** 路径/缓存自检（与 Paper 插件的 selftest 对齐） */
    private static int runSelfTest(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        java.util.List<String> lines = new java.util.ArrayList<>();
        try {
            java.nio.file.Path root = com.mapsyncer.server.ServerMapCache.snapshot().root()
                    .toAbsolutePath().normalize();
            lines.add("cache root = " + root);
            long zips = 0;
            if (java.nio.file.Files.isDirectory(root)) {
                try (java.util.stream.Stream<java.nio.file.Path> walk = java.nio.file.Files.walk(root)) {
                    zips = walk.filter(p -> p.getFileName().toString().endsWith(".zip")).count();
                }
            }
            lines.add("zip count = " + zips);
            lines.add("platform = " + com.mapsyncer.platform.PlatformManager.getPlatform().getPlatformName());
            lines.add("dimensions = " + com.mapsyncer.util.DimensionPathMapping.getInstance()
                    .getDetectedMappingsForConfig().keySet());
            // relativize 自检：绝对/相对混用会抛异常，这里确认缓存路径可相对化
            try {
                java.nio.file.Path rel = java.nio.file.Paths.get(".").toAbsolutePath().normalize().relativize(root);
                lines.add("relativize ok = " + rel);
            } catch (Throwable t) {
                lines.add("relativize FAILED = " + t);
            }
        } catch (Throwable t) {
            lines.add("selftest error: " + t);
        }
        for (String line : lines) {
            source.sendSuccess(() -> net.minecraft.network.chat.Component.literal(line), false);
        }
        return 1;
    }

    private static int showRadius(CommandContext<CommandSourceStack> ctx) {
        int radius = com.mapsyncer.platform.PlatformManager.getPlatform().getSyncRadiusRegions();
        ctx.getSource().sendSuccess(() -> ChatUtils.message("mapsyncer.command.radius_status", radius), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int setRadius(CommandContext<CommandSourceStack> ctx) {
        var platform = com.mapsyncer.platform.PlatformManager.getPlatform();
        platform.setSyncRadiusRegions(IntegerArgumentType.getInteger(ctx, "regions"));
        platform.saveConfig();
        return showRadius(ctx);
    }

    private static int showHelp(CommandContext<CommandSourceStack> ctx, String prefix) {
        CacheCommandHandler.showHelp(
                component -> ctx.getSource().sendSuccess(() -> component, false), prefix);
        return Command.SINGLE_SUCCESS;
    }

    private static int showIncrementalMode(CommandContext<CommandSourceStack> ctx) {
        CacheCommandHandler.showIncrementalMode(ctx.getSource().getServer(),
                component -> ctx.getSource().sendSuccess(() -> component, false));
        return Command.SINGLE_SUCCESS;
    }

    private static int reloadConfig(CommandContext<CommandSourceStack> ctx) {
        if (CacheCommandHandler.reloadConfig(ctx.getSource().getServer())) {
            ctx.getSource().sendSuccess(
                    () -> ChatUtils.success("mapsyncer.command.config_reloaded"), false);
        } else {
            ctx.getSource().sendFailure(
                    ChatUtils.error("mapsyncer.command.config_reload_failed"));
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int generateAll(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        if (!CacheCommandHandler.generateAll(server, () -> {
            String dimList = String.join(", ", CacheCommandHandler.getCompletedDimensions());
            ctx.getSource().sendSuccess(() -> ChatUtils.success("mapsyncer.generate.full_complete",
                    CacheCommandHandler.getProcessedCount(),
                    CacheCommandHandler.getTotalCount(),
                    CacheCommandHandler.getCompletedDimensions().size(),
                    dimList), false);
        })) {
            ctx.getSource().sendFailure(ChatUtils.error("mapsyncer.command.conversion_busy"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> ChatUtils.message("mapsyncer.generate.start_full"), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int generateDimension(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerLevel level = DimensionArgument.getDimension(ctx, "dimension");
        ResourceKey<Level> dimension = level.dimension();
        String dimensionId = CacheCommandHandler.getDimensionId(dimension);
        String friendlyName = CacheCommandHandler.getFriendlyDimensionName(dimension);

        if (!CacheCommandHandler.generateDimension(ctx.getSource().getServer(), dimensionId, () -> {
            ctx.getSource().sendSuccess(() -> ChatUtils.success("mapsyncer.generate.dim_complete",
                    CacheCommandHandler.getProcessedCount(),
                    CacheCommandHandler.getTotalCount(),
                    CacheCommandHandler.getUpdatedCount()), false);
        })) {
            ctx.getSource().sendFailure(ChatUtils.error("mapsyncer.command.conversion_busy"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> ChatUtils.message("mapsyncer.generate.start_dim", friendlyName), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int generateDimensionForce(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerLevel level = DimensionArgument.getDimension(ctx, "dimension");
        ResourceKey<Level> dimension = level.dimension();
        String dimensionId = CacheCommandHandler.getDimensionId(dimension);
        String friendlyName = CacheCommandHandler.getFriendlyDimensionName(dimension);

        if (!CacheCommandHandler.generateDimensionForce(ctx.getSource().getServer(), dimensionId, () -> {
            ctx.getSource().sendSuccess(() -> ChatUtils.success("mapsyncer.generate.force_complete",
                    CacheCommandHandler.getProcessedCount(),
                    CacheCommandHandler.getTotalCount(),
                    CacheCommandHandler.getUpdatedCount()), false);
        }, () -> ctx.getSource().sendFailure(ChatUtils.error("mapsyncer.generate.force_failed", friendlyName)))) {
            ctx.getSource().sendFailure(ChatUtils.error("mapsyncer.command.conversion_busy"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> ChatUtils.message("mapsyncer.generate.start_force", friendlyName), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int generateSingleRegion(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerLevel level = DimensionArgument.getDimension(ctx, "dimension");
        int x = IntegerArgumentType.getInteger(ctx, "x");
        int z = IntegerArgumentType.getInteger(ctx, "z");
        ResourceKey<Level> dimension = level.dimension();
        MinecraftServer server = ctx.getSource().getServer();

        if (!CacheCommandHandler.checkRegionExists(server, dimension, x, z)) {
            String friendlyName = CacheCommandHandler.getFriendlyDimensionName(dimension);
            ctx.getSource().sendFailure(ChatUtils.error("mapsyncer.command.region_not_found", x, z, friendlyName));
            return 0;
        }

        String friendlyName = CacheCommandHandler.getFriendlyDimensionName(dimension);

        if (!CacheCommandHandler.generateSingleRegion(server, dimension, x, z, result -> {
            if (result == SingleRegionResult.SUCCESS) {
                ctx.getSource().sendSuccess(() -> ChatUtils.success("mapsyncer.command.region_converted"), false);
            } else if (result == SingleRegionResult.CONVERSION_FAILED) {
                ctx.getSource().sendFailure(ChatUtils.error("mapsyncer.command.region_conversion_failed", x, z));
            }
        })) {
            ctx.getSource().sendFailure(ChatUtils.error("mapsyncer.command.conversion_busy"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> ChatUtils.message("mapsyncer.command.generating_region", x, z, friendlyName), false);

        return Command.SINGLE_SUCCESS;
    }

    private static int showStatus(CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSuccess(CacheCommandHandler::generationStatusMessage, false);
        ctx.getSource().sendSuccess(() -> CacheCommandHandler.incrementalStatusMessage(ctx.getSource().getServer()), false);
        showRadius(ctx);

        List<DimensionCacheStats> cacheStats = CacheCommandHandler.getCacheStats();
        if (!cacheStats.isEmpty()) {
            int totalDims = cacheStats.size();
            int totalRegions = cacheStats.stream().mapToInt(DimensionCacheStats::regionCount).sum();
            long totalSize = cacheStats.stream().mapToLong(DimensionCacheStats::sizeBytes).sum();

            StringBuilder dims = new StringBuilder();
            for (DimensionCacheStats stat : cacheStats) {
                if (dims.length() > 0) dims.append("\n");
                dims.append(String.format("  %s: %d regions, %.2f MB",
                        stat.dimension(), stat.regionCount(), stat.sizeMB()));
            }

            ctx.getSource().sendSuccess(() -> ChatUtils.message("mapsyncer.status.cache_detail",
                    totalDims, totalRegions, String.format("%.2f", totalSize / (1024.0 * 1024.0)),
                    dims.toString()), false);
        }

        return Command.SINGLE_SUCCESS;
    }

    private static int setIncrementalOff(CommandContext<CommandSourceStack> ctx) {
        CacheCommandHandler.disableIncremental();
        ctx.getSource().sendSuccess(() -> ChatUtils.success("mapsyncer.command.incremental_disabled"), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int setIncrementalTick(CommandContext<CommandSourceStack> ctx) {
        CacheCommandHandler.setIncrementalTick(ctx.getSource().getServer());
        int interval = CacheCommandHandler.getIncrementalUpdateIntervalTicks();
        ctx.getSource().sendSuccess(() -> ChatUtils.success("mapsyncer.command.incremental_tick_set", interval, interval / 20.0f), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int setIncrementalTickInterval(CommandContext<CommandSourceStack> ctx) {
        int interval = IntegerArgumentType.getInteger(ctx, "interval");
        CacheCommandHandler.setIncrementalTick(ctx.getSource().getServer(), interval);
        ctx.getSource().sendSuccess(() -> ChatUtils.success("mapsyncer.command.incremental_tick_interval", interval, interval / 20.0f), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int setIncrementalScheduled(CommandContext<CommandSourceStack> ctx) {
        CacheCommandHandler.setIncrementalScheduled(ctx.getSource().getServer());
        int hour = CacheCommandHandler.getScheduledUpdateHour();
        int minute = CacheCommandHandler.getScheduledUpdateMinute();
        ctx.getSource().sendSuccess(() -> ChatUtils.success("mapsyncer.command.incremental_scheduled_set", hour, minute), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int setScheduledTimeDefaultMinute(CommandContext<CommandSourceStack> ctx) {
        int hour = IntegerArgumentType.getInteger(ctx, "hour");
        CacheCommandHandler.setScheduledTime(ctx.getSource().getServer(), hour);
        int minute = CacheCommandHandler.getScheduledUpdateMinute();
        ctx.getSource().sendSuccess(() -> ChatUtils.success("mapsyncer.command.incremental_scheduled_set", hour, minute), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int setScheduledTime(CommandContext<CommandSourceStack> ctx) {
        int hour = IntegerArgumentType.getInteger(ctx, "hour");
        int minute = IntegerArgumentType.getInteger(ctx, "minute");
        CacheCommandHandler.setScheduledTime(ctx.getSource().getServer(), hour, minute);
        ctx.getSource().sendSuccess(() -> ChatUtils.success("mapsyncer.command.incremental_scheduled_set", hour, minute), false);
        return Command.SINGLE_SUCCESS;
    }
}
