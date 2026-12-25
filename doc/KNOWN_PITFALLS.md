# 已知坑：根因、证据与验收（AGENTS.md §8 展开）

> **本文是 [AGENTS.md](../AGENTS.md) §8 的展开**，不是第二份权威指令；冲突时**一律以 AGENTS.md 为准**。AGENTS §0.2 是唯一红线清单（结论与硬数值），本文记录「为什么」——历史回归点、实测数据、推导与验收判据。
> 本文属 **L2 参考**；核对快照：**2026-12-23**（HEAD `b5cff60` / v1.4.1）。只描述当前有效实现；被推翻的排版旧方案集中标注为历史，不得照抄施工。
> 定位用**符号名／文件名**，不写易漂移的行号。改动前先复读 AGENTS §0.2 对应条目。

---

## 1. `SettingsFragment` 无任何入口

Manifest 只注册 `MainActivity`；`SettingsFragment`（`PreferenceFragmentCompat`）没有导航入口，依赖 `res/xml/preferences.xml` 与 `androidx.preference`。应用主题是 platform 的 `android:Theme.Material.Light.NoActionBar`，**不支持 AppCompat**，直接拿它做设置页会崩。新界面一律 Compose。`androidx.preference` 虽标「未使用」，但被禁区文件 import，删除会连带要求删禁区文件，因此保留；详见 AGENTS §7 与 TECH_DEBT §3.2。

## 2. `res/values/arrays.xml` 结构

原先非法（`<string-array>array</string-array>`），会让 `ListPreference` 拿到空列表；已修复为合法 `<item>` 结构，数组名不变。属于历史修复，不要再改回旧结构。

## 3. `proguard-rules.pro` keep 了不存在的包

`app/proguard-rules.pro` 中 `-keep class com.i.miniread.model.** { *; }` 与 `-keepclassmembers class com.i.miniread.model.** { *; }` 指向不存在的包（真实数据模型都在 `network/`，已由 `com.i.miniread.network.**` 的 keep 覆盖）。这是活跃技术债（TECH_DEBT B1），不要当作有效规则去「补齐 model 包」。

v1.2.1 已删除 3 条**全量** Compose keep（如 `-keep class androidx.compose.**`），只保留 ui／foundation／runtime／material3 四组细分 keep；曾因全量 keep 使 `material-icons-extended` 的 9905 个图标类全部进入 release dex，APK 增大约 3.32MB。删任何规则前核对当前文件；任何 proguard 改动必须回归 **release 包体 + 定向拦截 + 图片加载**（见坑 9、10）。

## 4. `MinifluxApi.deleteFeed` 的 `Long` 重载（✅ 已消除）

原有两个重载；无调用的 `Long` 重载已删除，现仅 `Int` 版本。保留编号以免引用漂移，勿重建。

## 5. `MinifluxViewModel` 末尾的 `FeedListViewModel` 死代码（✅ 已消除）

`FeedListViewModel` / `FeedState` / `FeedWithUnreadCount` 连同 `fetchFeedCounters()` 已删除（原 `async` 结果未被使用、无 UI 引用、`cachedCounters` 从未赋值）。保留编号以免引用漂移，勿重建。

## 6. `app/src/androidTest/` 的 UI 冒烟测试

- 纯 JVM 单测在 `app/src/test/`（19 文件 / 284 例，禁 `android.*` / Robolectric）；`app/src/androidTest/java/com/i/miniread/ui/ListItemSmokeTest.kt` 是独立的 Instrumentation 冒烟测试（2026-11-21 起，5 例）：
  - `categoryItem_rendersTitle_andClickFires`：渲染标题，并断言点击回调触发；
  - `feedItem_rendersTitle`、`entryItem_rendersTitle`：**只断言标题渲染**，不验证点击；
  - `readerPanel_rendersAllSixSections`：排版面板六段存在；
  - `readerPanel_plusMinusGlyphsExist`：`+` / `−` 字形节点存在。
- 跑法：`./gradlew connectedStandardDebugAndroidTest`。仪器测试需要 `~/.android/debug.keystore`（及 `.lock`）的文件访问，沙箱默认会拒绝，须显式放开。
- 仪器测试跟随设备语言（本机模拟器为英文），**不要写死中英文案**，一律 `context.getString(R.string.xxx)`。
- **不要用 `assertIsDisplayed()` 断言排版面板内容**：面板超一屏且会强制绘制，在模拟器上容易触发 `ReferenceQueueDaemon ... HardwareRenderer` 超时。
- CI 中 `build.yml` 的 `ui-smoke` job 只在手动 `workflow_dispatch` 时运行，启动 API 34 AVD 后执行该任务；push/PR 不跑它。「旧口径：测试全在 `test/`」已作废。

## 7. NavHost 已合并为一份（✅ 2026-10-13 修复）

此前 rail 布局与手机布局各有一份**逐字相同**的 `NavHost`，分处 `if (useNavigationRail) { ... } else { ... }` 两个分支，导致竖屏↔横屏切换时整个内容子树被销毁重建：阅读页 WebView 被重建、页面重载、滚动位置丢失、卡顿。

现行结构：唯一 `NavHost` 位于 `MainActivity.MainContent` 的 `Row → Surface → NavHost`，起始路由 `TodayEntryList`；`if (useNavigationRail)` 只决定是否插入 `AppNavigationRail`，不切换 NavHost。⚠️ **不要改回两份**，也不要为了隐藏顶栏在 content 里写 `if/else` 包 `NavHost`（坑 17）。加路由只需改一处。见坑 14 的验收判据。

## 8. E-Ink 底栏 `BottomAppBar` 必须显式 48dp

`ArticleDetailScreen` 的 `BottomAppBar` **必须**在 E-Ink 下显式传 `Modifier.height(48.dp)` + `tonalElevation = 0.dp` + `contentPadding`，否则回落 Material3 默认的 80dp + 系统栏 inset + Level2 灰底，污染墨水屏。**历史回归点**：提交 `3707759`，随 v0.3.4 发布。

