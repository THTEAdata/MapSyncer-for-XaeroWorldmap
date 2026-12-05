# MapSyncer · `folia` 分支

本分支在 Paper 实现的基础上增加 **Folia（多线程分区域服务端）** 兼容。同一个 jar 同时支持 Paper 与 Folia。

## 改动内容

| 项 | 说明 |
|---|---|
| `PlatformScheduler` | 调度适配层：Paper 走 Bukkit 调度器；Folia 通过反射调用 `GlobalRegionScheduler` / `AsyncScheduler` / `EntityScheduler` |
| 玩家发包 | 从“回主线程”改为“回到该玩家所属 region 线程” |
| `plugin.yml` | 增加 `folia-supported: true`，否则 Folia 拒绝加载 |
| `ServerThreads` | 替换 `MinecraftServer#execute`（Folia 会抛 `UnsupportedOperationException`），改走全局区域调度器 |
| 插件名 / 版本 | `MapSyncerFolia` / `1.0.4-folia-<mc>`，数据目录 `plugins/MapSyncerFolia` |
| 配置迁移 | 首次启动时若存在 `plugins/MapSyncerPaper`，自动复制 `config.yml` 与 properties |

反射实现，不依赖 `dev.folia:folia-api`，因此 Paper 与 Folia 共用同一个 jar。

## 模块

| 模块 | Paper/Folia 版本 |
|---|---|
| `mc-1.20.1/folia` | 1.20.1（paperweight 构建，见 `settings-1201.gradle`） |
| `mc-1.21.11/folia` | 1.21.11 |
| `mc-26.1/folia` | 26.1.2 |
| `mc-26.2/folia` | 26.2 |
| `mc-26.3/folia` | 26.3 |

## 关于 1.21.1

Folia 官方没有发布 1.21.1 版本，因此本分支不提供 `folia-1.21.1` 包。
本分支不再保留 `mc-*/paper` 目录，Paper 代码统一在 `paper` 分支。

## 构建

```bash
cp scripts/fastbuild/settings-folia.gradle settings.gradle
gradle :mc-26.3:folia:build
```

## 实测

| Folia 版本 | 结果 |
|---|---|
| 26.3-30 | ✅ 插件加载，`generate all` 转换 16 个 region |
| 26.2-7 | ✅ 转换 16 个 region |
| 26.1.2-8 | ✅ 转换 16 个 region |
| 1.21.11-14 | ✅ 修复控制台命令后通过（见下） |

Paper 26.3：同一 jar 正常运行。

### 1.21.11 的 Folia 兼容问题

Folia 1.21.11 对 `plugin.yml` 旧式命令支持有缺陷，控制台执行会报
`CommandSourceStack.getLevel() is null`。已把 1.21.11 模块改为 **Brigadier 注册**
（`LifecycleEvents.COMMANDS`），并从 `plugin.yml` 移除 `commands` 段。

## 发布

`folia-latest`（Pre-release）包含 1.20.1 / 1.21.11 / 26.1 / 26.2 / 26.3 五个包：

```
mapsyncer-1.0.4Beta2-0001-folia-<MC>.jar
```

Pre-release 命名带测试号（0001 本轮，后续递增）；正式版使用官方命名、不带测试号。

## 未验证

- Folia 26.1 / 26.2 / 1.21.x 运行时（代码同构，理论可用）
- 多玩家并发同步下的 region 线程行为

## 分支规则

改动先提交本分支验证 → 通过后并入 `main` → 最后推送；PR 需单独指令。

## 相关分支

- [`main`](https://github.com/THTEAdata/MapSyncer-for-XaeroWorldmap/tree/main)
- [`paper`](https://github.com/THTEAdata/MapSyncer-for-XaeroWorldmap/tree/paper)
- [`neoforge`](https://github.com/THTEAdata/MapSyncer-for-XaeroWorldmap/tree/neoforge)
