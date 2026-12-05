# MapSyncer · `fabric` 分支

MapSyncer 是一个把服务端已探索区域同步到客户端 Xaero 世界地图的 Minecraft 模组。
本分支维护 **Fabric** 客户端/服务端适配，包含客户端同步界面与 OP 管理页。

> 上游原项目：https://github.com/RuoChennn/MapSyncer-for-XaeroWorldmap
> `main` 保持上游原样；Paper / Folia / Forge / Fabric 分别在各自分支维护。

## 模块

| 目录 | MC 版本 |
|---|---|
| `mc-1.20.1/fabric` | 1.20.1 |
| `mc-1.21.1/fabric` | 1.21.1 |
| `mc-1.21.11/fabric` | 1.21.11 |
| `mc-26.1/fabric` | 26.1 |
| `mc-26.2/fabric` | 26.2 |
| `mc-26.3/fabric` | 26.3 |

## 客户端 UI（六个版本）

- **暂停菜单入口**：在“开始游戏”右侧新增 `MapSyncer` 按钮，点击打开同步面板
- **命令入口**：`/mapsyncer ui`
- 面板内容：
  - 服务端状态（已安装 / 未检测到）
  - 当前维度
  - 同步进度（处理数 / 总数）
  - 按钮：同步当前维度、同步全部维度、取消同步、自动同步开/关、关闭
- 实现方式：原版 `Screen` + `Button`，不依赖 Cloth Config / YACL 等第三方库
- 各版本 API 适配：
  - 26.1 / 26.2 / 26.3：`GuiGraphicsExtractor`、`setScreenAndShow`、`PermissionSet`、`Screens.getWidgets`
  - 1.21.11：`GuiGraphics`、`setScreen`、`identifier()`、`Screens.getButtons`
  - 1.21.1：`GuiGraphics`、`ResourceLocation`、`location()`、`hasPermissions(4)`
  - 1.20.1：旧版 `Identifier + FriendlyByteBuf` 管理通道

### OP 管理页（全部版本）

检测到客户端 OP 等级 **4** 时，主界面显示“管理”按钮，可执行：

- 生成全部维度
- 强制重生成当前维度
- 重载配置
- 自检
- 取消生成（服务端在下一个区域/维度边界停止）
- 查看状态
- 缓存统计（文件数 / 占用）
- 设置同步半径（0~64）

破坏性操作（生成全部 / 强制重生成 / 重载）需要**再点一次确认**。
客户端通过 `admin_action` / `admin_result` 自定义包请求，服务端收到后再用 OP 等级 4 校验一次；
客户端权限检测只用于隐藏按钮，不具权威性。

> 状态：**26.3 已实机验证**（暂停页按钮、同步面板、管理页回执/半径）；其余五个版本已编译通过，界面需按版本实测。

## 构建

| 版本 | Gradle / JDK | settings |
|---|---|---|
| 1.20.1 | Gradle 8.14 / JDK 17 工具链 | `settings-fabric-1201.gradle` |
| 1.21.1 | Gradle 9.7.1 / JDK 21 | `settings-fabric-211.gradle` |
| 1.21.11 | Gradle 9.7.1 / JDK 21 | `settings-fabric-12111.gradle` |
| 26.1 | Gradle 9.7.1 / JDK 25 | `settings-fabric-261.gradle` |
| 26.2 | Gradle 9.7.1 / JDK 25 | `settings-fabric-262.gradle` |
| 26.3 | Gradle 9.7.1 / JDK 25 | `settings-fabric-263.gradle` |

```bash
cp scripts/fastbuild/settings-fabric-263.gradle settings.gradle
gradle :mc-26.3:fabric:build
```

产物：`mc-<ver>/fabric/build/libs/mapsyncer-<版本>-fabric-<jar后缀>.jar`。

## 分支规则

- Fabric 改动只提交 `fabric` 分支
- 验证通过后按需合并到 `develop` → `main`（合并时不带入本 README）
- PR 只在明确要求时创建

## 发布

- `fabric-latest`（Pre-release）：六个版本的 UI 包，命名带测试号
  `mapsyncer-1.0.4Beta2-0001-fabric-<MC>.jar`
- 正式版沿用官方命名（不带测试号）
- 上游官方 Fabric 包见上游 Release；本分支包额外包含客户端 UI / OP 管理页