现行取值（issue #11 等）：E-Ink 底部操作栏 `height(48.dp)`、`containerColor = White`、`tonalElevation = 0.dp`、`contentPadding = PaddingValues(horizontal = 0.dp)`，7 键用 `Modifier.weight(1f).fillMaxHeight()` 均分（360dp 宽 ÷ 7 ≈ 51dp；固定 48dp + SpaceBetween 会在 320dp 设备溢出被裁），顶部 2dp 黑分界线。standard 为 6 键 + 横向 8dp padding + 收藏 `Switch`。`MainActivity.BottomNavigationBar` 的 E-Ink 分支为 48dp、纯白底、隐藏文字标签、20dp 图标；`AppNavigationRail` E-Ink 为纯白底、20dp 图标、无标签。这些数值不要用通用 Android 模板「Bottom Nav 高度 80dp」覆盖（附录 A）。

## 9. `interceptWebRequest` 自行重发请求

`ArticleDetailScreen.shouldInterceptRequest` 在命中配置时调用 `interceptWebRequest`，后者用单例 `interceptionHttpClient`（OkHttp）**自行重发**请求：

- 只处理 `http` / `https`；`data:`、`blob:`、`file:`、`about:` 等交回 WebView，避免内部 `file` 资源被误拦截（安全边界）。
- 判定四条件全真（`InterceptionRuntime.isInterceptionActiveFor`）：总开关开启、目标域名非空、`feedId` 在白名单、baseUrl 命中任一目标域名；`InterceptionConfig.matchesBaseUrl` 保留 `contains(ignoreCase = true)` + `target.isBlank()` 保护。
- Referer 按规则列表顺序取首个命中（`InterceptionConfig.refererFor`）。
- 仅当响应成功且 body 非空才返回替换响应；异常、非 2xx、空 body 时关闭响应并返回 `null`，让 WebView 回退默认加载。
- 响应 MIME / charset 由 `InterceptMime` 解析：Content-Type → URL 扩展名 → `application/octet-stream`；二进制内容 encoding 为 `null`（`enc=binary` 是诊断日志中修复生效的标志，见 issue #41 的排查经验）。替换响应通过 `ResponseClosingInputStream` 随 body 关闭。
- 改动它**必须回归图片加载与定向拦截**；`InterceptMimeTest`、`InterceptionRuntimeTest`、`InterceptionDiagnosticsTest` 等纯 JVM 单测先跑。

## 10. 启用 R8 后必须回归定向拦截与图片加载

release 的 `isMinifyEnabled = true` + `isShrinkResources = true`（`app/build.gradle.kts`），且 PR 的 `build.yml` 也会构建两个 release 验证 R8／资源收缩可编译。启用或调整 R8／资源收缩／proguard 规则后，**必须回归定向拦截与图片加载**，并核对 release 包体；若确认由 R8 引起故障，才把这两项临时置 `false` 定位（须作为显式改动、保留回归记录，不默认关闭）。proguard 现状见坑 3。

## 11. i18n 是历史薄弱点

登录页、分类列表、条目列表、文章详情底栏、底部导航、平板侧栏都曾把中英文字面量硬编码在 Kotlin 里；`standard` / `eink` 的 `strings.xml` 也曾把中文放在默认 `values/`。现行：主 `values/strings.xml`（英文）与 `values-zh/strings.xml`（中文）逐 key 对齐，用户可见文案（含 `contentDescription`、Snackbar／Toast、对话框）全部外置；flavor 的 strings 当前为空占位。新增文案必须走 `stringResource`，注意只能在 `@Composable` 作用域调用；导航标签用 `@StringRes labelRes`。细则见 AGENTS §0.2。

## 12. `MainActivity` 声明了 `android:configChanges`

`AndroidManifest.xml` 的 `configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|density|uiMode"`：旋转／分屏／深色切换**不重建 Activity**，这是阅读页保留 WebView 实例与滚动进度的关键，**不要删**。与之配套：

- `ArticleDetailScreen.ArticleWebView` 的 `loadDataWithBaseURL` **必须留在 `LaunchedEffect(htmlContent)` 内**（仅内容变化时加载一次）。放回组合体主体会让每次重组（如收藏 toggle）都重载页面，阅读位置归零。
- `windowSizeClass` 不能只在 `onCreate` 算一次：`MainContent` 每次组合调用 `calculateWindowSizeClass(context as Activity).widthSizeClass`，进入 `AdaptiveLayoutHelper.shouldUseNavigationRail`（`>= WindowWidthSizeClass.Medium`）。宽 ≥600dp 的平板竖屏也用 rail，不要按「横屏才 rail」判断。
- 新增依赖配置刷新的非 Compose 代码时，需自行在 `onConfigurationChanged` 处理。

## 13. 阅读位置持久化与恢复（旋转不丢进度的兜底，改动前务必读完）

滚动快照由 `ArticleWebView.recordScrollPosition()` 写入 ViewModel（`saveReadingPosition`）；`measureScrollSnapshot()` 取 `scrollY` / `contentHeight` / `viewportHeight`（均为 view px）。写入带节流（位移 ≥64px 或间隔 ≥300ms 的合批；离开页强制补记）。恢复由 `LaunchedEffect(pageLoadTick, sizeSignature)` 执行：`pageLoadTick` 在 `onPageFinished` 自增；`sizeSignature` 取 `LocalConfiguration` 的 `screenWidthDp/screenHeightDp`。四条红线：

- **恢复 Effect 的 key 只能是 `pageLoadTick` 与 `sizeSignature`**，不得加入 `content` / `savedPosition` / `entryId` / `typography` / `showTypographyPanel`。否则收藏 toggle 等「仅重组、不重载」场景会误触发恢复、位置跳动（与坑 12 同源）；排版有自己独立的 Effect。
- **两类触发分开处理**：`pageLoadTick` 变化 = 真·页面加载 → 直接走比例恢复兜底；仅 `sizeSignature` 变化 = 纯布局变化（旋转／分屏）→ 先用 `ReadingPositionResolver.needsRestoreAfterLayoutChange`（默认容差为视口高度的 0.5，即**文档比例半屏**）判断原生落点是否已正确，正确则**绝不 `scrollTo`**（WebView 原生保留的位置比比例换算更准，多动一次反而挪走）。**不得用「`scrollY > 0` 就放过」这类弱判据**：旋转触发 CSS 重排，Chromium 可能只保留像素偏移而没做滚动锚定。
- **强制补记（`onPageFinished` / `onRelease`）不允许用 `scrollY == 0` 覆盖已保存位置**：页面刚加载完或 WebView 被重建时 `scrollY` 本就是 0，会抹掉待恢复的位置。`recordScrollPosition(view, force = true)` 的强制路径只补记真实非零位置，不用 0 覆盖。
- `measureScrollSnapshot()` 的 `contentHeight` **不乘 `scale`**（写入与恢复必须同口径，否则比例换算会引入 scale 比值系统偏差）；滚到底判定里的 `contentHeight * scale - (scrollY + view.height)` 是**既有且存疑**的并存口径，改动其一必须同步另一处。

