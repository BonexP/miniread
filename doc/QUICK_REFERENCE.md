# 代码与配置速查

> **L2 参考**（2026-12-23 按 `b5cff60` / `v1.4.1` 源码重写）。只收录当前有效符号、路径、配置与命令片段；硬约束见 [AGENTS.md](../AGENTS.md)，完整论证见 [KNOWN_PITFALLS.md](./KNOWN_PITFALLS.md)，架构与数据流见 [TECHNICAL_SUMMARY.md](./TECHNICAL_SUMMARY.md)，构建命令见 [QUICK_BUILD_REFERENCE.md](./QUICK_BUILD_REFERENCE.md)，版本与变体细节见 [BUILD_FLAVORS_GUIDE.md](./BUILD_FLAVORS_GUIDE.md)。定位用文件 + 符号名，**不含行号**。

## 事实真源

| 项 | 当前值 | 真源 |
| --- | --- | --- |
| 版本 | `1.4.1 / 141`；仅 debug `-debug` | `app/build.gradle.kts` 的 `appVersionName` / `appVersionCode` / `debugVersionSuffix` |
| `standard` | `com.i.miniread`、`IS_EINK=false`、`FLAVOR_TYPE="standard"`、`app_name=MiniRead` | `app/build.gradle.kts` 的 `productFlavors` |
| `eink` | `com.i.miniread.eink`（`applicationIdSuffix=".eink"`）、`IS_EINK=true`、`FLAVOR_TYPE="eink"`、`app_name=MiniRead E-Ink` | 同上；两 flavor 可同机共存 |
| flavor 差异 | 运行期 `BuildConfig.IS_EINK`；编译期 `resValue app_name` + 同名资源替换 | `app/src/standard/`、`app/src/eink/` **只有 `res/`**，无 flavor Kotlin；两处 `values/strings.xml` 为空 |
| 源码/测试 | main 41 `.kt`；纯 JVM 单测 19 文件 284 `@Test`；UI 冒烟 5 例 | `app/src/main/java`、`app/src/test`、`app/src/androidTest` |

## 路径速查

| 路径 | 内容 |
| --- | --- |
| `app/src/main/java/com/i/miniread/MainActivity.kt` | `MainActivity`、`MainContent`、`Screen`、`BottomNavigationBar` |
| `app/src/main/java/com/i/miniread/network/MinifluxApi.kt` | `MinifluxApi`、`RetrofitInstance`、`Feed`、`Entry`、`Category`、`EntriesResponse` |
| `app/src/main/java/com/i/miniread/viewmodel/MinifluxViewModel.kt` | 唯一 ViewModel、LiveData 状态、`readingPositions` |
| `app/src/main/java/com/i/miniread/ui/` | 9 个 `*Screen.kt` + `FeedWhitelistPicker`、`MiniCard`、`MinireadSnackbarHost`、`ReaderTypographyPanel`、`SettingsHelpContent` |
| `app/src/main/java/com/i/miniread/ui/adaptive/` | `AdaptiveLayoutHelper`、`AppNavigationRail` |
| `app/src/main/java/com/i/miniread/ui/theme/` | `MinireadTheme`、`EInkLightColorScheme`、`Color.kt`、`Type.kt` |
| `app/src/main/java/com/i/miniread/util/` | 18 个存储门面与纯逻辑文件（见下表） |
| `app/src/main/assets/` | `template.html`、`normalize.css`、`custom.css`、`customdark.css`、`tablet_styles.css` |
| `app/src/main/res/xml/` | `network_security_config.xml`、`backup_rules.xml`、`data_extraction_rules.xml`、`preferences.xml` |
| `app/src/test/java/com/i/miniread/` | `AssetPackagingGuardTest`、`network/GsonParsingTest`、`util/*Test`（纯 JVM） |
| `app/src/androidTest/java/com/i/miniread/ui/ListItemSmokeTest.kt` | 5 例 UI 冒烟（仅 `CategoryItem` 测点击） |

## 有效符号速查

