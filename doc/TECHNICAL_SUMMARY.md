# 技术总结：架构与关键机制

> **L2 参考**（2026-12-23 按 `b5cff60` / `v1.4.1` 源码重写）。硬约束与红线以 [AGENTS.md](../AGENTS.md) 为准，完整论证见 [KNOWN_PITFALLS.md](./KNOWN_PITFALLS.md)，构建与发布命令以 [QUICK_BUILD_REFERENCE.md](./QUICK_BUILD_REFERENCE.md) 为准，符号速查见 [QUICK_REFERENCE.md](./QUICK_REFERENCE.md)。代码定位统一用**文件路径 + 符号名**，不写行号。

## 1. 项目形态

MiniRead 是 Miniflux 的 Android 阅读客户端，**单模块 `:app`**，采用 **Jetpack Compose + MVVM**：`MinifluxViewModel` 直接调用 `RetrofitInstance.api`，**无 DI 框架、无 Repository 层**。

| 主题 | 当前事实 |
| --- | --- |
| 版本 | `app/build.gradle.kts` 的 `appVersionName` / `appVersionCode` 为 **1.4.1 / 141**；仅 debug 有 `debugVersionSuffix = "-debug"`，release 无后缀 |
| SDK / 工具链 | namespace `com.i.miniread`，minSdk 25 / targetSdk 34 / compileSdk 34；Java 与 `jvmTarget` 1.8；AGP 8.4.0、Kotlin 1.9.10、Gradle wrapper 8.6、Compose BOM `2024.02.00`、`kotlinCompilerExtensionVersion = "1.5.3"`；无 KSP、无 `ignoreAssetsPatterns` |
| 主要依赖 | Retrofit 2.11.0 + converter-gson + OkHttp / logging-interceptor 4.12.0；DataStore Preferences 1.0.0；security-crypto `1.1.0-alpha06`（EncryptedSharedPreferences）；navigation-compose 2.7.7；material-icons-extended（版本由 Compose BOM 托管，无 version 字段）；material3-window-size-class 1.2.1。`androidx.preference-ktx` 仍在依赖中，仅服务无入口的 `SettingsFragment.kt` |
| 双 flavor | `standard`：`com.i.miniread`、`FLAVOR_TYPE="standard"`、`IS_EINK=false`、`resValue app_name = "MiniRead"`；`eink`：`applicationIdSuffix=".eink"` → `com.i.miniread.eink`、`FLAVOR_TYPE="eink"`、`IS_EINK=true`、`resValue app_name = "MiniRead E-Ink"`；可同机共存。两个 flavor source set **只有 `res/`**，没有 flavor Kotlin/Java；运行期差异靠 `BuildConfig.IS_EINK` 条件参数，编译期靠同名资源替换，详见 [BUILD_FLAVORS_GUIDE.md](./BUILD_FLAVORS_GUIDE.md) |
| 签名 | release 开启 R8（`isMinifyEnabled` + `isShrinkResources`），仅当 `KEYSTORE_FILE` 非空且文件存在（`hasReleaseKeystore`）时使用 release 签名，否则回退 debug 签名供本地回归；正式发布由 [release.yml](../.github/workflows/release.yml) 的签名闸门保证，详见 [BUILD_GUIDE.md](./BUILD_GUIDE.md) |

## 2. 源码与测试地图

`app/src/main/java/com/i/miniread/` 共 **41 个 `.kt`**：

