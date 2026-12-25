# 快速开始

> **L2 入门速览**。版本与命令的真源分别是 [app/build.gradle.kts](app/build.gradle.kts) 与 [doc/QUICK_BUILD_REFERENCE.md](doc/QUICK_BUILD_REFERENCE.md)；硬约束见 [AGENTS.md](AGENTS.md)。

## 1. 环境与打开项目

- Android Studio（JDK 17）+ Android SDK 34；Gradle wrapper 8.6 随仓库提供，无需全局安装 Gradle。
- 克隆后直接用 Android Studio 打开根目录，等待 Gradle Sync 完成。
- Windows 命令行用 `gradlew.bat`，Git Bash / Linux / macOS 用 `./gradlew`。

## 2. 选变体并跑起来

在 Android Studio 的 **Build Variants** 面板选择 `standardDebug`（常规设备）或 `einkDebug`（墨水屏），点 Run 安装到设备/模拟器。

命令行等价操作：

```bash
./gradlew installStandardDebug
./gradlew installEinkDebug
```

两个变体 applicationId 分别是 `com.i.miniread` 与 `com.i.miniread.eink`，可同机共存。

## 3. 首次使用

应用首次启动输入 Miniflux 服务器地址与 API Token 即可登录；地址缺少 `https://` 或结尾 `/` 会自动补全，子路径原样保留。token 加密存储，后续启动自动登录。更多功能见 [README.md](README.md)。

## 4. 改代码后的最短验证

```bash
./gradlew assembleStandardDebug assembleEinkDebug
./gradlew testStandardDebugUnitTest testEinkDebugUnitTest
```

纯 JVM 单测位于 `app/src/test/`（当前用例数以 `AGENTS.md` §0.2 为准）；仪器 UI 冒烟测试位于 `app/src/androidTest/`（当前用例范围见 `AGENTS.md` §0.2，命令见 [doc/BUILD_GUIDE.md](doc/BUILD_GUIDE.md)）。

## 5. 双 flavor 开发只记两条

1. 共享代码放 `app/src/main/`；`standard` / `eink` source set 目前只有 `res/`，没有 flavor 专属 Kotlin。
2. 运行期差异用 `BuildConfig.IS_EINK` 条件参数（主题分派在 `ui/theme/Theme.kt`）；应用名由 Gradle `resValue("string", "app_name", ...)` 生成，不要写进 `strings.xml`。

完整机制与示例入口见 [doc/BUILD_FLAVORS_GUIDE.md](doc/BUILD_FLAVORS_GUIDE.md)。

## 下一步

| 想做什么 | 看哪里 |
| --- | --- |
| 查构建/测试/CI 命令 | [doc/QUICK_BUILD_REFERENCE.md](doc/QUICK_BUILD_REFERENCE.md) |
| 看签名、CI 流程与排障 | [doc/BUILD_GUIDE.md](doc/BUILD_GUIDE.md) |
| 提 PR 前自查 | [doc/CHECKLIST.md](doc/CHECKLIST.md) |
| 发新版本 | [.agents/skills/miniread-release/SKILL.md](.agents/skills/miniread-release/SKILL.md) |
