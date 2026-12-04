# mc-1.21.1:paper — Paper 服务端（1.21.1）

MapSyncer 的 Paper 1.21.1 服务端实现，与 `fabric` / `forge` / `neoforge` 并列。

## 构建

```bash
cp scripts/fastbuild/settings-paper.gradle settings.gradle
gradle :mc-1.21.1:paper:build
```

流程与 1.21.11 模块一致：

1. `fetchPaperServer` 下载 Paper 1.21.1-133 并用 `paperclip.patchonly` 解包
2. 用解包出的服务端 jar（Mojang 映射）编译
3. `extractMappings` 从 dev bundle 取 `mojang+yarn-spigot-reobf.tiny`
4. `reobfPlugin` 用 tiny-remapper 把产物 reobf 成 Spigot 映射（Paper 加载时会再转回 Mojang）

## Paper 特有的世界目录

Paper 的下界 / 末地是独立世界目录：

```
world/region
world_nether/DIM-1/region
world_the_end/DIM1/region
```

插件在 `ServerLoadEvent` 里检测并注册 `../world_nether/DIM-1`、`../world_the_end/DIM1`，
否则只会转换主世界。

## 命令

`generate`、`radius`、`incremental`、`status`、`reloadconfig`、`selftest`、`syncnow`，Tab 补全完整。

## 实测

Paper 1.21.1-133：主世界 4/4、下界 4（+4 洞穴层）、末地 4 全部转换成功，
产物在 `server_map_cache/{null,DIM-1,DIM-1/caves/3,DIM1}/`。
