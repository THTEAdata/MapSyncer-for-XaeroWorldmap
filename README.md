# MapSyncer · `paper` 分支

本分支维护 **Paper 服务端插件**。玩家客户端继续使用上游官方 Fabric 模组，无需改动。

## 平台与模块

| 模块 | Paper 服务端 | 状态 |
|---|---|---|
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

## 发布

Paper 包发布在 [`v1.0.4beta2`](https://github.com/THTEAdata/MapSyncer-for-XaeroWorldmap/releases/tag/v1.0.4beta2)（只含 Paper 附件）。

## 分支规则

1. 改动先提交本分支并推送，编译/实机验证
2. 验证通过后再并入 `main`
3. 提 PR 需单独指令，不自动开/更新

## 相关分支

- [`main`](https://github.com/THTEAdata/MapSyncer-for-XaeroWorldmap/tree/main)：稳定线
- [`neoforge`](https://github.com/THTEAdata/MapSyncer-for-XaeroWorldmap/tree/neoforge)：NeoForge 支持与 CI
