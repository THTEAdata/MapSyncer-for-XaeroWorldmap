# MapSyncer · `forge` 分支

MapSyncer 是一个把服务端已探索区域同步到客户端 Xaero 世界地图的 Minecraft 模组。
本分支维护 **Forge 26.x**（26.1 / 26.2 / 26.3）适配，包含服务端缓存生成与客户端内置服务器同步。

> 上游原项目：https://github.com/RuoChennn/MapSyncer-for-XaeroWorldmap
> `main` 保持上游原样；Paper / Folia / Forge 分别在各自分支维护。

## 模块

| 目录 | MC 版本 |
|---|---|
| `mc-1.20.1/forge` | 1.20.1（Forge 47.x） |
| `mc-1.21.1/forge` | 1.21.1（Forge 52.x） |
| `mc-1.21.11/forge` | 1.21.11（Forge 61.x） |
| `mc-26.1/forge` | 26.1（Forge 26.1.2-64.1.6） |
| `mc-26.2/forge` | 26.2（Forge 26.2-65.1.6） |
| `mc-26.3/forge` | 26.3（Forge 26.3-66.1.9） |

26.x 复用 `libs/mc-26`，1.20.1~1.21.11 复用对应 `libs/mc-1.20` / `mc-1.21` / `mc-1.21.11`，均叠加 `libs/common`；Forge 专用部分在 `mc-<ver>/forge/src/main/java`：
`MapSyncer`（入口）、`Forge26Platform`、`ForgeNetworkHandler`、`ForgePayloadAdapters`、
`ModConfig`（ForgeConfigSpec）、客户端 `MapPacketReceiver` / `ClientJoinHandler` / `MapSyncerCommand`。

## 客户端 UI（六个版本）

- 暂停菜单 `MapSyncer` 按钮 + `/mapsyncer ui`
- 同步面板：状态、同步当前/全部、取消、自动同步开关
- OP 管理页（等级 4）：生成全部、强制当前、重载、自检、取消、状态、缓存统计、设置半径
- 管理通道：`admin_action` / `admin_result`，服务端二次校验 OP
- 26.x 使用 `ChannelBuilder`；1.20.1 使用 `NetworkRegistry`；1.21.1/1.21.11 使用 `ChannelBuilder` + 旧消息注册

## 构建

| 版本 | 工具链 |
|---|---|
| 1.20.1 / 1.21.1 / 1.21.11 | Gradle 8.14 + ForgeGradle 6 + JDK 21（1.20.1 工具链 17） |
| 26.1 / 26.2 / 26.3 | Gradle 9.7.1 + ForgeGradle 7 + JDK 25 |

```bash
# 26.3
cp scripts/fastbuild/settings-forge.gradle settings.gradle
gradle :mc-26.3:forge:build

# 1.21.11（同时有 settings-forge-1211.gradle、settings-forge-1201.gradle）
cp scripts/fastbuild/settings-forge-12111.gradle settings.gradle
gradle :mc-1.21.11:forge:build
```

ForgeGradle 7 的补丁工具需要 JDK 8；本机已把 Temurin 8 放到
`~/.gradle/caches/minecraftforge/forgegradle/mavenizer/caches/forge/`，避免 GitHub 下载超时。

产物：`build/libs/mapsyncer-<版本>-forge-<mc>.jar`（shadow 包，含 core / platform-api / lz4）。

## 实测

| 版本 | 结果 |
|---|---|
| 26.3-66.1.9 | 服务端加载、`mapsyncer generate minecraft:overworld` 生成 `server_map_cache/null/0_0.zip` |
| 26.2-65.1.6 | 服务端加载、生成缓存 |
| 26.1.2-64.1.6 | 服务端加载正常 |
| 1.20.1 / 1.21.1 / 1.21.11 | 编译通过，未起服/客户端实测 |

客户端内置服务器同步代码已包含（`ClientJoinHandler` / `MapPacketReceiver` / 客户端命令 / CLIENT 配置），
但**未在真机客户端实测**；当前验证以服务端为主。

## 命令

- `/mapsyncer generate <维度>`：生成指定维度缓存
- `/mapsyncer status`、`/mapsyncer radius <区域数>`、`/mapsyncer incremental ...`、`/mapsyncer reloadconfig`
- 客户端（单人/LAN 主机）：`/mapsyncer sync ...`

共享命令已补齐 `generate all` 与 `selftest`；聊天提示使用英文兜底文本（客户端有语言文件时仍按本地语言显示）。

## 分支规则

- Forge 改动只提交 `forge` 分支
- 验证通过后按需合并到 `develop` → `main`（合并时不带入本 README）
- PR 只在明确要求时创建

## 发布

`forge-latest`（Pre-release）包含 Forge 六个版本：

```
mapsyncer-1.0.4Beta2-0001-forge-1.20.1.jar
mapsyncer-1.0.4Beta2-0001-forge-1.21.1.jar
mapsyncer-1.0.4Beta2-0001-forge-1.21.11.jar
mapsyncer-1.0.4Beta2-0001-forge-26.1.jar
mapsyncer-1.0.4Beta2-0001-forge-26.2.jar
mapsyncer-1.0.4Beta2-0001-forge-26.3.jar
```

Pre-release 命名带测试号（0001 本轮，后续递增）；正式版使用官方命名、不带测试号。