补充：`ReadingPositionResolver.resolve(saved, current)` 的贴底吸附仅在 `saved.viewportHeight` 可信（`0 < viewport <= contentHeight`）时生效，按文档比例换算目标位置；`ReadingPositionPolicy` 负责页面加载事件、首次排版应用、滚动写入节流的纯函数判定。阅读页视口自 v1.0.3+ 起为响应式（坑 15），旋转／分屏会**真实重排**（`contentHeight` 随之变化）——这正是比例恢复存在的意义，不要因「旋转必然重排」新增弱判据或绕过 `needsRestoreAfterLayoutChange`。`AndroidView.onRelease` 顺序不可颠倒：先 `recordScrollPosition(view, force = true)` 保存最终位置，再 `stopLoading()` → `about:blank` → `destroy()`；否则最后一次位置丢失并泄漏 WebView native 资源。`released` 标志用于阻止 `postDelayed` 回调对已销毁 WebView 调 JS。排版调节后的重锚见坑 20。

## 14. NavHost 子树重建问题（✅ 2026-10-13 修复，见坑 7）

旧问题：两份 NavHost 位于 `if/else` 两分支，手机竖屏↔横屏切换会销毁重建整个内容子树，WebView 重建、页面重载（logcat 每次旋转都出现 `Page finished loading`）、滚动位置丢失、卡顿。修复：合并为单一 `NavHost`（`if` 只切 `AppNavigationRail`）。

**验收判据**：旋转后 logcat **不应**再出现 `Page finished loading`，而应出现 `Layout change: native position ok ... skip restore`。

## 15. 阅读页响应式渲染红线（2026-10-13 起）

阅读页由「固定 ~980px 布局视口 + 缩放贴合」改为**真实设备宽度**的响应式渲染，红线：

- `assets/template.html` 必须保留 `<meta name="viewport" content="width=device-width, initial-scale=1">` 与 `<style>html { font-size: 6.4px; }</style>` rem 基数（`6.4 = 16 × 0.4`；系数 0.4 来自旧模型 WebView 宽 ÷ 980px ≈ 0.399）。**删除 rem 基数会让全部 rem 字号整体放大 ~2.5 倍**；删除 viewport meta 会让页面退回固定布局视口、旋转不重排。
- 必须保留 CSP `<meta http-equiv="Content-Security-Policy" content="script-src 'none'">`：Miniflux 正文按不可信 HTML 处理，禁止正文脚本执行。主题／排版就地刷新与自动已读依赖原生 `evaluateJavascript`（按 Chromium 语义不受页面 CSP 限制），但不同 OEM WebView 可能有差异——**修改 CSP 或升级 WebView 必须真机回归**主题深浅切换、排版即时生效、自动已读。
- **禁止**在 Android 侧按 `screenWidthDp >= 600` 判定后**条件注入** `tablet_styles.css`：`loadHtmlContentAsync` 必须**无条件注入**（读取后走进程级缓存 `cachedTabletCss`）。条件注入会导致旋转后不重排、手机横屏被误按平板限宽。
- `assets/tablet_styles.css` 的媒体查询必须带高度守卫：`(min-width:600px) and (min-height:480px)`、`(min-width:840px) and (min-height:480px)`，用于排除 WebView 高度通常仅 200~350px 的**手机横屏**；块内基准字号（`body` / `h1`–`h3` / `p`）用 `px`，`code` 为 `0.9em`、`table` 为 `0.95em`，均不依赖 `html` 的 rem 基数。`custom.css` / `customdark.css` 另有 `(min-width: 600px) and (min-height: 480px)` 断点用于平板辅助样式。
- 深色平板块**不在** `tablet_styles.css`：`tablet_styles.css` 只保留布局与浅色基础；深色平板取值在 `customdark.css`（选择器带 `body` 前缀，见坑 16）。**引用块例外**：`tablet_styles.css` 的 `blockquote` 不声明任何颜色，浅色平板配色在 `custom.css` 末尾平板断点块且必须在基础 `blockquote` 之后，深色在 `customdark.css` 基础规则。
- 是否生效完全交给 CSS 媒体查询，按**真实视口**（WebView 内容区宽，CSS px = dp）决定。四个 style 槽中 `normalize` 无 id，三个带 id 的槽（`miniread-theme-css` / `miniread-tablet-css` / `miniread-typo-css`）不得改名或改顺序（主题→平板→排版）；其中**只有 theme 与 typo 是运行期就地刷新入口**（`applyThemeCss` / `applyTypoCss` 替换 `textContent`），`tablet` 仅随 `loadHtmlContentAsync` 首次注入 `$tablet_css`，没有 `applyTabletCss`，不随主题/排版热更新。

## 16. E-Ink 正文主题红线（2026-10-17 起，issue #12）

Compose 侧 E-Ink 恒用 `EInkLightColorScheme`，WebView 正文必须同步，否则系统深色下出现「白工具栏 + 深色正文」，墨水屏上深底还会加重残影。

