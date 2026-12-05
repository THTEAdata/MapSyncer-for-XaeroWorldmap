# MapSyncer · `develop` 分支

MapSyncer 是一个把服务端已探索区域同步到客户端 Xaero 世界地图的 Minecraft 模组。
本分支是集成与验证层：新功能先在这里提交、编译、实测，通过后再快进到 `main`。

> 上游原项目：https://github.com/RuoChennn/MapSyncer-for-XaeroWorldmap
> 本分支 `main` 保持上游原样（含文档），功能与文档在本分支维护。

## 已实现的功能

### 服务端（Paper / Folia）

- **Paper 服务端插件**：服务端直接读取世界 `r.*.mca`，生成 Xaero 缓存，无需客户端先跑一遍
- **Folia 兼容**：调度适配层用反射实现，Paper / Folia 各自独立模块与 jar
  - 调度适配层 `PlatformScheduler`（GlobalRegionScheduler / AsyncScheduler / EntityScheduler）
  - `ServerThreads` 替换 `MinecraftServer#execute`（Folia 会抛 `UnsupportedOperationException`）
  - 玩家校验不再用 `MinecraftServer#submit`
  - `plugin.yml` 标记 `folia-supported: true`
- **命令集**（与上游对齐）
  - `generate all | <维度> [--force] | <维度> <x> <z>`
  - `radius [区域数]`、`incremental off|tick [间隔]|scheduled [时 [分]]`
  - `status`、`reloadconfig`
  - 额外：`selftest`（路径/分片自检）、`syncnow`（手动通知在线玩家）
  - 完整 Tab 补全
- **同步协议**：`server_installed` 通知、`sync_request` 分片组装、`sync_response` + `sync_progress`、28KB 分片
- **缓存与配置**
  - 输出 `server_map_cache/{null,DIM-1,DIM-1/caves/<layer>,DIM1}`
  - `world-id` 配置兜底（专用服务器无 `xaeromap.txt`）
  - 旧 `MapSyncerPaper` 数据目录自动迁移
- **已修复问题**
  - 相对工作目录下 `relativize` 抛 `'other' is different type of Path`
  - 插件消息跨线程发送（Bukkit 非线程安全）
  - 增量更新启动时机（服务端加载即启动，按 tick 驱动）
  - Folia 上 `MinecraftServer.execute` / `submit` 的 `UnsupportedOperationException`
  - `sync-radius-regions: 0` 被当成未设置（现 0 = 不限）

### 客户端（Fabric，`fabric` 分支）

- 暂停菜单 `MapSyncer` 按钮 + `/mapsyncer ui`
- 同步面板：状态、同步当前/全部、取消、自动同步开关
- OP 管理页（等级 4）：生成全部、强制当前维度、重载、自检、取消、状态、缓存统计、设置半径
- 覆盖 1.20.1 / 1.21.1 / 1.21.11 / 26.1 / 26.2 / 26.3；26.3 已实机验证，其余编译通过
- Paper 26.3 插件支持同一套管理通道；1.20.1 ~ 26.2 仅命令

## 已适配的版本

| MC 版本 | Forge | NeoForge | Fabric | Paper | Folia |
|---------|:-----:|:--------:|:------:|:-----:|:-----:|
| 1.20.1 | ✅ | — | ✅ | ✅ | ✅ |
| 1.21.1 | ✅ | ✅ | ✅ | ✅ | — |
| 1.21.11 | ✅ | ✅ | ✅ | ✅ | ✅ |
| 26.1 | ✅ | ✅ | ✅ | ✅ | ✅ |
| 26.2 | ✅ | ✅ | ✅ | ✅ | ✅ |
| 26.3 | ✅ | ✅ | ✅ | ✅ | ✅ |

说明：

- **Forge / NeoForge / Fabric**：沿用上游官方实现与发布产物，本仓库不改客户端/加载器代码
- **Forge 26.x**：`mc-<ver>/forge` 独立模块（`forge` 分支），ForgeGradle 7 + Gradle 9.7.1 构建；已在 Forge 26.1 / 26.2 / 26.3 服务端实测加载
- **Paper**：本仓库新增的服务端实现（`mc-<ver>/paper`），1.20.1 → 26.3 共 6 个版本（1.20.1 使用独立的 paperweight 构建链）
- **Folia**：独立目录 `mc-<ver>/folia`（`PlatformScheduler` + `ServerThreads` + `folia-supported`），与 Paper 分开维护；1.20.1 / 1.21.11 / 26.1.2 / 26.2 / 26.3 共 5 个版本
- Folia 官方未发布 1.21.1，故标 —
- **1.20.1 Paper 的构建方式**：1.20.5 之前 Paper 运行时是 Spigot 映射（`FluidTypes` 等），CraftBukkit 包名带版本（`v1_20_R1`）。
  该版本单独使用 paperweight `1.7.7` + dev-bundle `1.20.1` 编译，再由 `reobfJar` 产出 Spigot 映射插件；
  Paper 模块在 `mc-1.20.1/paper`、Folia 模块在 `mc-1.20.1/folia`，各自用对应分支的 `settings-1201.gradle` 构建，不影响其他版本