| 主题 | 文件 → 符号 |
| --- | --- |
| 启动与网络 | `MainActivity.kt` → `MainContent`；`util/ServerUrl.kt` → `ServerUrl.normalize`；`network/MinifluxApi.kt` → `RetrofitInstance.initialize` / `api`、`MinifluxApi`；`viewmodel/MinifluxViewModel.kt` → `setAuthToken` / `saveReadingPosition` / `getReadingPosition` |
| 存储与 token | `util/DataStoreManager.kt` → `init` / `getBaseUrl` / `setBaseUrl` / `getApiToken` / `setApiToken` / `getFeedOrder` / `saveFeedOrder` / `getInterceptionRaw` / `saveInterceptionRaw` / `getReaderTypography` / `getReaderTypographyFlow` / `saveReaderTypography` / `clearAll`；`util/SecureTokenStore.kt` → `get` / `set` / `clear` / `PREFS_FILE_NAME`；`util/InterceptionRuntime.kt` → `settings` / `baseUrl` / `load` / `refreshBaseUrl` / `save` / `reset` / `isInterceptionActiveFor` |
| 导航与主题 | `MainActivity.kt` → `Screen` / `MainContent` / `setActiveWebView`；`ui/adaptive/AdaptiveLayout.kt` → `AdaptiveLayoutHelper.shouldUseNavigationRail`；`ui/adaptive/NavigationRail.kt` → `AppNavigationRail`；`ui/theme/Theme.kt` → `MinireadTheme` / `EInkLightColorScheme` |
| 阅读页 | `ui/ArticleDetailScreen.kt` → `ArticleDetailScreen` / `ArticleWebView` / `ArticleActionsBar` / `TypographyOverlay` / `loadHtmlContentAsync` / `themeCssFor` / `readAssetFile` / `applyThemeCss` / `applyTypoCss` / `interceptWebRequest` / `measureScrollSnapshot`；`util/ArticleHtml.kt` → `ArticleHtml.buildContent` / `escapeHtml` / `formatPublishedAt` |
| 排版 | `util/ReaderTypography.kt` → `ReaderTypography`（`buildCss`、`FONT_SCALES`、`WIDTH_PERCENT`、`WIDTH_STEP_ORDER`、`BASE_TEXT_ZOOM`、`UNSET`、`textZoomFor`、`DEFAULT`）、`ReaderTypographyRaw`、`ReaderTypographyCodec`（`decode` / `encode`）；`ui/ReaderTypographyPanel.kt` → `ReaderTypographyPanel` |
| 主题与位置 | `util/ReaderTheme.kt` → `ReaderThemeResolver.isDarkMode`；`util/ReadingPosition.kt` → `ScrollSnapshot`、`ReadingPositionResolver.resolve` / `needsRestoreAfterLayoutChange`、`ReadingPositionPolicy.isPageLoadEvent` / `isFirstTypographyApplication` / `shouldSaveScrollSnapshot` |
| 定向拦截 | `util/InterceptionConfig.kt` → `InterceptionConfig.matchesBaseUrl` / `matchesAnyBaseUrl` / `refererFor` / `DEFAULT_*`；`util/InterceptionSettings.kt` → `InterceptionRawConfig`、`InterceptionSettings`（`isActive`、`EMPTY`）、`InterceptionSettingsCodec`（`splitEntries` / `parse` / `format`）；`util/DomainHelper.kt` → `DomainHelper.isTargetDomain`；`util/InterceptMime.kt` → `InterceptMime.resolveInterceptMimeType` / `resolveInterceptEncoding`；`util/InterceptionDiagnostics.kt` → `InterceptionDiagnosticsAnalyzer`、`DiagnosticField`、`IssueCode`、`InactiveReason`；`util/InterceptionClipboardFormat.kt`、`util/InterceptionExamples.kt`、`util/FeedSelection.kt` |
| 其他纯逻辑 | `util/FeedSorter.kt`、`util/TimeWindow.kt`、`util/ServerUrl.kt`、`util/InterceptMime.kt` |

## 有效配置与代码骨架

```kotlin
// flavor 差异：只用 BuildConfig，不判断字符串、不引入 flavor 专属 Kotlin
val eink = BuildConfig.IS_EINK
val isDarkTheme = ReaderThemeResolver.isDarkMode(
    isEink = eink,
    systemNightMode = (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
)
```

```kotlin
// 启动初始化顺序（MainContent 的单一 LaunchedEffect(Unit)）
ServerUrl.normalize(savedBaseUrl)      // null → 留登录页
RetrofitInstance.initialize(normalized) // 幂等
viewModel.setAuthToken(savedToken)
viewModel.fetchFeeds(); viewModel.fetchCategories()
InterceptionRuntime.load()
```