- **`util/ReaderTheme.kt` 的 `ReaderThemeResolver.isDarkMode(isEink, systemNightMode)` 是唯一判据**（E-Ink 永远浅色、standard 跟随系统）。两处调用点都必须走它：`loadHtmlContentAsync`（首次注入）与 `ArticleWebView` 的 `LaunchedEffect(pageLoadTick, isDarkTheme)`（运行期就地刷新，替换 `miniread-theme-css`）。只改一处会被另一处覆盖——这正是修复前的状态。
- **两份主题表都必须保持 0 处 `prefers-color-scheme`**（`custom.css` 与 `customdark.css` 各自 `grep -c` 为 0；E-Ink 恒注入前者，standard 深色注入后者）。原因：`themeCssFor()` 已按 `ReaderThemeResolver` 整份选表，CSS 再判一次是**第二个开关**；它的判据（WebView 自己的 `prefers-color-scheme`）与 Kotlin 读的 `Configuration.uiMode` 不同源，`configChanges` 含 `uiMode`（Activity 不重建）时 WebView 可能沿用陈旧取值 → 媒体查询不命中，深色表里的浅色基础规则露出来（issue #18：`#d1d1d1` on `#f0f0f0` = **1.34:1**）。深色值一律直接写在 `customdark.css` 的基础规则里。（历史附注：`magick.css` 曾有 1 处 `prefers-color-scheme`，但它从未被注入且已于 2026-12-01 随 issue #20 删除，本条判据不再涉及它。）
- **跨表覆盖只走 `body` 前缀**：主题表在 `<head>` 中先于平板表，同优先级会被后者浅色基础样式覆盖；因此 `pre` / `code` / `th` / `td` / `a` 的深色平板取值留在 `customdark.css` 平板块、选择器带 `body`（0,0,2）。**引用块例外**：`tablet_styles.css` 的 `blockquote` 不声明颜色（只留布局），浅色平板配色在 `custom.css` 末尾平板断点块——该块必须放在基础 `blockquote` 之后，否则被 `border-left` 简写重置回 `#ccc`。

## 17. 隐藏设置页／帮助页／订阅源选择器的红线（2026-10-21 起）

- **编辑态必须 `rememberSaveable`**：点字段旁「?」跳帮助页会让 `HiddenSettingsScreen` 离开组合，普通 `remember` 返回时会把 `enabled`、`domainsText`、`feedIdsText`、`refererRulesText`（及弹窗标志）全部丢掉（必现，不是概率问题）。
- **主顶栏让位时必须同时清 inset**：`shouldShowTopBar == false` 时 `Scaffold` 的 `contentWindowInsets = WindowInsets(0)`，否则内层 `Scaffold` 二次消费状态栏高度，标题上方多一条空白。**不要**为了隐藏顶栏在 content 里写 `if/else` 包 `NavHost`（违反坑 7/14）。
- **选择器不能换成 `AlertDialog`**：M3 1.2.1 的 `text` 槽没有内建滚动，`LazyColumn` 直接放进去会撞 `infinite maximum height constraints`。必须自绘 `Dialog` + `Surface.heightIn(max = 560.dp)` + `Box(Modifier.weight(1f, fill = false))` + `DialogProperties(usePlatformDefaultWidth = false)`（让 `fillMaxWidth(0.92f)` 生效且条目少时不拉满）。`FeedWhitelistPicker` 的编辑标志用普通状态（Dialog 独立窗口，跨配置恢复收益小），与隐藏设置页的四字段不同。
- **`feeds` 必须用 `observeAsState()` 的可空重载**：`fetchFeeds()` 失败会 `postValue(emptyList())`，给 `emptyList()` 默认值就无法区分「尚未加载」与「已加载为空」。两种状态都**不许裁剪已选 id**——失效 id 要在「可能已删除」分区显式展示并允许主动取消。
- 帮助页定位用 `scrollToItem`（瞬移），**不要** `animateScrollToItem`（E-Ink 动画滚动拖影）；`?section=` 的 `navArgument` 必须 `defaultValue = ""`，否则不带参数进入会崩在参数校验。
- 诊断与解析同口径：`InterceptionDiagnosticsAnalyzer` 只能调 `InterceptionSettingsCodec.splitEntries`，不要另写 split；`FieldReport.validCount` 必须等于对应 `parseXxx` 的结果长度，`InterceptionDiagnostics.isActive` 必须等于 `InterceptionSettings.isActive`，均已由单测锁死，改任一侧要同步另一侧。
- **E-Ink 只换样式、不重排**（2026-10-24 起，issue #16）：差异全走 `val eink = BuildConfig.IS_EINK`，不加分组卡片、不改间距节奏／文案／`rememberSaveable`／`contentWindowInsets`。`HiddenSettingsScreen` 固定取值：顶栏 `Modifier.height(40.dp)` + `titleMedium` + 返回／帮助图标 20dp；次要按钮统一走私有 `SettingsOutlinedButton`（0dp 直角 + `BorderStroke(2.dp, Black)` + `contentColor = Black`）；主 `Button` 黑底白字 + 全零 elevation；`OutlinedTextField` 只改边框／光标／容器色，**error 语义色保留 M3 默认**；`Switch` 选中白钮黑轨、未选中黑钮白轨 + 黑边。`SettingsHelpScreen` 保持默认顶栏，仅示例卡片换 E-Ink 边框配色。
- ⚠️ `AlertDialog` 没有 `border` 参数，黑框只能写 `Modifier.border(2.dp, Black, 与 shape 完全相同的 RoundedCornerShape(8.dp))`：该 modifier 落在 `BasicAlertDialog` 的外层 `Box`（与内层 `Surface` 同尺寸），且 `Modifier.border` 先画内容后画描边，不会被白底盖住；**圆角不一致会在四角露出方框**。
- ⚠️ `OutlinedTextFieldDefaults.colors(...)` 未传的项保持 token 默认（实现是 `.copy(...)`，不会回落成 primary 紫灰），因此 `supportingText` 仍是 `onSurfaceVariant` 灰，与本页 `StatusBlock` 同阶，不要「顺手」改成纯黑。

## 18. Snackbar 默认是「反色」，不是主题色（2026-10-21 核实）

M3 1.2.1 源码 `SnackbarTokens.ContainerColor = ColorSchemeKeyTokens.InverseSurface`、`SupportingTextColor = InverseOnSurface`。后果：深色主题下提示条变**浅色**（像没跟随主题），E-Ink 恒浅色方案下反而成**深色块**（违反恒浅色、残影重）。统一走 `ui/MinireadSnackbarHost.kt`，**不要**再直接写 `SnackbarHost(hostState)`；standard 用 `surfaceVariant` / `onSurfaceVariant`；E-Ink 自绘容器（2026-10-24 定稿，issue #15）：`Surface(shape = RectangleShape, color = White, contentColor = Black, tonalElevation = 0.dp, shadowElevation = 0.dp, border = BorderStroke(2.dp, Black))` + 内层 `Row`（`start = 16.dp`，有 action 时 `end = 8.dp` 否则 16dp，文字 `bodyMedium` 上下 12dp，可选 `actionLabel` 走 `TextButton`），外层 `fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)`。

