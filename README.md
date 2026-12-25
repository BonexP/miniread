# MiniRead

![Build Debug](https://github.com/BonexP/miniread/workflows/Build%20Debug%20APKs/badge.svg)
![Release](https://github.com/BonexP/miniread/workflows/Build%20&%20Release%20Android%20APK/badge.svg)

**当前版本：v1.4.1（versionCode 141）** — 版本唯一真源是 [app/build.gradle.kts](app/build.gradle.kts) 的 `appVersionName` / `appVersionCode`。

## 项目简介

MiniRead 是基于 **Jetpack Compose + Material 3** 的 **Miniflux**（自建 RSS 服务）Android 阅读客户端。单模块 `:app`，采用 MVVM，无 DI 框架、无 Repository 层；Kotlin 1.9.10 / AGP 8.4.0 / Gradle 8.6 / Compose BOM 2024.02.00，`minSdk 25`、`targetSdk = compileSdk = 34`。

## 主要功能

- **登录与自动登录**：使用 Miniflux API Token；token 经 `SecureTokenStore`（EncryptedSharedPreferences）加密存储，Base URL 由 `ServerUrl.normalize` 补全协议与尾斜杠并保留子路径。
- **订阅与分类**：订阅源列表与排序编辑、按分类浏览、按 feed / category 查看文章、最近 24 小时「今日」页、标记已读/收藏。
- **文章阅读**：WebView 渲染 `assets/template.html` + 注入 CSS，支持阅读位置持久化恢复、自动已读、分享/外链保护；正文模板带 CSP `script-src 'none'`。
- **阅读排版**：顶栏 `Aa` 入口与覆盖式浮层，字号 / 行距 / 行宽 / 段落间距 / 字体族 / 对齐六项全局持久化，调节即时生效且不打断阅读位置。
- **定向拦截（默认关闭）**：应用内隐藏设置页配置目标域名、订阅源白名单与 Referer 规则，附站内帮助和行内诊断；不含任何硬编码实例地址。
- **导航适配**：单一 `NavHost`；宽度 ≥600dp（`WindowWidthSizeClass.Medium`）时插入 `AppNavigationRail`，其余使用底部导航栏；阅读页隐藏底栏，纵向空间留给正文。
- **双变体视觉**：standard 使用 M3 主题（Android 12+ 动态颜色、深色模式）；E-Ink 恒浅色，以黑白高对比为主并允许 `DarkGray` / `Gray` 次层级，关键控件多为直角 2dp 线框、列表卡片沿用 `MaterialTheme.shapes.medium` 圆角 + 2dp 黑框，另有 48dp 底栏与 7 键阅读操作栏、音量键翻页。关键阅读/排版/设置控件刻意避免动画，但并未全局禁用所有过渡（如列表滑删背景与 SnackbarHost 仍有过渡）。

## 双构建变体

| 变体 | applicationId | app_name | BuildConfig | 说明 |
| --- | --- | --- | --- | --- |
| `standard` | `com.i.miniread` | MiniRead | `IS_EINK=false`、`FLAVOR_TYPE="standard"` | 常规 Android 手机 / 平板 |
| `eink` | `com.i.miniread.eink` | MiniRead E-Ink | `IS_EINK=true`、`FLAVOR_TYPE="eink"` | 电子墨水屏设备 |

两个变体 applicationId 不同，**可同机共存且数据独立**。共享代码全部在 `app/src/main/`（41 个 Kotlin 文件），`standard` / `eink` source set 只有 `res/`，没有 flavor 专属 Kotlin。机制详见 [doc/BUILD_FLAVORS_GUIDE.md](doc/BUILD_FLAVORS_GUIDE.md)。

## 构建与测试

```bash
# 标准版 Debug
./gradlew assembleStandardDebug

# E-Ink Debug
./gradlew assembleEinkDebug

# 双 flavor 纯 JVM 单测（app/src/test/；当前例数见 AGENTS.md §0.2／§3）
./gradlew testStandardDebugUnitTest testEinkDebugUnitTest
```

Windows 用 `gradlew.bat`（或 Git Bash 下 `./gradlew`）。APK 输出在 `app/build/outputs/apk/{standard,eink}/{debug,release}/`。本地无 keystore 时 release 会回退 debug 签名，仅用于回归；正式发布由 `v*` tag 触发 CI，使用仓库 secrets 签名并校验证书指纹。完整命令矩阵见 [doc/QUICK_BUILD_REFERENCE.md](doc/QUICK_BUILD_REFERENCE.md)，构建/签名/CI/排障见 [doc/BUILD_GUIDE.md](doc/BUILD_GUIDE.md)。

## 文档入口

| 需求 | 文档 |
| --- | --- |
| 唯一权威开发指令与硬约束 | [AGENTS.md](AGENTS.md) |
| 文档层级与全量索引 | [doc/README.md](doc/README.md) |
| 最短上手路径 | [QUICK_START.md](QUICK_START.md) |
| 构建/测试命令速查 | [doc/QUICK_BUILD_REFERENCE.md](doc/QUICK_BUILD_REFERENCE.md) |
| 完整构建、签名、CI 与排障 | [doc/BUILD_GUIDE.md](doc/BUILD_GUIDE.md) |
| 双 flavor 机制与开发 | [doc/BUILD_FLAVORS_GUIDE.md](doc/BUILD_FLAVORS_GUIDE.md) |
| 开发/测试/发布检查清单 | [doc/CHECKLIST.md](doc/CHECKLIST.md) |
| 历史变更记录 | [CHANGELOG.md](CHANGELOG.md) |
| 当前版本发布说明 | [RELEASE_NOTES.md](RELEASE_NOTES.md) |
| 发布操作 runbook | [.agents/skills/miniread-release/SKILL.md](.agents/skills/miniread-release/SKILL.md) |

## 贡献与许可

欢迎提交 Issue 或 Pull Request；提交前请阅读 [AGENTS.md](AGENTS.md) 与 [doc/CHECKLIST.md](doc/CHECKLIST.md)。本项目按 MIT 许可证开源。