```kotlin
// 排版：字号走 textZoom，尺寸走就地替换 #miniread-typo-css
webView.settings.textZoom = ReaderTypography.textZoomFor(typography.fontScale)
applyTypoCss(webView, typography.buildCss())
// 行宽：WIDTH_PERCENT = [0, 55, 70, 85]；UI 展示序 WIDTH_STEP_ORDER = [1, 2, 3, 0]
```

```kotlin
// 单一 NavHost：if 只切换 AppNavigationRail，绝不复制 NavHost
Row(Modifier.fillMaxSize().padding(innerPadding)) {
    if (useNavigationRail) AppNavigationRail(navController = navController)
    Surface(Modifier.weight(1f).fillMaxHeight()) {
        NavHost(navController = navController, startDestination = Screen.TodayEntryList.route) { /* ... */ }
    }
}
```

```html
<!-- app/src/main/assets/template.html：占位符与热更新 id -->
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="script-src 'none'">
<style>html { font-size: 6.4px; }</style>
<style>$normalize_css</style>
<style id="miniread-theme-css">$custom_css</style>
<style id="miniread-tablet-css">$tablet_css</style>
<style id="miniread-typo-css">$typo_css</style>
<body>$content</body>
```

```kotlin
// 恢复 Effect 的 key 只能是 pageLoadTick 与 sizeSignature；
// 排版 Effect 的 key 是 pageLoadTick 与 typography，二者互不掺入
LaunchedEffect(pageLoadTick, sizeSignature) { /* ReadingPositionPolicy + ReadingPositionResolver */ }
LaunchedEffect(pageLoadTick, typography) { /* textZoom + applyTypoCss + 重锚 */ }
```

## 命令片段

```bash
./gradlew testStandardDebugUnitTest testEinkDebugUnitTest
./gradlew connectedStandardDebugAndroidTest   # 需 ~/.android/debug.keystore
```

完整构建、lint、release 验证与发布命令见 [QUICK_BUILD_REFERENCE.md](./QUICK_BUILD_REFERENCE.md)；发布红线与签名闸门见 [BUILD_GUIDE.md](./BUILD_GUIDE.md)。

## 已不存在 / 勿再引用

- `standard` / `eink` 的 `eink/EInkConfig.kt`、`EInkUtils.kt`，以及 `example/FlavorUsageExample.kt`。
- `flavor_*` 资源、`R.color.flavor_primary`、`R.string.flavor_description`；`eink_*` 4 个颜色仅存在于 `app/src/eink/res/values/colors.xml`，当前零消费。
- `assets/fonts/` 与 `assets/magick.css` 已删除（由 `AssetPackagingGuardTest` 反向守卫）；`androidResources.ignoreAssetsPatterns` 当前不存在，仅由 `app/build.gradle.kts` 静态核对，不受该测试守卫。
- `AdaptiveLayoutHelper.isTablet` / `isLandscape` / `getContentMaxWidth` / `shouldUseTwoPane`、`TypographyDockHandle`、旧比例分支、`clearReadingPosition`、`FeedListViewModel`、`deleteFeed(Long)`、两个已删 DataStore Flow。
- `ExampleUnitTest.kt` / `ExampleInstrumentedTest.kt` 与虚构的 flavor 专属依赖（`standardImplementation` / `einkImplementation`）。

## 权威归属

| 主题 | 权威文档 |
| --- | --- |
| 唯一开发指令、硬约束、红线 | [AGENTS.md](../AGENTS.md) |
| 红线论证、回归点与实测数据 | [KNOWN_PITFALLS.md](./KNOWN_PITFALLS.md) |
| 架构、数据流、关键机制 | [TECHNICAL_SUMMARY.md](./TECHNICAL_SUMMARY.md) |
| 构建命令、签名、CI、发布流程 | [QUICK_BUILD_REFERENCE.md](./QUICK_BUILD_REFERENCE.md)、[BUILD_GUIDE.md](./BUILD_GUIDE.md) |
| 双 flavor 资源与 BuildConfig 差异 | [BUILD_FLAVORS_GUIDE.md](./BUILD_FLAVORS_GUIDE.md) |
| 平板/E-Ink 视觉差异与排版面板 | [TABLET_ADAPTATION.md](./TABLET_ADAPTATION.md)、[UI_DIFFERENCES.md](./UI_DIFFERENCES.md) |
| 文档地图与层级 | [doc/README.md](./README.md) |