- **为什么必须自绘**：① `Modifier.border(...)` 套在 M3 `Snackbar(snackbarData, modifier)` 上会被该重载内部的 `modifier.padding(12.dp)` 推到容器**之外**（一圈悬浮黑框，不是描边）；② `Snackbar` 的 `shadowElevation` 写死为 `SnackbarTokens.ContainerElevation`（6dp），**无公开参数可覆盖**，纯白页面上必留灰晕。两条都无法用参数绕过。
- **视觉规则**：只用纯黑／纯白 + 直角 + 2dp 线，与阅读页底栏顶部 2dp 黑线、`MiniCard` 2dp 黑框同一套；不要圆角／阴影／灰底／半透明——墨水屏上都会变成灰块或毛边。
- 自绘版**不支持 `withDismissAction`**（全仓 `showSnackbar(...)` 均为单参调用，要用需先补实现）；`SnackbarHost` 的淡入淡出仍在，属宿主内部动画未改。**不要因此说「E-Ink 无动画」**：关键控件无动画与宿主过渡保留并不矛盾，见坑 20 的动画边界。

## 19. E-Ink 星标的「空心」要用 `StarBorder`（2026-10-24 起，issue #17）

`material-icons-core-android:1.6.1` 里 `outlined/StarKt` 与 `filled/StarKt` 的 path **逐行相同**（单闭合轮廓、无内孔），`Icons.Outlined.Star` 渲染就是实心星；core 里也**没有** `StarBorder`。

- 正确写法：`imageVector = if (entry.starred) Icons.Filled.Star else Icons.Outlined.StarBorder`；`StarBorder` 来自 **`material-icons-extended`**——`gradle/libs.versions.toml` 中 `androidx-material-icons-extended`（**版本由 Compose BOM 托管，不要写 version**），`app/build.gradle.kts` 中 `implementation(libs.androidx.material.icons.extended)`。
- 代价已知：该库 classes 约 40MB，debug 包与增量构建变慢，release 由 R8 裁到只剩用到的图标（因此不要加回全量 Compose keep，坑 3）。**不要**为此自造 drawable／自绘 Canvas。
- ⚠️ 该库其它 outlined 图标是否都有内孔**未逐个核实**；阅读页 7 键里只有星标依赖「镂空」表达状态，改别的图标前先在设备上看一眼。

## 20. 阅读页排版（issue #19；现行 v5 形态 + v6 行宽）

六项配置（字号／行距／行宽／段落间距／字体族／对齐）全局生效、持久化、调节即时生效且不打断阅读位置。AGENTS §0.2 保留了全部硬约束；这里记录**为什么这么设计**、取舍与实测。

### 为什么不重建 HTML

`ArticleWebView` 的 `loadDataWithBaseURL` 必须留在 `LaunchedEffect(htmlContent)`（坑 12）：一旦把排版拼进 `loadHtmlContentAsync` 的输出，`htmlContent` 变化会重载页面、阅读位置归零。因此排版走 `template.html` 里独立的 `<style id="miniread-typo-css">`（位于主题表／平板表**之后**，同优先级后注入者胜出），由 `applyTypoCss()` 用 JS 就地替换 `textContent`，与 `applyThemeCss()` 同一机制。首次加载时注入空槽，实际配置由页面加载完成后的排版 Effect 写入。

### 为什么字号走 textZoom 而不是 CSS

阅读页有两套字号模型：手机靠 `html { font-size: 6.4px }` rem 基数（坑 15），平板的 `body` / 标题在 `tablet_styles.css` 里全部写成 px。只改 rem 基数或 body 字号必然出现「手机生效、平板不动」或反之。`WebSettings.textZoom` 是唯一同时命中两套模型的开关，且改动最小。`BASE_TEXT_ZOOM = 125` 让 `fontScale = 100` 对齐既有硬编码 `textZoom = 125`（默认观感逐像素不变）；`textZoomFor` = `round(125 × fontScale / 100)` → 四档 85 / 100 / 120 / 150 对应 106 / 125 / 150 / 188。顺带把 `customdark.css` 的 `2rem` 与 `custom.css` 的 `2.2rem` 对齐（此前深色浅色字号不一致，同一篇切深色小 10%，issue #19 背景点名）。方案 B（平板表 px 全改 rem/em）更干净但回归面大，**暂不采用**（TECH_DEBT B5）。

字号档位显示数值百分比 `85% / 100% / 120% / 150%`（`FONT_SCALES` 字面值，`reader_typography_font_size_percent`）而非定性词或 px：`ReaderTypographyPanel` 是全局设置，默认档正文手机约 17.6px、平板约 22.5px（差 28%），任何「看起来像字号」的整数必然在一类设备上说谎；也不按设备动态算 px，因为平板 CSS 的生效条件是 WebView 视口 `(min-width:600px) and (min-height:480px)`，而 Kotlin 只有 `smallestScreenWidthDp`，已有确定性反例（800×500dp 平板横屏正文 Box 高约 356px < 480，平板 CSS 不命中、回落手机模型，Kotlin 却仍判平板）。百分比是 `textZoom` 的输入比例，跨设备精确，零新常量。

### 为什么排版表只写尺寸、行宽必须百分比

颜色归 `custom.css` / `customdark.css`，由 `ReaderThemeResolver` 整份选表（坑 16）。若排版表也写颜色，就回到 issue #18 的「同一属性两个开关」冲突。

行宽只用 `max-width` + `margin: 0 auto`（不写死 width），只在超限时收窄。**单位必须是百分比（v6）**：`WIDTH_PERCENT = [0, 55, 70, 85]`，输出 `max-width:85%` 等，索引 0 不输出（不限）。百分比相对包含块（WebView 视口）宽，只参与布局计算，不经过字体渲染链路。旧 `em` 方案实测失败（800×1280dp 平板、WebView 700dp 宽、同一篇文章同一屏）：