- **1.20.1 Folia**：官方已有 1.20.1 构建（build 17）；`mc-1.20.1/folia` 同样走 paperweight 构建链，已在 Folia 1.20.1 实测

各平台实测细节：

| 平台 | 版本 | 实测内容 |
|---|---|---|
| Paper | 26.3 / 26.2 / 26.1.2 / 1.21.11 / 1.21.1 / 1.20.1 | 加载、生成缓存、自检 |
| Folia | 26.3 / 26.2 / 26.1.2 / 1.21.11 / 1.20.1 | 加载、生成缓存（1.20.1 已实测；客户端同步待实测） |
| Forge | 26.3 / 26.2 / 26.1 | 加载、生成缓存（26.3 / 26.2）；26.1 仅验证加载 |


## 功能 × 版本矩阵

| 平台-版本 | 生成缓存 | 强制生成 | 单区域 | 半径 | 增量 | 状态 | 重载配置 | 自检 | 通知同步 | 客户端同步 | 实机测试 |
|-----------|:------:|:------:|:-----:|:---:|:---:|:---:|:------:|:---:|:------:|:--------:|:------:|
| paper-1.20.1 | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ⚠️ | ✅（生成/自检） |
| folia-1.20.1 | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ⚠️ | ✅（生成/自检） |
| paper-1.21.1 | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ⚠️ | ✅ |
| paper-1.21.11 | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ⚠️ | ✅ |
| paper-26.1 | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ⚠️ | ✅ |
| paper-26.2 | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ⚠️ | ✅ |
| paper-26.3 | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| folia-1.21.11 | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ⚠️ | ✅ |
| folia-26.1 | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ⚠️ | ✅ |
| folia-26.2 | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ⚠️ | ✅ |
| folia-26.3 | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ⚠️ | ✅ |

图例：

- ⛔ 该平台无可用构建

- ✅ 已实现并可用
- ⚠️ 已实现、该版本尚未单独验证（代码与其他版本同构）
- `客户端同步` 一列指「客户端发出 sync_request → 收到完整瓦片」的完整链路

> 说明：功能代码在各版本间完全同构，差异只在 Paper/Folia 调度层；
> `实机测试` 指该版本已在对应服务端启动并执行过命令/生成。

## 发布

| Release | 内容 |
|---|---|
| `paper-latest`（Pre-release） | Paper 6 版本（1.20.1 ~ 26.3；26.3 带管理通道） |
| `fabric-latest`（Pre-release） | Fabric UI 6 版本（1.20.1 ~ 26.3） |
| `forge-latest`（Pre-release） | Forge 26.1 / 26.2 / 26.3 |
| `folia-latest`（Pre-release） | Folia 5 版本 |
| `v1.0.4beta2`（正式） | Paper 5 版本，官方命名 |

命名规则：Pre-release 用 `mapsyncer-1.0.4Beta2-0001-<平台>-<MC>.jar`（0001 为测试号，后续递增）；
正式版用官方命名 `mapsyncer-1.0.4beta2-<平台>-<MC>.jar`，不带测试号。

## 构建

```bash
# Paper / Folia（二选一，代码相同）
cp scripts/fastbuild/settings-paper.gradle settings.gradle
gradle :mc-26.3:paper:build

# Forge 26.x（forge 分支，需 Gradle 9.7.1 + JDK 25）
cp scripts/fastbuild/settings-forge.gradle settings.gradle
gradle :mc-26.3:forge:build

# Fabric UI（fabric 分支；26.3 例，其他版本换 settings-fabric-<版本>）
cp scripts/fastbuild/settings-fabric-263.gradle settings.gradle
gradle :mc-26.3:fabric:build

# 1.20.1 Paper / Folia（paperweight 构建链，单独 settings；按所在分支选模块）
cp scripts/fastbuild/settings-1201.gradle settings.gradle
gradle :mc-1.20.1:paper:build   # paper 分支
gradle :mc-1.20.1:folia:build   # folia 分支
```

要求 JDK 25；1.21.1 / 1.21.11 构建时会自动用 tiny-remapper reobf 成 Spigot 映射。
1.20.1 需要 Gradle 8.14 + paperweight 1.7.7（JDK 21 编译、`--release 17`），`reobfJar` 输出 Spigot 映射的
`mapsyncer-<版本>-paper-1.20.1.jar`。

## 分支说明

| 分支 | 用途 |
|---|---|
| `main` | 上游原样（文档不动） |
| `develop` | 本分支：集成与验证，允许更新文档 |
| `paper` | Paper 平台专属改动 |
| `folia` | Folia 平台专属改动 |

`develop` 合并到 `main` 时，Markdown 文件不随合并带入（取 `main` 版本）。