| 位置 | 数量 / 职责 |
| --- | --- |
| 根包 | 2：`MainActivity.kt`（Compose 宿主、启动初始化、单一 NavHost、E-Ink 音量键翻页）；`SettingsFragment.kt`（历史遗留 `PreferenceFragmentCompat`，当前无入口，见 [KNOWN_PITFALLS.md](./KNOWN_PITFALLS.md)） |
| `network/` | 1：`MinifluxApi.kt`（接口 + 数据类 + `RetrofitInstance`） |
| `viewmodel/` | 1：`MinifluxViewModel.kt`（唯一 ViewModel） |
| `ui/` | 14：9 个 Screen（`LoginScreen`、`FeedListScreen`、`CategoryListScreen`、`EntryListScreen`、`TodayEntryListScreen`、`SubFeedScreen`、`ArticleDetailScreen`、`HiddenSettingsScreen`、`SettingsHelpScreen`）+ 5 个辅助（`FeedWhitelistPicker`、`MiniCard`、`MinireadSnackbarHost`、`ReaderTypographyPanel`、`SettingsHelpContent`） |
| `ui/adaptive/` | 2：`AdaptiveLayout.kt`（`AdaptiveLayoutHelper.shouldUseNavigationRail`）、`NavigationRail.kt`（`AppNavigationRail`） |
| `ui/theme/` | 3：`Color.kt`、`Theme.kt`（`MinireadTheme` / `EInkLightColorScheme`）、`Type.kt` |
| `util/` | 18：存储门面与纯逻辑，见下文各节 |

其他关键路径：`app/src/main/assets/` 只有 `template.html`、`normalize.css`、`custom.css`、`customdark.css`、`tablet_styles.css`；`app/src/main/res/xml/` 含 `network_security_config.xml`（允许明文流量）、`backup_rules.xml`、`data_extraction_rules.xml`、`preferences.xml`；`app/proguard-rules.pro` 为混淆规则。

## 3. 启动与网络数据流

1. `MainActivity.onCreate` 调用 `DataStoreManager.init(this)` 后进入 `setContent { MinireadTheme { MainContent(viewModel) } }`，`viewModel` 由 `by viewModels()` 创建。
2. `MainContent` 的**单一** `LaunchedEffect(Unit)` 完成启动初始化：读 `getBaseUrl()` / `getApiToken()` → `ServerUrl.normalize` 规范化（必要时写回）→ `RetrofitInstance.initialize(normalized)` → `viewModel.setAuthToken(savedToken)` + `fetchFeeds()` + `fetchCategories()` → `InterceptionRuntime.load()` → 翻转 `isLoggedIn`。读取期间保持空白，避免闪登录页；任一环节失败则留在登录页。
3. `LoginScreen` 回调协程先规范化地址，再依次 `setBaseUrl`、`setApiToken`、`RetrofitInstance.initialize`、`InterceptionRuntime.refreshBaseUrl`；全部成功后才设置 token、拉数据、切登录态。
4. `RetrofitInstance.initialize` 幂等：相同规范化地址不重建 Retrofit / GsonConverterFactory；`HttpLoggingInterceptor` 仅在 `BuildConfig.DEBUG` 为 `BASIC`，否则 `NONE`；`api` 未初始化时抛错。
5. `MinifluxApi` 接口与数据类（`Feed`、`Entry`、`Category`、`EntriesResponse`、`FeedCreationRequest`、`EntryAndStatus`、`FeedCountersResponse`）同文件，所有 `v1/...` 接口显式传 `@Header("X-Auth-Token")`；`deleteFeed` 只有 `Int` 重载。
6. `MinifluxViewModel` 通过 `LiveData` 暴露 `feeds`、`entries`、`categories`、`selectedEntry`、`selectedEntryFeeds`、`articleError`、`categoryUnreadCounts` 与 `feedUnreadCounts`；`currentEntryList` 是私有 `mutableStateListOf<Entry>()`（`SnapshotStateList`，不对外暴露），供上一篇/下一篇定位；`entriesRequestSeq` 丢弃过期列表响应；`readingPositions` 是内存 `LinkedHashMap` LRU（上限 `MAX_TRACKED_READING_POSITIONS = 50`），刻意不用可观察容器，避免高频滚动触发重组。

## 4. 存储与 token