| 档位 | 实测正文宽 | 占 WebView |
| --- | --- | --- |
| 全宽 | 667dp | **95%** |
| 宽（旧 23em） | **280dp** | **40%** |
| 中（旧 21em） | — | 约 37% |
| 窄（旧 18em） | — | 约 29% |

一档差 2.4 倍，顺序对但绝对位置全塌。根因：`max-width` 在 `body` 上，`tablet_styles.css` 已把 `body{font-size:18px}`（≥840px 为 19px）比手机 `2.2rem×6.4px=14.08px` 放大 28%；再乘 `textZoom`（默认 1.25）；WebView 还有 text autosizing（实测反解每 em ≈24.3px，而 `18×1.25=22.5px`）；`body` 自身 32px／48px padding 被 `border-box` 计入 `max-width`。`em` 实际像素算不准且随设备/字号漂移，旧「按 cap 反解安全界」的 zone800/zone900 计算全部废弃。**不要改回 `em` / `px`**；`ReaderTypographyTest` 有防回退断言 `width css uses percent not em`（输出含 `max-width:85%`，不含 `max-width:\d+em` / `px`）。

展示序 `WIDTH_STEP_ORDER = [1, 2, 3, 0]` → 窄、中、宽、全宽（「全宽」最右）；存储索引 0..3 语义不变（0=不限，默认 `widthStep = 0`）。旧 UI「默认／窄／中／宽」把不限宽放最左造成「默认比宽还窄」，现已修正；旧持久化值 0..3 全部可解码（宽容 + clamp），语义只会更宽、方向一致，不做存储重排。量测教训（供真机核对复用）：爬截图像素统计正文宽时不能取行长中位数（中文断行行尾不齐，严重低估），也不能取全局最小左缘（被宽图/贴边元素污染）；可靠做法是只在稀疏文字行统计左缘最大值，或对比同一篇文章不同档位的相对左留白变化。

### 调节后为什么必须重锚

改字号／行距／行宽会真实改变 `contentHeight`（响应式渲染，坑 15），滚动锚点漂移。流程：取改动前 `measureScrollSnapshot()` → 应用 `textZoom` 与 `applyTypoCss(typography.buildCss())` → `delay(SCROLL_LAYOUT_SETTLE_DELAY_MS)`（150ms）等一次重排 → `ReadingPositionResolver.resolve(before, latest)` 按文档相对比例换算 → `scrollTo` **一次** → 设 `scrollGuardUntil = now + SCROLL_GUARD_MS`（300ms）防止被「滚到底」监听误判而把文章标记为已读（同坑 13）。归一化落盘直接写 `resolved`（`scrollTo` 后立刻读 `scrollY` 可能仍是旧值）。独立 `LaunchedEffect(pageLoadTick, typography)` 区分「新页面首次应用」与「用户调节」（`ReadingPositionPolicy`）；**绝不把 `typography` 或 `showTypographyPanel` 加进恢复 Effect 的 key**（坑 13）。浮层开合不改变 WebView 测量尺寸，因此不触发重锚。

### 入口与浮层形态（v5 定稿）

底栏 standard 6 键 / E-Ink 7 键、E-Ink 48dp 是硬约束（坑 8／issue #11），不能加第 8 个图标按钮；因此入口放在全局顶栏 `CenterAlignedTopAppBar` 的 `actions`（仅阅读页 `isArticleDetail` 显示），显隐状态 `showTypographyPanel` 提升到 `MainContent` 并用 `rememberSaveable`，经参数传给 `ArticleDetailScreen`。`Aa` 在 `actions` 中位于刷新按钮左侧约 48dp；若将来觉得未对齐，应把 `Aa` 移到 `actions` 末尾，而不是改浮层锚点。

- **覆盖式浮层，挂正文 `Box` 尾兄弟节点**：在 `ArticleWebView` 之后，绝不把 WebView 包进 `if/else` 或把浮层放前面（否则重建 WebView、重载、丢位置，坑 12/13）。遮挡正文是主动取舍：早期「占空间横条」展开 360dp 会把平板横屏 WebView 从约 636dp 压到约 276dp，跌破 `(min-height:480px)` 高度守卫导致平板样式在阅读中意外关闭；手机横屏 800×360dp 会被压到正文 Box 仅约 36dp 可见。覆盖浮层不改变 WebView 测量尺寸，从根上规避，手机横屏也不被压扁。
- **四形态统一 `align(Alignment.TopEnd)` + 只封顶**：`BoxWithConstraints` 取正文 Box 可用宽高（非全屏）；`widthIn(max = 560.dp.coerceAtMost(maxWidth))` + `heightIn(max = maxHeight)` + 内层 `verticalScroll`。`560.dp` 是内容舒适上限（M3 `SheetMaxWidth = 640dp` 与菜单 280dp 之间），同时让面板内 `maxWidth >= 480.dp` 两列阈值可达（560 − 24 = 536）。高度不再用比例：比例上限在多数形态永不触发，只会造成空白或截断。手机横屏 standard + 三键导航正文可用高仅约 175dp（两列面板约 220dp）→ 会滚动：这是「六项 × 48dp 触控」的物理下限，正确解是保留 48dp 触控 + 内层滚动，不靠缩小控件。**两列阈值余量小**：手机横屏 914dp 下浮层内宽约 536dp，只比 480dp 高约 56dp，不要顺手微调浮层内边距或 560dp 上限，否则静默翻单列。四形态共用一段 modifier，不读 `isTablet` / `isLandscape`、不按比例分支；若将来确需设备分支，必须用 `smallestScreenWidthDp >= 600`（`screenWidthDp >= 600` 会把手机横屏误判成平板）。
- **为什么不用 Dialog / ModalDrawer / Popup / DropdownMenu**：带 scrim（E-Ink 上是灰／半透明块）、默认入场动画（残影），`DialogProperties` 无公开 dim 开关，还引入独立窗口层与返回键/焦点复杂度；M3 菜单还有 `surfaceTint` 灰底与阴影，无法从外部全关。in-Content 尾兄弟浮层天然无 scrim/窗口层。
- **不设 drag handle、不做动画**：`TypographyDockHandle`（直角、8dp、不可拖、画在停靠边反面）是假 affordance，v5 已整个删除，不要恢复；M3 1.2.1 的 `DragHandle` 默认值在 `internal` 对象，app 不可引用。浮层只是静态条件显示（两个 flavor 共用结构，E-Ink 只换黑白直角样式），生产代码没有 `snap()` / `spring()` 调用；不要加 `slideIn` / `offset` / `animate*AsState` / 阴影 / 半透明 scrim。**E-Ink 动画边界**：这是「关键控件刻意避免动画」，不是全局禁用——`EntryListScreen.EntryItem` 滑删背景的 `AnimatedVisibility(fadeIn/out(tween(300)))` 无 flavor 分支，`SnackbarHost` 淡入淡出保留（TECH_DEBT B6 登记）。
- **吞触摸必须在 `PointerEventPass.Final` 只消费 `!isConsumed` 残留**（v3 真机修复）：v2 在祖先 Box 用默认 `Main` pass 全量 consume 事件，`Main` 阶段父先子后，祖先先把 change 标 consumed，内层 `verticalScroll` 因拿不到 unconsumed 变化而滚不动，鼠标滚轮也被吞；同时露出下缘控件看不到。修法：`awaitPointerEvent(PointerEventPass.Final)`（Final 子先父后）只消费子树未消费的残留，`awaitFirstDown` 不再主动 consume——内层已消费的滚动不被抢、空白处未消费事件兜底吞掉不透传 WebView；Compose Foundation 的 `MouseWheelScrollNode` 原生处理滚轮，修复后恢复，不要再加滚轮桥接（会双重滚动）。v3/v4 真机确认「能滚＋滚轮可用＋不透传」三者同时成立，不得回退。

