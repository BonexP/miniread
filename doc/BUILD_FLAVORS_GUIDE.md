# MiniRead 双 Flavor 机制指南

> **L1 权威**：当前 `standard` / `eink` 两个变体的真实差异与开发约束。构建/签名/CI 见 [BUILD_GUIDE.md](BUILD_GUIDE.md)，命令速查见 [QUICK_BUILD_REFERENCE.md](QUICK_BUILD_REFERENCE.md)，硬约束见 [../AGENTS.md](../AGENTS.md)。

## 1. 当前事实速览

- 版本唯一真源：`app/build.gradle.kts` 的 `appVersionName` / `appVersionCode`（当前 **1.4.1 / 141**）；仅 debug 允许 `versionNameSuffix = "-debug"`，禁止 flavor / release 加后缀。
- flavor 维度 `version`，两个 flavor：`standard` 与 `eink`，与 `debug` / `release` 组合成四个构建变体。
- 代码全部共享：`app/src/main/` 有 41 个 Kotlin 文件；`standard` 与 `eink` source set **只有 `res/`，没有任何 flavor Java/Kotlin**。
- 真正生效的差异只有两条：`BuildConfig.IS_EINK` 条件参数 + Gradle `resValue("string", "app_name", ...)`。

| flavor | applicationId | app_name（`resValue`） | `BuildConfig.FLAVOR_TYPE` | `BuildConfig.IS_EINK` |
| --- | --- | --- | --- | --- |
| `standard` | `com.i.miniread` | `MiniRead` | `"standard"` | `false` |
| `eink` | `com.i.miniread.eink`（`applicationIdSuffix = ".eink"`） | `MiniRead E-Ink` | `"eink"` | `true` |

两者 applicationId 不同，可同机共存、数据独立；Manifest 的 label 只引用 `@string/app_name`，主 `strings.xml` 不含 `app_name`。

## 2. Source set 与资源现状

```text
app/src/
├── main/          # 41 个 .kt + res/（values 与 values-zh 各 183 个 string key，逐字一致）+ assets/
├── standard/      # 仅 res/（values、values-zh 的 strings 均为 0 key；colors.xml 为空）
└── eink/          # 仅 res/（values、values-zh 的 strings 均为 0 key；colors.xml 4 个 eink_* 颜色全仓 0 引用）
```

- 资源覆盖机制本身由 Gradle 提供（同名资源按 flavor 覆盖 main），但**当前没有实际非空覆盖项**；不要照抄旧文档里已删除的 flavor 资源前缀、E-Ink 配置工具类和示例文件（删除记录见 [../AGENTS.md](../AGENTS.md) 与 [CHANGELOG.md](../CHANGELOG.md)）。
- 新增用户可见文案放 `app/src/main/res/values/strings.xml`（英文）与 `values-zh/strings.xml`（中文），key 逐字一致；**禁止 Kotlin 硬编码文案，也不要定义 `app_name`**。
- `app/src/main/assets/` 只有 `custom.css`、`customdark.css`、`normalize.css`、`tablet_styles.css`、`template.html` 五个文件；`assets/fonts/` 与 `magick.css` 已删除，由 `AssetPackagingGuardTest` 反向守卫。

## 3. 运行期差异：`BuildConfig.IS_EINK`

项目**无 DI、无工厂/策略接口、无 flavor 专属 Kotlin 实现**；差异走 `val eink = BuildConfig.IS_EINK` 条件参数与主题分派，不用运行时反射，也不要按 `BuildConfig.FLAVOR_TYPE` 字符串分支。

现行差异落点：

| 位置 | standard | E-Ink |
| --- | --- | --- |
| `ui/theme/Theme.kt` | M3 主题；Android 12+ 动态颜色、深色模式 | 恒用 `EInkLightColorScheme`，忽略动态颜色与深色；允许 `DarkGray` / `Gray` 次层级 |
| `ui/MiniCard.kt` | M3 token 卡片 | 白底 + 2dp 黑框，形状沿用 `MaterialTheme.shapes.medium`（非直角），列表卡片双形态唯一实现 |
| `MainActivity.BottomNavigationBar` | M3 底栏 | 48dp、白底、隐藏标签、20dp 图标 |
| `ui/adaptive/NavigationRail.kt` | M3 侧栏 | 白底、20dp 图标、无标签 |
| `ui/ArticleDetailScreen.kt` `ArticleActionsBar` | 6 键 | 7 键（含 收藏/已读/未读 拆键），48dp + `tonalElevation = 0.dp` |
| `ui/MinireadSnackbarHost.kt` | `surfaceVariant` / `onSurfaceVariant` | 自绘白底黑字 + 2dp 黑框直角、零 elevation |
| `ui/ReaderTypographyPanel.kt`、隐藏设置/帮助页 | M3 控件与样式 | 只换黑白高对比样式（关键控件多为直角 2dp 框，卡片/弹窗保留既有圆角），不重排结构与间距 |
| `MainActivity.onKeyDown` | 无音量键翻页 | 音量键翻页（读取 `activeWebView`，仅 `ACTION_DOWN` / `repeatCount == 0`） |

**动画口径**：关键阅读、排版与设置控件刻意避免动画（残影），但生产代码**没有全局禁用所有动画**，也没有 `snap()` / `spring()` 调用；唯一显式 Compose 动画是 `EntryListScreen.EntryItem` 滑删背景的无 flavor 分支 `fadeIn/fadeOut(tween(300))`，`SnackbarHost` 宿主淡入淡出也仍在。

## 4. 开发与测试

- 新功能优先放 `app/src/main/`，以 `BuildConfig.IS_EINK` 条件参数处理差异；E-Ink 只换样式、不重排。
- 双 flavor 都需验证：

```bash
./gradlew assembleStandardDebug assembleEinkDebug
./gradlew testStandardDebugUnitTest testEinkDebugUnitTest
```

纯 JVM 单测在 `app/src/test/`，UI 冒烟在 `app/src/androidTest/`（当前例数见 [../AGENTS.md](../AGENTS.md) §0.2／§3；命令见 [QUICK_BUILD_REFERENCE.md](QUICK_BUILD_REFERENCE.md)）。

- 发布 APK 由 `release.yml` 产出并重命名：`MiniRead-standard-<tag>.apk` / `MiniRead-eink-<tag>.apk`（`<tag>` 为 `v*` 标签，如 `v1.4.1`）。版本同步与 tag 流程见 [../.agents/skills/miniread-release/SKILL.md](../.agents/skills/miniread-release/SKILL.md)。

## 5. 常见问题

**Q：怎么判断当前 flavor？** 用 `BuildConfig.IS_EINK`；`BuildConfig.FLAVOR_TYPE` 可用于日志，不作为实现分支。

**Q：怎么改应用名？** 改 `app/build.gradle.kts` 对应 flavor 的 `resValue("string", "app_name", ...)`，不要写进 `strings.xml`。

**Q：E-Ink 已接入厂商全刷/局刷吗？** 没有。ONYX / 博阅等厂商 SDK 从未接入，原 `EInkUtils.refreshScreen()` 空实现已于 2026-12-01 随 issue #32 删除；相关记录见 [../TECH_DEBT.md](../TECH_DEBT.md)。