- **`DataStoreManager` 是唯一门面，公开函数签名不可改**。DataStore 名为 `miniread_settings`，key 分组：`base_url`、`feed_order`（Gson JSON `Map<Int, Int>`）、4 个 `intercept_*`、`6 个 typo_*`，以及兼容旧明文 token 的遗留 `api_token` key。
- **`SecureTokenStore`** 用 `MasterKey`（`AES256_GCM`）+ `EncryptedSharedPreferences`（`miniread_secure_prefs`，key `AES256_SIV` / value `AES256_GCM`）加密保存 token。公开 `get` / `set` / `clear`：`set` 用 `commit()` 同步落盘，失败抛异常；`get` 失败返回空串，调用方降级未登录。
- `DataStoreManager.setApiToken` 先写加密存储，再 best-effort 删除旧明文；`getApiToken` 优先加密值，空时把旧明文迁移到加密存储，成功后才删明文，删除失败留待下次重试。`clearAll()` 清空 DataStore 并调 `SecureTokenStore.clear`。
- **`InterceptionRuntime`** 把 `base_url` 与 4 个拦截 key 读成内存 `StateFlow` 快照（`settings`、`baseUrl`），提供 `load`、`refreshBaseUrl`、`save`、`reset`、`currentSettings`、`currentBaseUrl`、`isInterceptionActiveFor`；Compose 与 WebView 回调直接读快照，不在组合期 `runBlocking` 读盘。

## 5. 导航与页面结构

- `MainActivity.kt` 的 `sealed class Screen` 定义 8 个路由：`Feeds`、`Categories`、`EntryList`、`ArticleDetail`、`TodayEntryList`、`SubFeedScreen`、`HiddenSettings`、`SettingsHelp`；`NavHost` 的 `startDestination = Screen.TodayEntryList.route`。
- **单一 NavHost**：调用位置恒定为 `Row → (可选 AppNavigationRail) → Surface → NavHost`；`if (useNavigationRail)` 只切换侧栏，不复制 NavHost，避免旋转重建内容子树。`AdaptiveLayoutHelper.shouldUseNavigationRail(windowSizeClass)` 在 `WindowWidthSizeClass.Medium` 及以上返回 true，`windowSizeClass` 在 `MainContent` 内通过 `calculateWindowSizeClass` 实时重算。`AndroidManifest.xml` 为 `MainActivity` 声明 `configChanges`（含 `orientation|screenSize|screenLayout|smallestScreenSize|density|uiMode`），旋转/分屏/深色切换不重建 Activity。
- 主 `Scaffold` 的 `CenterAlignedTopAppBar`：标题连点 7 次进 `HiddenSettings`；`Aa` 排版入口仅阅读页显示，状态 `showTypographyPanel` 用 `rememberSaveable` 提升到 `MainContent`；刷新 action 按当前路由分发到对应 ViewModel 方法；隐藏设置页/帮助页自带 AppBar 时主顶栏让位并置 `contentWindowInsets = WindowInsets(0)`。`BottomNavigationBar`（3 个大 tab）在手机且非阅读/隐藏设置/帮助页显示，E-Ink 48dp 白底、无文字标签、20dp 图标。
- `HiddenSettingsScreen` 集中配置定向拦截（编辑态 `rememberSaveable`）：`FeedWhitelistPicker` 多选订阅源、`SettingsHelpScreen` + `SettingsHelpContent` 站内帮助、`InterceptionDiagnosticsAnalyzer` 输入诊断、剪贴板 4 行格式与恢复默认。`MinireadSnackbarHost` 是全应用统一提示条（`ui/MinireadSnackbarHost.kt`）。
- E-Ink 音量键翻页：`ArticleWebView` 通过 `DisposableEffect` 调 `MainActivity.setActiveWebView` 登记/解登记；`MainActivity.onKeyDown` 在 `BuildConfig.IS_EINK` 且首次 `ACTION_DOWN` 时上滚 500px / 下滚 800px，未登记则保持系统默认行为。

## 6. 阅读页：WebView、HTML/CSS、主题与排版

### 6.1 HTML 组装与注入