### 控件、单行排布与 v4 真机教训

- 数值项（行距、段距）用 `+ / 值 / −` 步进器；字号、行宽四档都用 `+ / 档位文本 / −` 索引步进器（边界忽略点击不置灰——灰色在 E-Ink 上是脏块；重置统一由标题行「恢复默认」）；两档项（字体族、对齐）用 `Switch` + 左右双标签（E-Ink 复用黑白轨钮配方，选中标签反色不用灰）。v2 的 `Slider(steps=3)` 已废弃（滑块只有当前档、鼠标难精确落档、E-Ink 上像进度条）；v5 废弃行宽四档按钮：四等分后文本预算仅约 42.6dp，`Narrow` / `Medium` 自身要 42.0–42.6dp，系统字号 1.15× 时必然裁切，窄面板还会 2×2 换行；索引步进器结构上不可能换行。代价：一次只显示一档、看不到四档全貌，从窄到全宽需连点 3 次——已知取舍。
- **`+`/`−` 字形可见性红线（v4，2026-11-19 真机实测，两 flavor 全中）**：`Modifier.size(48.dp)` 锁死宽 48dp，而 M3 1.2.1 `ButtonDefaults.ContentPadding` 水平 24dp×2 → 内容可用宽 0 → 文本 0dp 测量，字形根本不渲染（真机只看到空框、点击生效）。所有 `size(48.dp)` 步进器按钮必须显式 `contentPadding = PaddingValues(0.dp)`，48dp 命中区由 `size` 保证。排查教训：控件「看不见」先 dump 语义树确认字形节点是否存在；v3 曾误判「看不到 `+/−` 是滚动被堵的下游、修滚动即自愈」，真机语义树里根本没有 `text="+"` / `text="−"` 节点，与滚动无关。
- **standard 按钮可见性（2026-11-19 真机修复）**：`+`/`−` 不能用 M3 默认透明 `outlinedButtonColors()` + `border = null`（浅色主题白底融白底），必须显式 `primaryContainer` / `onPrimaryContainer` 实色底 + `BorderStroke(1.dp, outline)`；E-Ink 为白底黑字直角 2dp 黑框，不受此限。
- **六段必须单行（v4 真机实测）**：旧「符号标题一行 + 控件一行」每段约 78–100dp，六段约 600dp，竖屏正文 Box 一屏只见 3.5 段。改为 `TypographySection` 单行：符号固定 28dp 宽居左 + `Spacer(8.dp)` + 控件 `weight(1f)`，`Row.heightIn(min = 48.dp)` 居中，六段约 336dp 可一屏看全；浮层内边距 12/8dp，标题行两个 `TextButton` `contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)`，否则横屏约 400dp 浮层放不下「阅读排版／恢复默认／关闭」。单行仍只发一个 `Row` 直接子项，两列模式 `Box(weight(1f)) { section() }` 不会层叠。
- 六个 section 只在 `sections` 列表定义一次，各形态共用防漂移；字段符号以文本字形为主（字号 `A`、行宽 `↔`、行距 `↕`、段距 `¶`、字体 `Aa`、对齐 `≡`），每个挂 `contentDescription = stringResource(reader_typography_*)`（复用六个字段名 key，`Modifier.clearAndSetSemantics`／`semantics`），不可硬编码；`material-icons-extended` 仅在 E-Ink 真机 tofu 时逐个兜底。六个草稿与档位索引 `rememberSaveable`。standard 走 M3 token（选中态 `primaryContainer`）；E-Ink 纯黑白直角 2dp 框，只换样式不重排。

### 存储与字体资产

六个独立 `typo_*` DataStore key（`typo_font_scale` / `typo_line_height` / `typo_width_step` / `typo_paragraph_spacing` / `typo_font_family` / `typo_text_align`）+ `ReaderTypographyCodec`（宽容 + clamp：缺失／空串／非数字／NaN／越界一律回落 `DEFAULT` 或 `UNSET`，绝不把脏值传给 WebView）。`DataStoreManager.getReaderTypographyFlow()` 驱动 UI；`DataStoreManager` 只新增、不改既有公开签名；`clearAll()` 用 `preferences.clear()` 自动清除。

