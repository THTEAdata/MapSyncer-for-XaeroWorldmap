package com.mapsyncer.paper;

import com.mapsyncer.config.ModConfig;
import com.mapsyncer.network.NetworkManager;
import com.mapsyncer.network.impl.PaperNetworkHandler;
import com.mapsyncer.platform.PlatformManager;
import com.mapsyncer.platform.impl.PaperPlatform;
import com.mapsyncer.server.ConversionOrchestrator;
import com.mapsyncer.server.PlayerJoinHandlerLogic;
import com.mapsyncer.server.ServerMapCache;
import com.mapsyncer.server.ServerSyncHandlerLogic;
import com.mapsyncer.platform.UpdateMode;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import com.mapsyncer.server.DimensionRegistry;
import com.mapsyncer.server.ServerLifecycleBridge;
import com.mapsyncer.util.DimensionPathMapping;
import net.minecraft.server.MinecraftServer;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

/**
 * MapSyncer Paper 插件（26.3）—— 服务端读 region 文件生成 Xaero 地图缓存。
 */
public final class MapSyncerPaperPlugin extends JavaPlugin implements Listener, PluginMessageListener, org.bukkit.command.TabCompleter {

    private PaperPlatform platform;
    private PaperNetworkHandler networkHandler;
    private MinecraftServer mcServer;
    private boolean platformReady = false;

