# mc-1.21.11:paper — Paper 服务端（1.21.11）

MapSyncer 的 Paper 1.21.11 服务端实现，与 `fabric` / `neoforge` 并列。

## 构建

```bash
cp scripts/fastbuild/settings-paper.gradle settings.gradle
gradle :mc-1.21.11:paper:build
```

构建流程：

1. `fetchPaperServer` 下载 Paper 1.21.11-132 并用 `paperclip.patchonly` 解包（得到服务端 jar 与 `libraries/`）
2. 用解包出的服务端 jar（Mojang 映射）编译
3. `extractMappings` 从 Paper dev bundle 中取出 `mojang-spigot-reobf.tiny`
4. `reobfPlugin` 用 tiny-remapper 把插件 jar 从 Mojang 映射 reobf 成 Spigot 映射

第 4 步是 1.21.11 特有的：Paper 启动时会把插件从 Spigot 映射转换为运行时（Mojang）映射，
所以产物必须是 Spigot 映射；否则会出现
`NoSuchFieldError: Fluids does not have member field 'FluidState EMPTY'` 这类错误。

产物：`build/libs/mapsyncer-<version>-paper-1.21.11.jar`（已 reobf，可直接放进 `plugins/`）。

## 命令

与 26.x 模块一致：`generate`、`radius`、`incremental`、`status`、`reloadconfig`、`selftest`、`syncnow`，Tab 补全完整。

## 已知

- 只有主世界有 region 时，日志里的 `Region directory not found for dimension: DIM-1/DIM1` 属正常（世界尚未生成对应维度）
- 服务端取色使用原版 `MapColor`，无客户端贴图采样