`assets/fonts/`（19 个 ttf / 17.8MB，其中 `NotoSerifSC-Regular.ttf` 约 14.8MB）与 `assets/magick.css` 已于 2026-12-01 从仓库删除（issue #20）。删除依据：① `magick.css` 的 18 处 `@font-face` 全部指向 `.woff2`，而 `fonts/` 下 0 个 `.woff2`，引用本来就是对不上的死链；② 全仓无任何 Kotlin／CSS `@import` 读取 `magick.css`。过渡期曾用 `ignoreAssetsPatterns = ["magick.css", "*.ttf"]` 排除，**该配置已随删除移除**；当前 `app/build.gradle.kts` 无 `ignoreAssetsPatterns`。clean 后实测 release 15.68MB → 5.78MB（省 9.90MB / 63%），debug 31.40MB → 19.29/19.30MB；改 assets／打包规则后必须 `clean` 再测（中间态增量缓存曾让 debug 误读为 29.93MB）。「衬线」档仍用系统字体族（`Georgia` / `Times New Roman` / `serif`），**未启用 NotoSerifSC**。`AssetPackagingGuardTest` 三例守卫：注入式四份 CSS 无 `@font-face`、`template.html` 无 `@font-face`、`fonts/` 与 `magick.css` 不回来。恢复／启用步骤见 TECH_DEBT 删除区 B2（从 git `a18f20a` / `4aa903a` 取回字体 → 放回 `app/src/main/assets/` → 注入式 CSS 加 `@font-face` → 同步改三个守卫测试为断言字体在包内）；**不要再写「删掉 `ignoreAssetsPatterns` 的 `*.ttf`」**，那项配置已不存在。

### 验收判据

原始 issue 验收（按现行实现校正术语）：三档以上字号 × 手机/平板 × 明/暗都生效（不出现「手机变了平板没变」）；调节后不重载、位置偏差 ≤1 屏、不误标已读；行距 1.4 / 2.0 极端值下引用块/代码块/表格不重叠；退出重进/杀进程保留、`clearAll()` 回默认；**排版浮层与关键控件无动画**（浮层直接显示，不声称全局无动画）、E-Ink 底栏仍 48dp、无灰底残影；中英文案齐全无硬编码；双 flavor 单测 + assemble 通过。

v5 / v6 追加的可脚本化判据（`ReaderTypographyTest` 已覆盖）：

1. `WIDTH_STEP_ORDER.map { WIDTH_PERCENT[it] }` 严格递增且末位为 0（「全宽」在最右端）；
2. 展示序 ↔ 存储索引双向映射对 `0..3` 往返一致，越界输入回落「不限」而不是崩；
3. 旧持久化值 `widthStep = 0..3` 全部仍能解码（宽容 + clamp，不抛）；
4. 显式档严格递增且都 < 100%；旧的 `em` cap 反解（zone800/zone900）判据已随 v6 废弃；
5. `buildCss()` 在展示序上 `max-width` 严格递增（UI 顺序与 CSS 实际效果焊死）；
6. `width css uses percent not em`（v6 防回退）：断言输出含 `max-width:85%`，不含 `max-width:\d+em` / `px`；
7. `FONT_SCALES` 严格递增，百分比 → `textZoomFor` 严格单调，默认档仍是 125。

### 排版决策演进摘要（已被取代，只读，不得恢复）

- 占空间横条（v1 前）→ 覆盖式浮层（v2）；方向性 docking（竖屏顶部下拉／横屏侧边滑出）+ 静态把手 + 比例尺寸（0.55/0.62/0.70/0.75 等）→ **v5 已全部删除**，统一 `align(Alignment.TopEnd)` + `widthIn(max = 560.dp.coerceAtMost(maxWidth))` + `heightIn(max = maxHeight)`。
- `TypographyDockHandle` 假把手（直角灰块、不可拖、位于停靠边反面）→ v5 整段删除；不再有任何设备类别/横竖屏分支。
- `Slider(steps=3)`（字号）与四档按钮（行宽，窄面板 2×2）→ v3/v5 先后废弃，统一索引步进器；字号档位文本由定性词改为数值百分比。
- 行宽 `WIDTH_EM = [0,24,32,40]` → `[0,18,21,23]` em（v5）→ **`WIDTH_PERCENT = [0,55,70,85]`（v6，现行）**；`em` 数值模型与 cap 反解已废弃。
- 「六段两行」→ v4 单行（28dp 符号 + 8dp 间隔 + `weight(1f)` 控件，行高 ≥48dp）。
- 「E-Ink 通过 `if (BuildConfig.IS_EINK) snap() else spring()` 瞬切」→ **该说法已不成立**：`EInkConfig` / `EInkUtils` 已删除（issue #32），生产代码无 `snap()` / `spring()`；现行是浮层直接条件显示、无动画 API，仅 `EntryItem` 滑删背景与 `SnackbarHost` 保留过渡。`SwipeToDismiss` 等未接入。

---

## 附录 A：外部通用技能已核实的冲突（`android-native-dev`）

核对日期 **2026-11-13**（首次 2026-10-21）。市场安装版版本 `1.0.0`、`skillId skill_2053081331777183744`，自安装后未升级。以下主张与本项目冲突，照做会造成回归：

| 外部技能主张 | 本项目规则 | 照做的后果 |
| --- | --- | --- |
| 在 `productFlavors` 里写 `versionNameSuffix` 作为标准示范 | 版本号唯一来源 `app/build.gradle.kts`；仅 debug 允许 `-debug` 后缀，禁止 flavor/release 加后缀 | buildType 优先级更高，会污染 release 版本名 |
| Bottom Navigation 高度 **80dp** | E-Ink 底栏/导航硬性 **48dp**（`BottomAppBar` 48dp + `tonalElevation=0` + `contentPadding`；`BottomNavigationBar` 48dp） | 回落 Material3 默认值，复现 Level2 灰底（回归点 `3707759`） |
| `android.enableJetifier=true` 列为必需配置 | `gradle.properties` 仅开 `useAndroidX` | AGP 8.4 下无收益，拖慢构建 |

技能是市场安装、**不会自动更新**：每次重装或升级后重新核对其主张；若技能给出新的「模板代码／尺寸／Gradle 配置」，按 AGENTS 顶部优先级裁决，冲突时一律以 AGENTS 为准。技能覆盖不到且不与红线冲突的细节才可采纳，并仍须通过 `./gradlew assembleStandardDebug` 与双 flavor 单测。