    @Override
    public void onEnable() {
        migrateLegacyConfig();
        try {
            saveDefaultConfig();
        } catch (Throwable t) {
            getLogger().warning("config.yml missing in jar, using built-in defaults: " + t.getMessage());
        }

        ModConfig.getServerConfig(getDataFolder().toPath());
        platform = new PaperPlatform();
        PlatformManager.initialize(platform);
        DimensionPathMapping.getInstance().initialize(26);

        networkHandler = new PaperNetworkHandler(this);
        NetworkManager.initialize(networkHandler);

        getServer().getMessenger().registerIncomingPluginChannel(this, "mapsyncer:sync_request", this);
        getServer().getMessenger().registerOutgoingPluginChannel(this, "mapsyncer:sync_response");
        getServer().getMessenger().registerOutgoingPluginChannel(this, "mapsyncer:sync_progress");
        getServer().getMessenger().registerOutgoingPluginChannel(this, "mapsyncer:server_installed");
        getServer().getPluginManager().registerEvents(this, this);

        mcServer = ((CraftServer) Bukkit.getServer()).getServer();
        platform.setServer(mcServer);
        DimensionRegistry.registerAllDimensions(mcServer);
        platformReady = true;

        // 注册上游的 sync_request 处理器（服务端同步协议）
        ServerSyncHandlerLogic.registerHandlers();
        ServerSyncHandlerLogic.WORLD_ID_OVERRIDE = getConfig().getInt("world-id", 0);
        if (ServerSyncHandlerLogic.WORLD_ID_OVERRIDE > 0) {
            getLogger().info("worldId override = " + ServerSyncHandlerLogic.WORLD_ID_OVERRIDE);
        }
        applyUpdateModeFromConfig();

        // 每 100 tick 跑一次清理/增量检查
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            try {
                PlayerJoinHandlerLogic.onServerTick(mcServer);
            } catch (Throwable t) {
                getLogger().warning("tick handler failed: " + t);
            }
        }, 100L, 100L);

        getLogger().info("MapSyncer Paper enabled, cache dir = " + ServerMapCache.snapshot().root());
    }

    @Override
    public void onDisable() {
        if (!platformReady) return;
        try {
            ServerLifecycleBridge.onServerStopped();
        } catch (Throwable t) {
            getLogger().warning("cleanup failed: " + t);
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (!platformReady) return;
        try {
            org.bukkit.craftbukkit.entity.CraftPlayer cp =
                    (org.bukkit.craftbukkit.entity.CraftPlayer) event.getPlayer();
            PlayerJoinHandlerLogic.onPlayerJoin(cp.getHandle(), mcServer);
            getLogger().info("join handler done for " + event.getPlayer().getName());
        } catch (Throwable t) {
            getLogger().warning("join handler failed for " + event.getPlayer().getName() + ": " + t);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (!platformReady) return;
        try {
            PlayerJoinHandlerLogic.onPlayerLeave(event.getPlayer().getUniqueId());
        } catch (Throwable t) {
            getLogger().warning("quit handler failed: " + t);
        }
    }

    /** 0.1.x 的 config.yml 结构完全不同，备份后重写，避免读到 update-mode: 0 这类旧值 */
    private void migrateLegacyConfig() {
        try {
            java.io.File cfg = new java.io.File(getDataFolder(), "config.yml");
            if (!cfg.isFile()) return;
            String text = new String(java.nio.file.Files.readAllBytes(cfg.toPath()),
                    java.nio.charset.StandardCharsets.UTF_8);
            if (text.contains("server-version") || text.contains("auto-sync-interval-minutes")) {
                java.io.File backup = new java.io.File(getDataFolder(), "config.legacy.yml");
                java.nio.file.Files.move(cfg.toPath(), backup.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                getLogger().info("legacy config.yml backed up to config.legacy.yml, writing new defaults");
            }
        } catch (Throwable t) {
            getLogger().warning("config migration failed: " + t);
        }
    }

    /** config.yml 同步到上游 ModConfig（兼容数字写法） */
    private void applyUpdateModeFromConfig() {
        try {
            String rawMode = String.valueOf(getConfig().get("update-mode", "tick")).trim();
            int ticks = getConfig().getInt("incremental-update-interval-ticks", 6000);
            UpdateMode parsed = switch (rawMode.toLowerCase()) {
                case "0", "disabled", "off", "none" -> UpdateMode.DISABLED;
                case "2", "scheduled", "daily" -> UpdateMode.SCHEDULED;
                case "1", "tick", "on" -> UpdateMode.TICK;
                default -> UpdateMode.TICK;
            };
            if (ticks <= 0) ticks = 6000;   // 旧配置里是 0，按默认 5 分钟

            ModConfig.SERVER().setIncrementalUpdateMode(parsed);
            ModConfig.SERVER().setIncrementalUpdateIntervalTicks(ticks);

            int radius = getConfig().getInt("sync-radius-regions", 0);
            if (radius > 0) ModConfig.SERVER().setSyncRadiusRegions(radius);
            int packet = getConfig().getInt("max-sync-packet-size", 28000);
            if (packet > 0) ModConfig.SERVER().setMaxSyncPacketSize(packet);
            int concurrent = getConfig().getInt("max-concurrent-regions", 4);
            if (concurrent > 0) ModConfig.SERVER().setMaxConcurrentRegions(concurrent);
            int kbps = getConfig().getInt("sync-speed-limit-kbps", 0);
            ModConfig.SERVER().setSyncSpeedLimitKBps(kbps);
            ModConfig.SERVER().setEnableDebugLogging(getConfig().getBoolean("debug-logging", false));
            ModConfig.SERVER().save();

            getLogger().info("applied config: update-mode=" + parsed
                    + ", intervalTicks=" + ticks
                    + ", radius=" + ModConfig.SERVER().getSyncRadiusRegions()
                    + ", packet=" + ModConfig.SERVER().getMaxSyncPacketSize()
                    + ", concurrent=" + ModConfig.SERVER().getMaxConcurrentRegions());
        } catch (Throwable t) {
            getLogger().warning("applyUpdateMode failed: " + t);
        }
    }

    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        if (!platformReady) return;
        mcServer = ((CraftServer) Bukkit.getServer()).getServer();
        platform.setServer(mcServer);
        DimensionRegistry.registerAllDimensions(mcServer);
        getLogger().info("Server loaded, world container = " + Bukkit.getWorldContainer());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.isOp() && !sender.hasPermission("mapsyncer.admin")) {
            sender.sendMessage("\u00a7c需要 OP 或 mapsyncer.admin 权限。");
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("selftest")) {
            runSelfTest(sender);
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("status")) {
            sender.sendMessage("\u00a77cache root: " + ServerMapCache.snapshot().root());
            sender.sendMessage("\u00a77update-mode: " + ModConfig.SERVER().getIncrementalUpdateMode()
                    + ", intervalTicks=" + ModConfig.SERVER().getIncrementalUpdateIntervalTicks()
                    + ", radius=" + ModConfig.SERVER().getSyncRadiusRegions());
            sender.sendMessage("\u00a77world-id: " + ServerSyncHandlerLogic.WORLD_ID_OVERRIDE
                    + ", 在线玩家: " + Bukkit.getOnlinePlayers().size());
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("syncnow")) {
            notifyOnlinePlayers();
            sender.sendMessage("\u00a7a已向在线玩家推送 MapSyncer 通知，客户端会立即请求同步");
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            applyUpdateModeFromConfig();
            sender.sendMessage("\u00a7a配置已重新加载");
            return true;
        }
        if (args.length == 0 || !args[0].equalsIgnoreCase("generate")) {
            sender.sendMessage("\u00a7e用法: /" + label + " generate [维度|all]   |   /" + label + " selftest");
            sender.sendMessage("\u00a77可用维度: " + String.join(", ", availableDimensions()));
            return true;
        }

        String target = args.length > 1 ? args[1] : "all";
        boolean doAll = target.equalsIgnoreCase("all") || target.equals("*");
        java.util.List<String> dims = availableDimensions();

        if (!doAll && !dims.contains(target)) {
            sender.sendMessage("\u00a7c未知维度: " + target);
            sender.sendMessage("\u00a77可用维度: " + String.join(", ", dims) + "，或用 all 生成全部");
            return true;
        }

        sender.sendMessage("\u00a7a开始生成地图缓存" + (doAll ? "（全部维度）" : "：") + (doAll ? "" : target) + " …");
        final String dim = doAll ? null : target;
        Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
            boolean ok;
            try {
                ok = dim == null
                        ? ConversionOrchestrator.generateAll(mcServer)
                        : ConversionOrchestrator.generateDimension(mcServer, dim);
            } catch (Throwable t) {
                getLogger().severe("generate failed: " + t);
                t.printStackTrace();
                Bukkit.getScheduler().runTask(this, () -> sender.sendMessage("\u00a7c生成失败: " + t));
                return;
            }
            final int processed = ConversionOrchestrator.getProcessedCount();
            final int updated = ConversionOrchestrator.getUpdatedCount();
            final int skipped = ConversionOrchestrator.getSkippedCount();
            Bukkit.getScheduler().runTask(this, () -> notifyOnlinePlayers());
            Bukkit.getScheduler().runTask(this, () ->
                    sender.sendMessage("\u00a7a生成结束 ok=" + ok
                            + " processed=" + processed
                            + " updated=" + updated
                            + " skipped=" + skipped
                            + " status=" + ConversionOrchestrator.getStatus()));
            getLogger().info("generate done: ok=" + ok + " processed=" + processed + " updated=" + updated);
        });
        return true;
    }

    /**
     * 不依赖客户端，自检缓存目录/路径解析/分片数量。
     * 专门用来验证 sync 阶段的路径处理（relativize 混用绝对/相对会抛异常）。
     */
    private void runSelfTest(CommandSender sender) {
        Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
            StringBuilder sb = new StringBuilder();
            try {
                java.nio.file.Path root = ServerMapCache.snapshot().root().toAbsolutePath().normalize();
                sb.append("cache root = ").append(root).append("\n");
                if (!java.nio.file.Files.isDirectory(root)) {
                    sb.append("cache dir missing");
                } else {
                    int totalZips = 0;
                    long totalBytes = 0;
                    try (java.util.stream.Stream<java.nio.file.Path> dims = java.nio.file.Files.list(root)) {
                        for (java.nio.file.Path dimDir : dims.filter(java.nio.file.Files::isDirectory).toList()) {
                            String xaeroDim = dimDir.getFileName().toString();
                            int count = 0;
                            long bytes = 0;
                            try (java.util.stream.Stream<java.nio.file.Path> files = java.nio.file.Files.walk(dimDir)) {
                                for (java.nio.file.Path zip : files.filter(f -> f.getFileName().toString().endsWith(".zip")).toList()) {
                                    // 关键：复刻 sync 阶段的路径解析
                                    String relative = root.relativize(zip.toAbsolutePath().normalize())
                                            .toString().replace('\\', '/');
                                    long size = java.nio.file.Files.size(zip);
                                    count++;
                                    bytes += size;
                                    int parts = Math.max(1, (int) ((size + 27999) / 28000));
                                    if (count <= 3) {
                                        sb.append("  ").append(xaeroDim).append(" ← ").append(relative)
                                          .append(" (").append(size).append("B, ").append(parts).append(" parts)\n");
                                    }
                                }
                            }
                            totalZips += count;
                            totalBytes += bytes;
                            sb.append(xaeroDim).append(": ").append(count).append(" zips, ").append(bytes).append("B\n");
                        }
                    }
                    sb.append("total ").append(totalZips).append(" zips, ").append(totalBytes).append("B");
                }
            } catch (Throwable t) {
                sb.append("SELFTEST FAILED: ").append(t);
                getLogger().log(java.util.logging.Level.WARNING, "selftest failed", t);
            }
            String out = sb.toString();
            getLogger().info("selftest:\n" + out);
            Bukkit.getScheduler().runTask(this, () -> {
                for (String line : out.split("\n")) sender.sendMessage("\u00a77" + line);
            });
        });
    }

    /** 生成完/手动触发后，通知在线玩家：客户端收到 server_installed 才会请求同步 */
    private void notifyOnlinePlayers() {
        try {
            long lastGen = com.mapsyncer.server.GenerationCache
                    .getInstance(ServerMapCache.snapshot().root()).getLastGenerationTime();
            com.mapsyncer.platform.UpdateMode mode = ModConfig.SERVER().getIncrementalUpdateMode();
            int ticks = ModConfig.SERVER().getIncrementalUpdateIntervalTicks();
            int interval = com.mapsyncer.server.AutoSyncConfig.computeInterval(mode, ticks);
            com.mapsyncer.network.payload.ServerInstalledPayload payload =
                    new com.mapsyncer.network.payload.ServerInstalledPayload(
                            com.mapsyncer.MapSyncer.VERSION, lastGen, interval, mode, ticks,
                            ModConfig.SERVER().getServerName());
            int sent = 0;
            for (org.bukkit.entity.Player p : Bukkit.getOnlinePlayers()) {
                if (!p.getListeningPluginChannels().contains("mapsyncer:server_installed")) continue;
                networkHandler.sendToPlayer(((org.bukkit.craftbukkit.entity.CraftPlayer) p).getHandle(), payload);
                sent++;
            }
            getLogger().info("notified " + sent + "/" + Bukkit.getOnlinePlayers().size()
                    + " players (lastGen=" + lastGen + ", interval=" + interval + "min)");
        } catch (Throwable t) {
            getLogger().log(java.util.logging.Level.WARNING, "notifyOnlinePlayers failed", t);
        }
    }

    /** 当前服务器已加载的维度 ID，如 minecraft:overworld */
    private java.util.List<String> availableDimensions() {
        java.util.List<String> list = new java.util.ArrayList<>();
        try {
            for (net.minecraft.server.level.ServerLevel level : mcServer.getAllLevels()) {
                list.add(level.dimension().identifier().toString());
            }
        } catch (Throwable t) {
            getLogger().warning("enumerate dimensions failed: " + t);
        }
        if (list.isEmpty()) list.add("minecraft:overworld");
        return list;
    }

    @Override
    public java.util.List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return java.util.List.of("generate").stream()
                    .filter(x -> x.startsWith(args[0].toLowerCase()))
                    .collect(java.util.stream.Collectors.toList());
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("generate")) {
            java.util.List<String> opts = new java.util.ArrayList<>(availableDimensions());
            opts.add("all");
            return opts.stream()
                    .filter(x -> x.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(java.util.stream.Collectors.toList());
        }
        return java.util.Collections.emptyList();
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        networkHandler.onPluginMessage(player, channel, message);
    }
}