- `ArticleHtml.buildContent` 生成正文片段：标题与订阅源名经 `escapeHtml` 转义，发布时间用 `formatPublishedAt`（`java.text.SimpleDateFormat`，minSdk 25 未启用 desugaring，不用 `java.time`）按设备时区格式化，Miniflux 正文 HTML 原样透传。`ArticleDetailScreen` 用 `remember(entry.title, entry.content, feedTitle, entry.published_at)` 缓存，不含 `starred` 或整个 `entry`，避免收藏 toggle 重载页面。
- `loadHtmlContentAsync`（`Dispatchers.IO` + 进程级缓存 `cachedNormalizeCss` / `cachedThemeCssLight` / `cachedThemeCssDark` / `cachedTabletCss` / `cachedHtmlTemplate`）把内容填入 `template.html` 的 `$normalize_css`、`$custom_css`、`$tablet_css`、`$typo_css`（首次为空）、`$content`。
- `template.html` 保留响应式 `<meta name="viewport">`、`html { font-size: 6.4px; }` 与 `<meta http-equiv="Content-Security-Policy" content="script-src 'none'">`；`tablet_styles.css` **无条件注入**，生效与否则由带高度守卫的媒体查询决定。四个 `<style>` 槽位中 `miniread-theme-css` 与 `miniread-typo-css` 是运行期就地刷新入口，改动 id 会破坏热更新。
- `ArticleWebView` 的 `loadDataWithBaseURL` **只在 `LaunchedEffect(htmlContent)`** 中执行；`WebSettings` 开 `javaScriptEnabled`、`domStorageEnabled`、`LOAD_NO_CACHE`、`textZoom = 125`，E-Ink 隐藏垂直滚动条并强化焦点；`shouldOverrideUrlLoading` 仅把 `http/https` 交给外部浏览器；`onPageFinished` 自增 `pageLoadTick`，500ms 后短篇自动标已读并 force 补记位置；滚动到底 debounce 500ms 标已读，程序化滚动期间由 `scrollGuardUntil` 抑制误判；`AndroidView.onRelease` 先 force 录位置再 `destroy()`。

### 6.2 主题判定

`ReaderThemeResolver.isDarkMode(isEink, systemNightMode)`（E-Ink 恒浅色、standard 跟随系统）是**唯一判据**，两处调用点必须一致：`loadHtmlContentAsync` 首次注入，与 `ArticleWebView` 的 `LaunchedEffect(pageLoadTick, isDarkTheme)` 运行期刷新。`themeCssFor(context, isDarkMode)` 分别缓存 `custom.css` / `customdark.css`；切换时 `applyThemeCss` 通过 `evaluateJavascript` 只替换 `#miniread-theme-css` 的 `textContent`，不重载页面。Compose 侧 `MinireadTheme` 对 E-Ink 恒用 `EInkLightColorScheme`。两份主题 CSS 均不含 `prefers-color-scheme`，避免与 Kotlin 判据形成第二开关。

### 6.3 排版配置与 CSS 生成

- 六个 `typo_*` key 由 `DataStoreManager.getReaderTypographyFlow` / `getReaderTypography` / `saveReaderTypography` 读写；`ReaderTypographyCodec.decode/encode` 负责宽容解析与 clamp，脏值回落 `ReaderTypography.DEFAULT`。
- `ReaderTypography`（纯逻辑）生成 `buildCss()`：只写尺寸、不写颜色，位于主题表/平板表之后；行宽用 `max-width` + `margin:0 auto`，`WIDTH_PERCENT = [0, 55, 70, 85]`，UI 展示序 `WIDTH_STEP_ORDER = [1, 2, 3, 0]`（窄/中/宽/全宽）；`UNSET = -1f` 表示跟随样式表默认；字号用 `FONT_SCALES = [85, 100, 120, 150]` 经 `textZoomFor` 换算 `WebSettings.textZoom`（`BASE_TEXT_ZOOM = 125`），统一覆盖手机 rem 与平板 px 两套字号模型。
- `LaunchedEffect(pageLoadTick, typography)` 区分首次应用与用户调节：调节时先取改动前快照 → 设 `textZoom` 与 `applyTypoCss` 替换 `#miniread-typo-css` → `delay(SCROLL_LAYOUT_SETTLE_DELAY_MS)` → `ReadingPositionResolver.resolve` → `scrollTo` 一次并归一化落盘 + `scrollGuardUntil`。
- `TypographyOverlay` 是 `ArticleDetailScreen` 正文 `Box` 的**尾兄弟节点**（`ArticleWebView` 始终在 slot 0），统一 `TopEnd` 锚定、`widthIn(max = 560.dp.coerceAtMost(maxWidth))` + `heightIn(max = maxHeight)`，瞬切无动画、无 scrim；吞透传的 `pointerInput` 只在 `PointerEventPass.Final` 消费未消费事件。浮层开合不改 WebView 测量尺寸，也不进入恢复 Effect 的 key。面板六段由 `ui/ReaderTypographyPanel.kt` 渲染（步进器 + 两档 Switch），详见 [UI_DIFFERENCES.md](./UI_DIFFERENCES.md) 与 [TABLET_ADAPTATION.md](./TABLET_ADAPTATION.md)。

