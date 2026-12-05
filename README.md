# MapSyncer · `paper` 分支

本分支维护 **Paper 服务端插件**。玩家客户端继续使用上游官方 Fabric 模组，无需改动。

## 平台与模块

| 模块 | Paper 服务端 | 状态 |
|---|---|---|
| `mc-1.20.1/paper` | 1.20.1（paperweight 构建） | ✅ 加载/生成验证 |
| `mc-1.21.1/paper` | 1.21.1（build 133） | ✅ 实机验证 |
| `mc-1.21.11/paper` | 1.21.11（build 132） | ✅ 实机验证 |
| `mc-26.1/paper` | 26.1.2（build 74） | ✅ 实机验证 |
| `mc-26.2/paper` | 26.2（build 135） | ✅ 实机验证 |
| `mc-26.3/paper` | 26.3（build 273） | ✅ 实机验证 |

## 构建

```bash
cp scripts/fastbuild/settings-paper.gradle settings.gradle
gradle :mc-26.3:paper:build      # 或 :mc-1.21.1:paper / :mc-1.21.11:paper ...
```

- `fetchPaperServer` 自动下载并解包对应版本 Paper 服务端 jar（`paperclip.patchonly`）
- 1.21.1 / 1.21.11 额外经过 tiny-remapper reobf（Paper 加载时会转回运行时映射）

## 服务端命令

```
/mapsyncerpaper generate all | <维度> [--force] | <维度> <x> <z>
/mapsyncerpaper radius [区域数]
/mapsyncerpaper incremental off|tick [间隔]|scheduled [时 [分]]
/mapsyncerpaper status
/mapsyncerpaper reloadconfig
/mapsyncerpaper selftest
/mapsyncerpaper syncnow
```

缓存输出在服务器根目录 `server_map_cache/`。

## OP 管理通道（26.3）

26.3 插件额外支持 Fabric 客户端的 OP 管理页：

- 通道：`mapsyncer:admin_action` / `mapsyncer:admin_result`
- 权限：OP 或 `mapsyncer.admin`
- 动作：生成全部维度、强制重生成当前维度、重载配置、自检、取消生成、查看状态、缓存统计、设置半径
- 执行结果同时写入聊天（`[MapSyncer] ...`），避免回执包丢失时无反馈
- 取消生成在下一个区域/维度边界停止
- 1.20.1 ~ 26.2 目前只有命令，不含管理通道

## 发布

- `paper-latest`（Pre-release）：1.20.1 ~ 26.3 共 6 个包，命名带测试号
  `mapsyncer-1.0.4Beta2-0001-paper-<MC>.jar`
- `v1.0.4beta2`（正式）：官方命名 `mapsyncer-1.0.4beta2-paper-<MC>.jar`（不含测试号）
- 26.3 的 `paper-latest` 包带 OP 管理通道；其余版本仅命令

## 分支规则

1. 改动先提交本分支并推送，编译/实机验证
2. 验证通过后再并入 `main`
3. 提 PR 需单独指令，不自动开/更新

## 相关分支

- [`main`](https://github.com/THTEAdata/MapSyncer-for-XaeroWorldmap/tree/main)：上游代码
- [`develop`](https://github.com/THTEAdata/MapSyncer-for-XaeroWorldmap/tree/develop)：集成/文档
- [`fabric`](https://github.com/THTEAdata/MapSyncer-for-XaeroWorldmap/tree/fabric)：Fabric UI
- [`forge`](https://github.com/THTEAdata/MapSyncer-for-XaeroWorldmap/tree/forge)：Forge 26.x
- [`folia`](https://github.com/THTEAdata/MapSyncer-for-XaeroWorldmap/tree/folia)：Folia
