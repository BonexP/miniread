# MiniRead

MiniRead 是一个为自建 [Miniflux](https://miniflux.app/) 服务打造的 Android RSS 阅读客户端，使用 Jetpack Compose + Material 3 构建，提供常规设备使用的 `standard` 版与面向墨水屏设备的 `eink` 版。

**当前版本：v1.4.1（versionCode 141）** — 版本唯一真源是 [app/build.gradle.kts](app/build.gradle.kts) 的 `appVersionName` / `appVersionCode`。

## 快速开始

### 你需要

- 一台可访问的 Miniflux 服务，以及对应的 API Token
- Android 7.1 及以上（minSdk 25）设备

### 下载与安装

从 [GitHub Releases](https://github.com/BonexP/miniread/releases/latest) 下载 APK：

| 版本 | 适用设备 | Release 资产 |
| --- | --- | --- |
| `standard` | 常规 Android 手机 / 平板 | `MiniRead-standard-<tag>.apk` |
| `eink` | 电子墨水屏设备 | `MiniRead-eink-<tag>.apk` |

两个版本的 applicationId 不同（`com.i.miniread` / `com.i.miniread.eink`），**可以在同一台设备共存，数据互相独立**。

首次启动后输入 Miniflux 服务器地址与 API Token 即可登录；地址缺少 `https://` 或结尾 `/` 时会自动补全，子路径原样保留。Token 加密保存在本机，后续启动自动登录。更细的上手步骤见 [QUICK_START.md](QUICK_START.md)。

## 主要功能

- **订阅与阅读**：浏览订阅源与分类、按订阅源或分类查看文章、查看最近 24 小时的「今日」内容，支持标记已读、收藏与订阅源排序。
- **文章阅读**：正文在 WebView 中渲染并禁止页面脚本执行；支持阅读位置持久化与恢复、自动已读、外部链接保护。
- **阅读排版**：阅读页顶栏 `Aa` 打开覆盖式排版浮层，可调字号、行距、行宽、段落间距、字体族与对齐六项；全局持久化、即时生效且尽量保持当前阅读位置。
- **手机与平板**：统一的导航结构；宽屏自动切换为侧边导航栏，阅读页按设备宽度响应式重排。
- **E-Ink 阅读体验**：恒浅色高对比配色，允许必要的灰阶层次；48dp 底栏、7 键阅读操作栏与音量键翻页；关键阅读、排版与设置控件不使用动画（列表滑删与提示条等通用过渡仍保留）。
- **高级定向拦截（默认关闭）**：可在应用内隐藏设置页为目标域名、订阅源白名单与 Referer 规则做定向配置，处理特定图片加载问题；内置帮助与诊断，不预置任何实例地址。

## 双构建变体

| 变体 | applicationId | 适用设备 | 主要特点 |
| --- | --- | --- | --- |
| `standard` | `com.i.miniread` | 常规 Android 手机 / 平板 | Material 3 主题，Android 12+ 支持动态颜色，跟随系统深浅色 |
| `eink` | `com.i.miniread.eink` | 电子墨水屏设备 | 恒浅色高对比、48dp 底栏、7 键阅读栏、音量键翻页 |

两个变体共享 `app/src/main/` 下的全部代码；完整机制与开发约束见 [doc/BUILD_FLAVORS_GUIDE.md](doc/BUILD_FLAVORS_GUIDE.md)。

## 从源码构建

需要 JDK 17 与 Android SDK 34；Gradle wrapper 已随仓库提供。

```bash
# 标准版 Debug
./gradlew assembleStandardDebug

# E-Ink 版 Debug
./gradlew assembleEinkDebug

# 双 flavor 纯 JVM 单测（app/src/test/；当前例数见 AGENTS.md §0.2／§3）
./gradlew testStandardDebugUnitTest testEinkDebugUnitTest
```

Windows 可用 `gradlew.bat`（或 Git Bash 下 `./gradlew`）。APK 输出在 `app/build/outputs/apk/{standard,eink}/{debug,release}/`。

本地无 keystore 时 release 会回退 debug 签名，仅用于回归验证；正式发布由 `v*` tag 触发 CI，使用仓库 secrets 签名并校验证书指纹。完整命令矩阵见 [doc/QUICK_BUILD_REFERENCE.md](doc/QUICK_BUILD_REFERENCE.md)，签名、CI 与排障见 [doc/BUILD_GUIDE.md](doc/BUILD_GUIDE.md)。

## 文档入口

| 需求 | 入口 |
| --- | --- |
| 最短上手路径 | [QUICK_START.md](QUICK_START.md) |
| 构建 / 测试 / CI 命令速查 | [doc/QUICK_BUILD_REFERENCE.md](doc/QUICK_BUILD_REFERENCE.md) |
| 完整构建、签名、CI 与排障 | [doc/BUILD_GUIDE.md](doc/BUILD_GUIDE.md) |
| 架构与实现快照 | [doc/TECHNICAL_SUMMARY.md](doc/TECHNICAL_SUMMARY.md) |
| 开发约束、红线与已知坑 | [AGENTS.md](AGENTS.md) |
| 全部文档地图与主题归属 | [doc/README.md](doc/README.md) |
| 发布操作 runbook | [.agents/skills/miniread-release/SKILL.md](.agents/skills/miniread-release/SKILL.md) |
| 变更历史 / 当前版本说明 | [CHANGELOG.md](CHANGELOG.md) / [RELEASE_NOTES.md](RELEASE_NOTES.md) |

## 贡献与许可

欢迎提交 Issue 或 Pull Request；动手前请先阅读 [AGENTS.md](AGENTS.md) 与 [doc/CHECKLIST.md](doc/CHECKLIST.md)。

本项目基于 [LICENSE](LICENSE) 中的 MIT 许可证开源。