### 6.4 阅读位置保存与恢复

- `ScrollSnapshot(scrollY, contentHeight, viewportHeight)` 三者同为 **view px**，`measureScrollSnapshot` 的 `contentHeight` **不乘 scale**（与滚到底判定的 `contentHeight * scale` 并存，改一处须同步另一处）。
- 写入：`recordScrollPosition` 按位移/时间节流，`ReadingPositionPolicy.shouldSaveScrollSnapshot` 过滤无效尺寸，且 **force 路径禁止用 `scrollY <= 0` 覆盖已保存位置**；存到 `MinifluxViewModel.readingPositions`（进程内 LRU 50 篇）。
- 恢复：`LaunchedEffect(pageLoadTick, sizeSignature)` 的 **key 只能是这两个**（`sizeSignature` 取 `LocalConfiguration` 的 `screenWidthDp/screenHeightDp`）。`ReadingPositionPolicy.isPageLoadEvent` 区分真加载与纯布局变化：纯布局变化先 `ReadingPositionResolver.needsRestoreAfterLayoutChange`（文档比例偏差）判断原生落点，正确则**绝不 `scrollTo`**；否则 `ReadingPositionResolver.resolve`（贴底吸附 + 文档相对比例），等布局稳定后 `scrollTo` 一次并归一化落盘。绝不把 `content` / `savedPosition` / `typography` / `showTypographyPanel` 加入恢复 Effect 的 key。

## 7. 定向拦截

- **配置**：隐藏设置页编辑 `intercept_enabled`、`intercept_target_domains`、`intercept_feed_ids`、`intercept_referer_rules` → `DataStoreManager.saveInterceptionRaw` → `InterceptionRuntime.save`。`InterceptionSettingsCodec` 用 `[,\n;]+` 切分，Referer 规则文本为 `pattern=>referer`（保序）；`InterceptionConfig` 默认值全中性（关闭/空），`matchesBaseUrl` 含非空白保护（空串会让 `contains` 恒真），`refererFor` 按序取首个命中；`InterceptionSettings.isActive` 与 `InterceptionRuntime.isInterceptionActiveFor` 口径一致（总开关 + 域名命中 + feedId 在白名单）。`InterceptionDiagnosticsAnalyzer`、`InterceptionClipboardFormat`（固定 4 行 `key=value`）、`InterceptionExamples`（无硬编码地址）、`FeedSelection` 支撑诊断与备份。
- **生效**：`ArticleWebView.shouldInterceptRequest` 读 `InterceptionRuntime.settings` / `baseUrl` 与 `latestFeedId`（`rememberUpdatedState` 保证闭包读到最新值），`DomainHelper.isTargetDomain && feedId in settings.feedIds` 时调用 `interceptWebRequest`。非 `http(s)` scheme 直接交回 WebView；命中 `InterceptionConfig.refererFor` 才附加 `Referer` 头；复用 `interceptionHttpClient`（10s connect / 15s read），`InterceptMime.resolveInterceptMimeType` / `resolveInterceptEncoding` 决定 MIME 与字符集（二进制为 `null`），`ResponseClosingInputStream` 在关闭时归还 OkHttp 连接；异常、非 2xx、空 body 均返回 `null` 回退默认加载。诊断日志 tag 为 `InterceptWeb`。改动拦截逻辑必须回归图片加载。

