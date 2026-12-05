# mc-26.1:paper — Paper 服务端

MapSyncer 的 Paper 26.1.2 服务端实现。与 `fabric` / `neoforge` 并列，是第三种服务端选择：
服务端直接读 `r.*.mca` 生成 Xaero 缓存，再通过插件消息同步给装了 MapSyncer 客户端模组的玩家。

## 为什么能直接用 `net.minecraft.*`

Paper 插件可以链接服务端自带的 `net.minecraft.*`（Paper 运行时使用 Mojang 映射），
不需要 paperweight 重映射。因此这里把上游 `libs/core`、`libs/platform-api`、`libs/common`、
`libs/mc-26` 的服务端代码原样编译进插件，只额外实现 Paper 平台层：

- `com.mapsyncer.paper.MapSyncerPaperPlugin` — 插件入口、命令、事件
- `com.mapsyncer.platform.impl.PaperPlatform` — `Platform` 实现
- `com.mapsyncer.network.impl.PaperNetworkHandler` — 插件消息 + 上游 wire 编解码

## 构建

```bash
# 1. 用 Paper 专用 settings（只包含本模块，避免去拉 NeoForge/Fabric 依赖）
cp scripts/fastbuild/settings-paper.gradle settings.gradle
gradle :mc-26.1:paper:build
mv settings.bak... # 构建完把原 settings 换回来
```

`fetchPaperServer` 任务会自动：

1. 从 fill.papermc.io 下载 `paper-26.3-273.jar`
2. 以 `-Dpaperclip.patchonly=true` 解包（不启动服务器），得到 `versions/26.3/paper-26.3.jar`
3. 该 jar 与 `libraries/` 一起作为 `compileOnly` 依赖（提供 `net.minecraft.*`、netty、authlib 等）

产物：`mc-26.3/paper/build/libs/mapsyncer-<version>-paper-26.3.jar`

要求 JDK 25（Paper 26.1.2 的字节码是 major 69）。

## 安装与命令

丢进 Paper 的 `plugins/`，重启后：

```
/mapsyncerpaper generate all                 生成全部维度缓存
/mapsyncerpaper generate minecraft:overworld 指定维度
/mapsyncerpaper selftest                     路径/分片自检（不需要客户端）
/mapsyncerpaper status                       缓存目录、同步策略、world-id
/mapsyncerpaper syncnow                      通知在线玩家立即同步
/mapsyncerpaper reload                       重载 config.yml
```

产物目录：服务器根目录 `server_map_cache/`（`null` / `DIM-1` / `DIM1`，洞穴层在 `caves/<layer>/`）。

## 与上游其他平台的差异

- 未包含客户端代码（`com.mapsyncer.client`、`BlockColorMapper`、`ClientMessageHelper`）
- 取色改用原版 `MapColor`（服务端没有客户端贴图）
- `PlaceholderBlockGetter` 补齐 Paper 的 `getFluidIfLoaded` / `getBlockStateIfLoaded`
- `ServerLifecycleBridge` 去掉客户端清理项
- 修复上游在相对工作目录下的 `relativize` 路径类型异常
- 插件消息统一回主线程发送（Bukkit 非线程安全）
- 新增 `world-id` 配置兜底（专用服务器没有 `world/xaeromap.txt`）