## 8. 测试与 CI 事实

- **纯 JVM 单测**：`app/src/test/` 共 **19 个文件 / 284 个 `@Test`**，禁用 `android.*` 与 Robolectric。覆盖 `network/GsonParsingTest`、根包 `AssetPackagingGuardTest`（守卫注入式 CSS 无 `@font-face`、已删字体资源不复现），以及 `util/` 中 `ServerUrl`、`ArticleHtml`、`ReaderTypography`、`ReaderThemeResolver`、`ReadingPositionResolver`、`ReadingPositionPolicy`、全部 `Interception*`、`DomainHelper`、`InterceptMime`、`FeedSorter`、`FeedSelection`、`TimeWindow` 等纯逻辑。两 flavor 都跑 `testStandardDebugUnitTest` 与 `testEinkDebugUnitTest`。
- **UI 冒烟测试**：`app/src/androidTest/java/com/i/miniread/ui/ListItemSmokeTest.kt` 共 **5 例**，用 `createComposeRule()` 而非拉起 `MainActivity`：仅 `CategoryItem` 测了渲染 + 点击回调，`FeedItem` / `EntryItem` 只测标题渲染，另两例测 `ReaderTypographyPanel` 六段语义存在与 `+/−` 字形各 4 个。断言用 `context.getString(R.string.xxx)` 且不对面板用 `assertIsDisplayed()`。运行 `connectedStandardDebugAndroidTest` 需要 `~/.android/debug.keystore`。
- **CI**：[build.yml](../.github/workflows/build.yml) 在 push/PR 到 `main`、`develop` 跑双 flavor 单测、lint 与 debug APK；PR 另跑双 release 验证 R8/资源收缩；手动 dispatch 起 AVD 跑 5 例 UI 冒烟。[release.yml](../.github/workflows/release.yml) 仅由 `v*` tag 触发，解码 `KEYSTORE_BASE64`、双测、双 release、`zipalign -c -p 4` + `apksigner verify` + 证书 SHA-256 与 keystore 比对闸门后重命名为 `MiniRead-<flavor>-<tag>.apk` 发布。完整命令与发布流程见 [QUICK_BUILD_REFERENCE.md](./QUICK_BUILD_REFERENCE.md)、[BUILD_GUIDE.md](./BUILD_GUIDE.md) 与 [CHECKLIST.md](./CHECKLIST.md)。

## 9. 变更定位速览

| 要改什么 | 主要位置 |
| --- | --- |
| 启动 / 登录 / 路由 / 全局顶栏 | `MainActivity.kt` 的 `MainActivity`、`MainContent`、`Screen` |
| API 与数据模型 | `network/MinifluxApi.kt` 的 `MinifluxApi`、`RetrofitInstance` |
| 业务状态与请求 | `viewmodel/MinifluxViewModel.kt` |
| 本地存储 / token | `util/DataStoreManager.kt`、`util/SecureTokenStore.kt` |
| 阅读页正文、主题、排版、位置、拦截消费 | `ui/ArticleDetailScreen.kt` 的 `ArticleDetailScreen`、`ArticleWebView`、`loadHtmlContentAsync`、`interceptWebRequest`、`themeCssFor`；`app/src/main/assets/` |
| 排版纯逻辑与面板 | `util/ReaderTypography.kt`（`ReaderTypography`、`ReaderTypographyCodec`）、`ui/ReaderTypographyPanel.kt` |
| 主题判定与位置换算 | `util/ReaderTheme.kt`、`util/ReadingPosition.kt` |
| 定向拦截配置与诊断 | `util/InterceptionRuntime.kt`、`InterceptionSettings.kt`、`InterceptionConfig.kt`、`InterceptionDiagnostics.kt`、`ui/HiddenSettingsScreen.kt`、`ui/SettingsHelpScreen.kt` |
| 硬约束与历史回归论证 | [AGENTS.md](../AGENTS.md)、[KNOWN_PITFALLS.md](./KNOWN_PITFALLS.md) |
