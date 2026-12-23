# 已知坑：完整论证（AGENTS.md §8 展开）

> **本文是 [AGENTS.md](../AGENTS.md) §8 的展开**，不是第二份权威指令。冲突时**一律以 AGENTS.md 为准**。
> AGENTS.md 的 §8 保留每条的**结论与硬数值**（注入截断也切不掉红线）；本文保留「为什么」——历史回归点、实测数据、逐条推导。
> 本文属 **L2 参考**，不保证与当前代码逐行同步；改动前先复读 AGENTS.md 对应章节，涉及版本号 / E-Ink 尺寸 / 阅读页 / 发布流程时尤其如此。
> 定位一律用**符号名**（如 `fun ArticleWebView`），不要用行号：代码重构后行号必然漂移。

---

## 1. `SettingsFragment` 无任何入口

Manifest 未注册宿主 Activity（`AndroidManifest.xml` 只有 `MainActivity`）；且应用主题是 platform 的 `android:Theme.Material.Light.NoActionBar`（`res/values/themes.xml`），**不支持 AppCompat**——直接用它做设置页会崩。新界面一律用 Compose。

## 2. `res/values/arrays.xml` 结构

原先非法（`<string-array>array</string-array>`），会让 `ListPreference` 拿到空列表。已修复为合法 `<item>` 结构，数组名不变。

## 3. `proguard-rules.pro` keep 了不存在的包

`com.i.miniread.model.**`（数据模型实际都在 `network/` 包）。⚠️ v1.2.1 已删过 3 条**全量** Compose keep（`-keep class androidx.compose.**` 等，其下 ui/foundation/runtime/material3 四组细分 keep 保留），删任何规则前先核对当前文件内容，勿误删细分规则。改动必须回归 **release 包体 + 定向拦截 + 图片加载**（见坑 10）。

## 4. `network/MinifluxApi.kt` 的 `deleteFeed` 重载（✅ 已消除）

原有两个重载（`Int` 返回 `Void`、`Long` 无返回类型）；无调用的 `Long` 重载已删除，现仅 `Int` 版本。保留标题编号以免与 AGENTS.md §8 坑 4 的引用漂移。

## 5. `viewmodel/MinifluxViewModel.kt` 末尾的 `FeedListViewModel` 死代码（✅ 已消除）

`FeedListViewModel` / `FeedState` / `FeedWithUnreadCount` 连同 `fetchFeedCounters()` 已删除（原 `async` 结果未被使用、无 UI 引用、`cachedCounters` 从未赋值）。保留标题编号以免与 AGENTS.md §8 坑 5 的引用漂移。

## 6. `app/src/androidTest/` 的 UI 冒烟测试

纯 JVM 单测在 `app/src/test/`（禁 `android.*` / Robolectric）；`app/src/androidTest/` 另有 UI 冒烟测试 `ui/ListItemSmokeTest.kt`（2026-11-21 起，5 例：三个列表项渲染/点击 + 排版面板六段存在 + `+/−` 字形存在），跑 `connectedStandardDebugAndroidTest`。⚠️ 该仪器测试需要 `~/.android/debug.keystore(.lock)` 的文件访问，沙箱默认会拒。UI 测试里不要写死中英文案（跟随设备语言），一律 `context.getString(R.string.xxx)`；不要用 `assertIsDisplayed()` 断言面板内容（面板超一屏 + 强制绘制，易触发 `ReferenceQueueDaemon ... HardwareRenderer` 超时）。旧的「测试全在 `test/`」口径已作废，以 AGENTS.md §8 坑 6 为准。

## 7. NavHost 已合并为一份（✅ 2026-10-13 修复）

此前 rail 布局与手机布局各有一份**逐字相同的副本**，且分处 `if (useNavigationRail) {...} else {...}` 两个分支内，导致手机竖屏↔横屏切换时整个内容子树被销毁重建（阅读页 WebView 被重建 → 页面重载、滚动位置丢失、卡顿）。现为**单一 NavHost**，`if` 只切换 `AppNavigationRail`。⚠️ **不要改回 if/else 两份 NavHost**；加路由只需改一处。

## 8. E-Ink 底栏 `BottomAppBar` 必须显式 48dp

`ui/ArticleDetailScreen.kt` 的 `BottomAppBar` **必须**在 E-Ink 下显式传 `Modifier.height(48.dp)` + `tonalElevation = 0.dp` + `contentPadding`，否则会落到 Material3 默认的 80dp + 系统栏 inset + Level2 灰底。
**历史回归点**：提交 `3707759`，随 v0.3.4 发布。这也是 `android-native-dev` 技能 `SKILL.md` 主张「Bottom Nav 80dp」与本项目冲突的原因（见 AGENTS.md §0.1）。

## 9. `interceptWebRequest` 自行重发请求

走 OkHttp **自行重发请求**（复用 `interceptionHttpClient` 单例），异常时返回 `null` 让 WebView 回退默认加载——改动它**必须回归图片加载**。

## 10. 启用 R8 后必须回归定向拦截与图片加载

`isMinifyEnabled` + `isShrinkResources`（release 默认开启）。出问题就把这两项置 `false`。

## 11. i18n 是历史薄弱点

登录页、分类列表页、条目列表页、文章详情底部栏、底部导航栏与平板侧边栏都曾把中英文字面量**硬编码在 Kotlin 里**（中英混杂 → 中文设备显示英文 / 英文设备显示中文）；`standard`/`eink` 的 `strings.xml` 也曾把**中文放在默认 `values/`** 目录。新增任何 UI 文案时务必走 `stringResource` 并把 key 同时加进 `values` 与 `values-zh`（见 AGENTS.md §6）。

## 12. `MainActivity` 声明了 `android:configChanges`

旋转 / 分屏 / 深色切换**不重建** Activity：这是阅读页保留 WebView 实例与滚动进度（旋转不丢进度）的关键，**不要删**。与之配套，阅读页 `ArticleWebView` 的 `loadDataWithBaseURL` **必须留在 `LaunchedEffect(htmlContent)` 里**（仅在内容变化时加载一次）——放回组合体主体会让每次重组（如收藏 toggle）都重载页面。新增依赖「配置刷新」的非 Compose 代码时，需自行在 `onConfigurationChanged` 处理。

## 13. 阅读位置持久化与恢复（旋转不丢进度的兜底机制，改动前务必读完）

滚动快照由 `ArticleWebView.recordScrollPosition()` 写入 ViewModel（`saveReadingPosition`），恢复由 `LaunchedEffect(pageLoadTick, sizeSignature)` 执行（`pageLoadTick` 在 `onPageFinished` 自增；`sizeSignature` 取 `LocalConfiguration` 的 `screenWidthDp/screenHeightDp`）。四条红线：

- 该 Effect 的 **key 只能是 `pageLoadTick` 与 `sizeSignature`**，**不得**加入 `content` / `savedPosition` / `entryId`——否则收藏 toggle 等「仅重组、不重载」场景会误触发恢复、造成位置跳动（与坑 12 同源的回归）。
- **两类触发要分开处理**：`pageLoadTick` 变化 = 真·页面加载 → 直接走比例恢复兜底；仅 `sizeSignature` 变化 = 纯布局变化（旋转/分屏）→ 必须先用 `ReadingPositionResolver.needsRestoreAfterLayoutChange`（文档**比例偏差**判据）判断原生落点是否已正确，正确则**绝不 `scrollTo`**（WebView 原生保留的位置比比例换算更准，多动一次反而挪走）。⚠️ 不要用「`scrollY > 0` 就放过」这种弱判据：旋转会触发 CSS 重排，Chromium 可能只保留像素偏移而没做滚动锚定。
- 强制补记（`onPageFinished` / `onRelease`）**不允许用 `scrollY == 0` 覆盖**已保存位置：页面刚加载完或 WebView 被重建时 `scrollY` 本就是 0，会把待恢复的位置抹掉。
- `measureScrollSnapshot()` 的 `contentHeight` **不乘 `scale`**（写入与恢复必须同口径）；而滚动到底判定里的 `contentHeight * scale` 是**既有且存疑**的口径，两者并存是已知情况，改动其一必须同步另一处。

另：`resolve()` 的贴底吸附只在 `saved.viewportHeight` 可信（`0 < viewport <= contentHeight`）时生效，规避布局未稳定时的异常测量。
另：阅读页视口自 v1.0.3+ 起改为**响应式**（见坑 15），旋转/分屏会**真实重排**（`contentHeight` 随之变化）——这正是文档比例换算恢复机制存在的意义，恢复逻辑**不受影响**；不要因为「旋转必然重排」而新增弱判据或绕过 `needsRestoreAfterLayoutChange`。

## 14. NavHost 子树重建问题（✅ 2026-10-13 修复，见坑 7）

此前两份 NavHost 分处 `if (useNavigationRail) {...} else {...}` 两分支，手机竖屏↔横屏切换会销毁重建整个内容子树 —— 阅读页 WebView 被重建、页面重载（logcat 表现为每次旋转都出现 `Page finished loading`）、滚动位置丢失、并伴随明显卡顿。已通过**合并为单一 NavHost** 根治。
**验收判据**：旋转后 logcat **不应**再出现 `Page finished loading`，而应出现 `Layout change: native position ok ... skip restore`。

## 15. 阅读页响应式渲染红线（2026-10-13 起）

阅读页由「固定 ~980px 布局视口 + 缩放贴合」改为**真实设备宽度**的响应式渲染，三条红线：

- `assets/template.html` **必须**保留 `<meta name="viewport" content="width=device-width, initial-scale=1">` 与 `<style>html { font-size: 6.4px; }</style>` rem 基数（`6.4 = 16 × 0.4`，系数 0.4 即旧模型 WebView 宽 ÷ 980px ≈ 0.399）。⚠️ **删除 rem 基数会让全部 rem 字号整体放大 ~2.5 倍**，删除 viewport meta 会让页面退回固定布局视口、旋转不重排。还必须保留 CSP `<meta http-equiv="Content-Security-Policy" content="script-src 'none'">`：Miniflux 正文按不可信 HTML 处理，禁止正文脚本执行；主题/排版就地刷新与自动已读依赖原生 `evaluateJavascript`（按 Chromium 语义不受页面 CSP 限制），修改 CSP 或升级 WebView 必须真机回归这两条热更新路径。
- **禁止**在 Android 侧按 `screenWidthDp >= 600` 判定后**条件注入** `tablet_styles.css`：`loadHtmlContentAsync` 必须**无条件注入**（读取后走进程级缓存 `cachedTabletCss`）。条件注入会导致旋转后不重排、手机横屏被误按平板限宽。
- `assets/tablet_styles.css` 的媒体查询**必须**带高度守卫：`(min-width:600px) and (min-height:480px)`、`(min-width:840px) and (min-height:480px)`。高度守卫用于排除 WebView 高度通常仅 200~350px 的**手机横屏**。⚠️ 深色平板块**不在此文件**——它已迁入 `customdark.css`（见坑 16），本文件只保留布局与浅色样式。**引用块例外**：`blockquote` 的颜色不写在本文件，浅色在 `custom.css` 末尾的平板断点块、深色在 `customdark.css` 的基础规则（见坑 16）。
- 是否生效完全交给 CSS 媒体查询，按**真实视口**（宽 = WebView 内容区宽度，CSS px = dp）决定；块内字号已全部改为 `px`，不依赖 rem 基数。

## 16. E-Ink 正文主题红线（2026-10-17 起，issue #12）

Compose 侧 E-Ink 恒用 `EInkLightColorScheme`，WebView 正文必须同步，否则系统深色下出现「白工具栏 + 深色正文」，墨水屏还会因深底加重残影。两条红线：

- **`util/ReaderTheme.kt` 的 `ReaderThemeResolver.isDarkMode(isEInk, systemNightMode)` 是唯一判据**。两处调用点都必须走它：`loadHtmlContentAsync`（首次注入）与 `ArticleWebView` 的 `LaunchedEffect(pageLoadTick, isDarkTheme)`（运行期就地刷新）。⚠️ 只改一处会被另一处覆盖——这正是修复前的状态。
- **两份主题表都必须保持 0 处 `prefers-color-scheme`**（`custom.css` 与 `customdark.css` 各自 `grep -c` 为 0；E-Ink 恒注入前者，standard 深色注入后者）。理由：`themeCssFor()` 已按 `ReaderThemeResolver` 整份选表，CSS 再判一次是**第二个开关**，而它的判据是 WebView 自己的 `prefers-color-scheme`，与 Kotlin 读的 `Configuration.uiMode` 不同源；`configChanges` 含 `uiMode`（Activity 不重建）时 WebView 可能沿用陈旧取值 → 媒体查询不命中，深色表里的浅色基础规则露出来（issue #18：`#d1d1d1` on `#f0f0f0` = **1.34:1**）。深色值一律直接写在 `customdark.css` 的基础规则里。（历史附注：`magick.css` 曾有 1 处 `prefers-color-scheme`，但它从未被注入，该文件已于 2026-12-01 随 issue #20 从仓库删除，本条判据不再涉及它。）
- **跨表覆盖只走 `body` 前缀**：主题表在 `<head>` 中**先于**平板表，同优先级会被 `tablet_styles.css` 的浅色基础样式覆盖，因此 `pre` / `code` / `th` / `td` / `a` 的深色平板取值留在 `customdark.css` 的平板块、选择器带 `body`（0,0,2）。**引用块例外**：`tablet_styles.css` 的 `blockquote` 不再声明任何颜色（只留布局），浅色平板配色在 `custom.css` 末尾的平板断点块——⚠️ 该块必须放在基础 `blockquote` **之后**，否则会被 `border-left` 简写重置回 `#ccc`。

## 17. 隐藏设置页 / 帮助页 / 订阅源选择器的红线（2026-10-21 起）

- **编辑态必须 `rememberSaveable`**：点字段旁「?」跳帮助页会让 `HiddenSettingsScreen` 离开组合，普通 `remember` 在返回时会把四个字段全部丢掉（必现，不是概率问题）。
- **主顶栏让位时必须同时清 inset**：`shouldShowTopBar == false` 时 `Scaffold` 的 `contentWindowInsets` 要置 `WindowInsets(0)`，否则内层 `Scaffold` 二次消费状态栏高度，标题上方多出一条空白。⚠️ **不要**为了隐藏顶栏在 content 里写 `if/else` 包 `NavHost`（违反坑 7/14）。
- **选择器不能换成 `AlertDialog`**：M3 1.2.1 的 `text` 槽没有内建滚动，`LazyColumn` 直接放进去会撞 `infinite maximum height constraints`。必须自绘 `Dialog` + `Surface.heightIn(max = 560.dp)` + `Box(weight(1f, fill = false))`，且 `DialogProperties(usePlatformDefaultWidth = false)` 才能让 `fillMaxWidth(0.92f)` 生效。
- **`feeds` 必须用 `observeAsState()` 的可空重载**：`fetchFeeds()` 失败会 `postValue(emptyList())`，给 `emptyList()` 默认值就无法区分「尚未加载」与「已加载为空」。两种状态都**不许裁剪已选 id**——失效 id 要在「可能已删除」分区里显式展示并允许主动取消。
- 帮助页定位用 `scrollToItem`（瞬移），**不要** `animateScrollToItem`（E-Ink 拖影）；`?section=` 的 `navArgument` 必须给 `defaultValue = ""`，否则不带参数进入会崩在参数校验。
- 诊断与解析必须同口径：`InterceptionDiagnosticsAnalyzer` 只能调 `InterceptionSettingsCodec.splitEntries`，**不要**另写 split；`FieldReport.validCount` 与 `InterceptionSettings.isActive` 已由单测锁死，改任一侧都要同步。
- **E-Ink 只换样式、不重排**（2026-10-24 起，issue #16）：所有差异走 `val eink = BuildConfig.IS_EINK` 的条件参数，**不要**加分组卡片、**不要**改间距节奏 / 文案 / `rememberSaveable` / `contentWindowInsets`。固定取值：顶栏 `Modifier.height(40.dp)` + `titleMedium`（与 `MainActivity` 的 E-Ink 顶栏一致）+ 返回/帮助图标均 20dp；次要按钮统一走私有包装器 `SettingsOutlinedButton`（0dp 直角 + `BorderStroke(2.dp, Black)` + `contentColor = Black`），主 `Button` 黑底白字 + 全零 elevation；`OutlinedTextField` 只改边框/光标/容器色，**error 语义色保留 M3 默认**（灰度屏靠深浅区分即可）；`Switch` 选中白钮黑轨、未选中黑钮白轨 + 黑边。
- ⚠️ `AlertDialog` 没有 `border` 参数，黑框只能写 `Modifier.border(2.dp, Black, 与 shape 完全相同的 RoundedCornerShape(8.dp))`：该 modifier 落在 `BasicAlertDialog` 的外层 `Box` 上（与内层 `Surface` 同尺寸），且 `Modifier.border` 先画内容后画描边，所以不会被白底盖住；**圆角不一致会在四角露出方框**。
- ⚠️ `OutlinedTextFieldDefaults.colors(...)` 未传的项保持 token 默认（实现是 `.copy(...)`，不会回落成 primary 紫灰），因此 `supportingText` 仍是 `onSurfaceVariant` 灰，与本页 `StatusBlock` 同阶，不要「顺手」改成纯黑。

## 18. Snackbar 默认是「反色」，不是主题色（2026-10-21 核实）

M3 1.2.1 源码 `SnackbarTokens.ContainerColor = ColorSchemeKeyTokens.InverseSurface`，`SupportingTextColor = InverseOnSurface`。后果：深色主题下提示条变**浅色**（像没跟随主题），E-Ink 恒浅色方案下反而成**深色块**（违反恒浅色、残影重）。统一走 `ui/MinireadSnackbarHost.kt`，**不要**再直接写 `SnackbarHost(hostState)`；标准版用 `surfaceVariant` / `onSurfaceVariant`，E-Ink 走**自绘容器**（2026-10-24 定稿，issue #15）：`Surface(shape = RectangleShape, color = White, tonalElevation = 0.dp, shadowElevation = 0.dp, border = BorderStroke(2.dp, Black))` + 内层 `Row`（`start = 16.dp`，有 action 时 `end = 8.dp` 否则 16dp，文字 `bodyMedium` 上下 12dp，可选 `actionLabel` 走 `TextButton`），外层 `fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)`。

- **为什么必须自绘**：① `Modifier.border(...)` 套在 M3 `Snackbar(snackbarData, modifier)` 上，会被该重载内部的 `modifier.padding(12.dp)` 推到容器**之外**，观感是一圈悬浮黑框（不是描边，也不是「12dp 错位」）；② `Snackbar` 的 `shadowElevation` 写死为 `SnackbarTokens.ContainerElevation`（6dp），**没有公开参数可覆盖**，纯白页面上必留灰晕。两条都无法用参数绕过。
- **视觉规则**：只用纯黑 / 纯白 + 直角 + 2dp 线，与阅读页底栏（顶部 2dp 黑线）、列表卡片（2dp 黑框）同一套线条语言；**不要**加圆角、阴影、灰底或半透明 —— 墨水屏上这些都会变成可见的灰块或毛边。
- 自绘版**不支持** `withDismissAction`（全仓 `showSnackbar(...)` 均为单参调用，要用需先补实现）；`SnackbarHost` 的淡入淡出仍在，属宿主内部动画，未改。

## 19. E-Ink 星标的「空心」要用 `StarBorder`（2026-10-24 起，issue #17）

`material-icons-core-android:1.6.1` 里 `outlined/StarKt` 与 `filled/StarKt` 的 path **逐行相同**（源码逐行比对过）——单个闭合轮廓、没有内孔，`Icons.Outlined.Star` 渲染出来就是实心星，墨水屏上「已收藏 / 未收藏」区分不出来；core 里也**没有** `StarBorder`。

- 正确写法：`imageVector = if (entry.starred) Icons.Filled.Star else Icons.Outlined.StarBorder`；`StarBorder` 来自 **`material-icons-extended`** —— `gradle/libs.versions.toml` 里 `androidx-material-icons-extended`（**版本由 Compose BOM 托管，不要写 version**），`app/build.gradle.kts` 里 `implementation(libs.androidx.material.icons.extended)`。
- 代价已知：该库 classes 约 40MB，debug 包与增量构建变慢，release 由 R8 裁到只剩用到的图标。为一个空心星引入它是权衡后的选择，**不要**再为此自造 drawable / 自绘 Canvas。
- ⚠️ 该库其它 outlined 图标是否有内孔**未逐个核实**；阅读页 7 键里只有星标依赖「镂空」表达状态，改别的图标前先在设备上看一眼。

## 20. 阅读页排版（issue #19，2026-11-13 起）

六项配置（字号 / 行距 / 行宽 / 段落间距 / 字体族 / 对齐）全局生效、持久化、调节即时生效且不打断阅读位置。AGENTS.md §8 条目 20 与 §0.2 保留了结论；这里记录**为什么这么设计**与取舍。

### 为什么不重建 HTML

`ArticleWebView` 的 `loadDataWithBaseURL` 必须留在 `LaunchedEffect(htmlContent)` 里（坑 12）：一旦把排版拼进 `loadHtmlContentAsync` 的输出，`htmlContent` 变化就会重载页面、阅读位置归零。因此排版走 `template.html` 里独立的 `<style id="miniread-typo-css">`（位于主题表 / 平板表**之后**，同优先级后注入者胜出），由 `applyTypoCss()` 用 JS 就地替换 `textContent`，与 `applyThemeCss()` 同一机制。首次加载时注入空槽，实际配置由页面加载完成后的排版 Effect 写入。

### 为什么字号走 textZoom 而不是 CSS

阅读页有**两套字号模型**：手机靠 `template.html` 的 `html { font-size: 6.4px }` rem 基数（坑 15），平板的 `body` / 标题在 `tablet_styles.css` 里全部写成 px。若只改 `html` 的 rem 基数或只改 body 的 `font-size`，必然出现「手机生效、平板不动」（或反之）。`WebSettings.textZoom` 是唯一同时命中两套模型的开关，且改动最小。

`fontScale = 100` 映射到既有的硬编码 `textZoom = 125`，因此**默认值下观感逐像素不变**；四档 85 / 100 / 120 / 150 分别对应 `textZoom` 106 / 125 / 150 / 188。顺带把 `customdark.css` 的 `font-size: 2rem` 与 `custom.css` 的 `2.2rem` 对齐——此前深浅两套表字号不一致，同一篇文章切到深色会小 10%（issue #19 背景点名）。

方案 B（把平板表 px 字号全改 rem/em、由 rem 基数统一驱动）更干净，但要重算整张平板表字号、回归面大，故不采用。

### 为什么排版表只写尺寸

颜色归 `custom.css` / `customdark.css`，Android 侧按 `ReaderThemeResolver` 整份选表（坑 16）。若排版表也写颜色，就回到 issue #18 的「同一属性两个开关、谁生效看媒体查询」的冲突。行宽只用 `max-width` + `margin: 0 auto`（不写死 width），只在超限时收窄；`em` 相对元素自身字号，不依赖 html 的 6.4px rem 基数；平板固定上限 800px / 900px 由后注入的排版表覆盖。

### 调节后为什么必须重锚

改字号 / 行距 / 行宽会真实改变 `contentHeight`（响应式渲染，坑 15），滚动锚点会漂移。流程：取改动前 `measureScrollSnapshot()` → 应用样式 → `delay(SCROLL_LAYOUT_SETTLE_DELAY_MS)` 等一次重排 → `ReadingPositionResolver.resolve(before, latest)` 按文档相对比例换算 → `scrollTo` **一次** → 设 `scrollGuardUntil` 防止被「滚到底」监听误判而把文章标记为已读（同坑 13）。

⚠️ **绝不把 `typography` 加进恢复 Effect 的 key**：恢复 Effect 的 key 只能是 `pageLoadTick` 与 `sizeSignature`（坑 13），排版有自己独立的 Effect；混在一起会让「仅重组、不重载」的场景误触发恢复。

### 入口与 E-Ink

底栏 standard 6 键 / E-Ink 7 键、E-Ink 48dp 是硬约束（坑 8 / issue #11），**不能加第 8 个图标按钮**。因此入口放在**全局顶栏的 `actions`** 里（`MainActivity` 的 `CenterAlignedTopAppBar`，与刷新同一栏），**仅阅读页显示**（`isArticleDetail` 判定）；显隐状态 `showTypographyPanel` 提升到 `MainContent` 并用 `rememberSaveable`，经参数传给 `ArticleDetailScreen`。

#### v2 决策回退：从「占空间横条」改为「覆盖式浮层」（2026-11-19）

**上一轮（2026-11-13）的决策**是：面板做顶栏下方**占空间的独立横条**（`Column` 的第一个孩子，正文 `Box` 用 `weight(1f)` 被往下推），**明确否决**早先 `Alignment.TopEnd` + `fillMaxWidth(0.92f)` 的 Box 叠层浮层，理由是「展开必然盖住正文」。

**v2 显式推翻这条形态决策**：重新采用覆盖式浮层——挂在正文 `Box` 的**尾兄弟节点**（`ArticleWebView` 之后），**竖屏顶部下拉、横屏侧边滑出**，方向性 docking + 一条常驻「来源边」把手（黑线 + 小矩形）承载「拉出/滑出」语义，而非靠运动。**遮挡正文是本次主动接受的取舍**，换取两条硬收益：

1. **平板横屏不再触发坑 15 的真实重排**。占空间横条展开 360dp 会把 WebView 从约 636dp 压到约 276dp，跌破 `tablet_styles.css` 的 `(min-height:480px)` 高度守卫 → 平板样式（800/900px `max-width`、`line-height:1.8`、18px px 字号）在阅读中意外关闭、内容高度变化；而开合横条不改变 `sizeSignature`（屏幕级配置）、也不动 `pageLoadTick`，当前无 Effect 覆盖这次重排。覆盖浮层**不改变 WebView 测量尺寸**，从根上规避。
2. **手机横屏不再被压到几乎不可读**。占空间横条在 800×360dp 手机横屏只有约 216dp 可用高，面板夹到 160dp 后正文 Box 扣 padding 仅剩约 36dp；横屏侧滑浮层只遮尾侧一条，正文可见宽仍约 396dp。

**代价**：展开时盖住部分正文，「边调边看」只在浮层未覆盖区可见（这也是上一轮否决浮层的原话）。此为产品层决策变更，不是回归。

⚠️ **必须继续守住的组合位置红线**：`ArticleWebView` 的组合槽位恒定——浮层只能是 WebView **之后**的兄弟节点，**绝不**把 WebView 包进 `if/else`、**也别**把浮层放到 WebView 之前；否则重建 WebView、重载、丢阅读位置（坑 12/13）。浮层根用不透明白底吞触摸，防止点击透传给下层 WebView；**不写 `fillMaxSize()`**。⚠️ **v3 真机修复（2026-11-19）：吞触摸的 `pointerInput` 必须在 `PointerEventPass.Final` 只消费 `!isConsumed` 残留，绝不能用默认 `Main` pass 全量 consume**——详见下方「v3 真机三症状修复」。

**为什么不用 Dialog / ModalDrawer / Popup**：它们带 scrim（E-Ink 上是违反坑 18 的灰/半透明块），`DialogProperties` 无公开的 dim 开关（需 `DialogWindowProvider.dimAmount = 0` 绕窗），还引入独立窗口层 + 返回键 + 焦点复杂度；`ModalBottomSheet` 更带默认 slide 动画（残影）。in-Content Box 尾兄弟浮层天然无 scrim / 无窗口层，最利于 E-Ink。

**E-Ink 无动画如何表达「下拉/滑出」**：E-Ink 必须瞬切（`snap()`）而非插值动画，真 `slideIn` / `animateDpAsState(Modifier.offset)` 会多次局刷产生残影。⚠️ 原文此处写的是 `EInkConfig.DISABLE_ANIMATIONS = true` / `EInkConfig.getAnimationSpec()`，**该类已于 2026-12-01 删除**（issue #32），现行做法是 `if (BuildConfig.IS_EINK) snap<Float>() else spring<Float>()`。方案是**单帧瞬切 + 方向性 docking + 静态把手**：浮层一次出现，「下拉/滑出」由停靠边（顶/尾侧）与一条静态黑线 + 小矩形把手在单帧内表达，不靠运动。两 flavor 共用瞬切结构，标准版如需 `slideIn` 抛光则终态几何必须与瞬切一致（延续「E-Ink 只换样式、不重排」，坑 17/18/20）。浮层开合不改 WebView 尺寸 → 不触发重锚，恢复 Effect 的 key **绝不加** `showTypographyPanel` / `typography`（坑 13）。其余不变：编辑态 `rememberSaveable`（同坑 17）、E-Ink 只换黑白直角样式不重排、文案走 `reader_typography_*`（中英两文件 key 逐字一致）。

> ⚠️ **v5（2026-11-20）已推翻本节两处**：① 「竖屏顶部下拉 / 横屏侧边滑出」的方向性 docking 被**统一 `align(Alignment.TopEnd)`** 取代；② 那条「静态把手」正是用户问的直角灰色方块，**已整个删除**（见下方 v5 小节①）。保留本节是为了记住「覆盖式浮层 + 瞬切 + 尾兄弟节点」这三条被验证过、v5 未改的结论；方向性 docking 与把手**不要**恢复。

### 控件 + 字段名符号化（v2 定形、v3 微调；**行宽一行已被 v5 取代**，见下一节 v5）

六项按**档位数**选控件，解决上一轮「字号糊在一起」的根因（两列临界列宽 294dp、四档按钮仅 70.5dp/个，扣 M3 16dp×2 内边距后英文 `Extra large` 必然折行）：

| 档位性质 | 配置项 | 控件 | 取值（复用 `ReaderTypography` 常量） |
| --- | --- | --- | --- |
| 数值增减 | 行距、段距 | `+ / 值 / −` 步进器 | 1.4–2.0 / 0.8–2.0，step 0.1；保留 `UNSET = -1f`「跟随默认」哨兵（手机 1.6 / 平板 1.8 由 CSS 媒体查询决定） |
| 两档 | 字体族、对齐 | `Switch` + 左右双标签 | 0/1；E-Ink 复用坑 17 黑白轨钮配方（选中白钮黑轨 / 未选中黑钮白轨 + 黑边），选中标签反色表达、不用灰 |
| 多档（4） | 字号 | **v3：`+ / 档位文本 / −` 索引步进器**（v2 曾用 `Slider(steps=3)`，真机反直觉已弃用）；**v5 起档位文本是数值百分比** | `FONT_SCALES = [85,100,120,150]`；`emit()` 仍写 `FONT_SCALES[step]`、仍只走 `textZoom` |
| 多档（4） | 行宽 | ~~v3：四档按钮（窄面板 `maxWidth < 268.dp` 降 2×2）~~ → **v5：改为 `+ / 档位文本 / −` 索引步进器**（见 v5 小节③：四等分文本预算仅 ~42.6dp，`Narrow`/`Medium` 在系统字号 1.15× 必裁） | ~~`WIDTH_EM = [0,24,32,40]`~~ → ~~v5：`[0, 18, 21, 23]` em~~ → **v6：`WIDTH_PERCENT = [0, 55, 70, 85]` 百分比 + 展示序 `WIDTH_STEP_ORDER = [1,2,3,0]`**（见 v6 小节：em 在平板被 font-size/autosizing 双重放大，实测「宽」只占 40%）；仍走 `max-width`+`margin:0 auto` |

步进器到边界时按钮**不置灰**（灰在 E-Ink 上是脏块），保持黑框黑字、仅忽略点击；重置仍由标题行「恢复默认」统一处理。E-Ink 一律纯黑白 + 直角 + 2dp 黑框 + 零阴影/灰底/半透明，standard 走 M3 默认。所有 `+`/`−`/`Switch`/`Slider` 的 `contentDescription` 走 `stringResource`，且在 `@Composable` 作用域先提取成 `val` 再进 lambda（§6；尤其 `onClick` 内不可调 `stringResource`）；六个草稿与档位索引仍 `rememberSaveable`。

字段名改符号/字形：字号 `A`、行宽 `↔`、行距 `↕`、段距 `¶`、字体 `Aa`、对齐 `≡`。**以文本字形为主**（语义精确、`Aa` 已有先例、`sp` 随字号、零新依赖），`material-icons-extended` 仅在 E-Ink 真机出现 tofu（□）时按符号逐个兜底——坑 19 明示该库其它图标的镂空/细节未逐个核实，不要无条件全换。符号对读屏无意义，必须挂可访问名：`Text` 用 `Modifier.semantics { contentDescription = stringResource(...) }`（或 `clearAndSetSemantics`），复用现有 6 个字段名 key（`reader_typography_font_size` / `_line_height` / `_width` / `_paragraph_spacing` / `_font_family` / `_align`，中英已一一对应，无需新增 label key），不可硬编码（坑 11）。六个 section 只在 `sections` 列表定义一次、四形态共用，防逻辑漂移。

### v3 真机三症状修复（2026-11-19，模拟器鼠标操作反馈）

v2 静态评审与双 flavor 构建/单测全绿，但用户真机（模拟器鼠标）发现三问题，揭示**静态验证覆盖不到事件派发与可视窗口**。根因与修法：

1. **浮层难滚 / 显示不全（主因，代码可证）**：v2 浮层壳在「承载可滚面板的同一个祖先 Box」上挂 `pointerInput(Unit){ awaitEachGesture { awaitFirstDown(requireUnconsumed=false).consume(); do { awaitPointerEvent().changes.forEach{consume()} } while(pressed) } }`。`awaitPointerEvent()` 缺省走 `PointerEventPass.Main`（**父先子后**），祖先在子 `verticalScroll` 之前把整段手势 change 全量标为 consumed——而 Compose 滚动手势依赖 change 处于 **unconsumed** 才能建立 slop 与拖曳增量，于是「有 `verticalScroll` 却滚不动」；鼠标滚轮（`PointerEventType.Scroll`）同样被吞。叠加竖屏 `heightIn(max=0.55*maxH)` 偏小、横屏 `widthIn≤480dp` 使面板内 `maxWidth>=600` 两列恒 false 单列堆叠、`min=280dp` 在 220dp 多窗口溢出裁切（违反技能 `adaptive-screens.md` 220dp 最小宽 / 鼠标平滑滚动）。**修法**：吞触摸改 `awaitPointerEvent(PointerEventPass.Final)`（`Final` 子先父后）且只消费 `!isConsumed` 残留，`awaitFirstDown` 不再主动 consume——内层已消费的滚动 change 不被抢、空白处未消费事件才兜底吞掉不透传 WebView，「能滚」与「不透传」同时成立；Compose Foundation 1.6.1 `verticalScroll` 内含 `MouseWheelScrollNode` 原生处理滚轮且仅未消费时滚动，Final 修复后滚轮随之恢复（**不要**再加滚轮桥接，会双重滚动）。尺寸：竖屏去 `min=280dp`、上限 0.75/0.70 可用高 + `coerceAtMost(maxHeight)`；横屏放宽宽度 + 两列阈值 480dp。
2. **行高/段距看不到 `+/−`**：~~非独立 bug，修①后自愈~~ —— **该结论已被 v4 真机证据推翻，见下节**（真实根因是 M3 默认 `contentPadding` 把 48dp 按钮的内容宽吃成 0，与滚动无关）。
3. **字号滑块反直觉**：v2 的 `Slider(steps=3)` 只有当前档文本、鼠标难精确落档、E-Ink 上像进度条。**修法**：字号改 `+ / 档位文本 / −` 索引步进器（复用 `FONT_SCALES` 与 `emit()`，数据链路零改）、行宽改四档按钮（窄面板 2×2 兜底）。详见上方控件小节。⚠️ **行宽四档按钮已被 v5 废弃**（2×2 兜底正是用户「必须单行」投诉的来源，见 v5 小节③）。

**验证边界**：以上为静态代码审查 + 源码层分析（技能 `android-native-dev` 的 220dp / 鼠标滚动 / 48dp / 8dp 条款 × AGENTS 坑 12/13/15/17/18/20 逐条对照，见 I 岗诊断 `.workbuddy/reports/issue19-v3-diagnosis.md`）；鼠标实际手感与 Final-pass 真机滚动仍需设备复测。技能 `SKILL.md` 的 `Bottom Nav 80dp` / `versionNameSuffix` / Jetifier 三项冲突按 §0 判给 AGENTS（E-Ink 48dp 底栏、版本号唯一来源、仅 `useAndroidX`），不采纳。

### v4 真机证据：纠正 v3 的「②自愈」误判（2026-11-19）

v3 合入后仍被用户判「没改好」。本轮**真正上设备**（`Medium_Phone_API_36.0` 411×914dp @420dpi、`Medium_Tablet` 800×500dp @320dpi），用 `assembleStandardDebug` → `adb install` → `uiautomator dump`（取真实 bounds）→ `screencap` 像素采样 → `input mouse scroll` 复测，得到两条结论：

**（A）`+`/`−` 字形根本没渲染（v3 的「②自愈」判断错误）**
- 证据：面板打开时语义树里**不存在** `text="+"` / `text="−"` 节点，只有 `contentDescription='增大行距'` 等；`bounds` 为 `[886,721][1012,847]`（=48dp，尺寸正确）。截图 6× 放大后按钮内部**完全空白**；像素采样按钮主色 `(218,226,255)` = `primaryContainer`、描边 `(117,119,128)` = `outline`，**无任何字形像素**（对照：`A` 符号的字形色 `(73,93,146)` 在别处能采到，证明采样方法有效）。点击仍然生效（实测把行距从「跟随默认」点成 `1.4`）——所以用户「看得到框、点得动、不知点是加还是减」。
- 根因：`Modifier.size(48.dp)` 同时锁定宽高，而 M3 1.2.1 `ButtonDefaults.ContentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp)` → 内容可用宽 = `48 - 24 - 24 = 0` → `Text` 以 0dp 测量，字形不绘制。
- 修法：`TypographyStepper` / `TypographyIndexStepper` 六处 `OutlinedButton` 全部显式 `contentPadding = PaddingValues(0.dp)`；48dp 命中区由 `size` 保证（§4 触控红线不变）。
- **教训（写进排查流程）**：控件「看不见」时先 `uiautomator dump` 确认**字形节点是否存在**，再看布局/裁切/滚动。v3 只读代码得出「代码完整、随滚动自愈」，漏掉了「代码完整但渲染为 0 宽」这一类。

**（B）滚动已被 v3 修好，但「显示不全」另有独立成因**
- 证据：`input swipe` 与 `input mouse scroll 540 600 --axis VSCROLL,-3` 都能滚动面板，且画面 diff 的 bbox 只落在面板区域、**正文 WebView 像素不变** → Final-pass 方案同时满足「能滚」「不透传」「滚轮可用」，**确认保留、不得回退**。
- 但六段是「符号标题一行 + 控件一行」的两行结构（每段约 78–100dp，六段 ≈600dp），竖屏正文 Box 内一屏只见 3.5 段 —— 与滚动能力无关。
- 修法：`TypographySection` 改**单行**（符号固定 `28dp` 宽居左 + `Spacer(8.dp)` + 控件 `weight(1f)` 居右，`Row.heightIn(min = 48.dp)`），六段降到 ≈336dp 一屏可全见；浮层内边距 `16/12 → 12/8`，标题行两个 `TextButton` 加 `contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)`，避免横屏 ~400dp 浮层放不下标题与两个动作。
- 高度上限比例 0.75/0.70 经实测**有效**（面板可见区确实接近该比例），无需改高度链——问题只在每段占位。

**复测脚本（可复用）**：安装后 `adb shell input tap <Aa 坐标>` → `adb shell uiautomator dump /sdcard/ui.xml` → `adb pull` → 在 XML 里断言 `text="+"` 与 `text="−"` 节点存在且 bounds 在屏内；`adb shell input mouse scroll <x> <y> --axis VSCROLL,-3` 前后 `screencap` 求 diff，断言 bbox 不落在 WebView 区域。

### v5：按用户真机反馈重做交互范式（2026-11-20）

v4 之后用户在真机上仍报五个问题，逐条确认都是**范式层**而非实现细节问题：一个假的 drag handle、字号用定性词、行宽的四档按钮在窄面板会变两行、行宽的「默认」其实是最宽（与「宽」反序）、平板横屏浮层贴右侧中部与右上角 `Aa` 脱节。v5 的改法是「删掉犯错的可能」而不是打补丁。

**① 删除 `TypographyDockHandle`（直角灰色方块）**。它同时错四次：直角（M3 drag handle 是 `extraLarge` 圆角 pill）、8dp 厚（M3 是 4dp）、**不可拖**（M3 的 handle 只出现在可拖拽 sheet 上）、**位置在停靠边的反面**（竖屏 dock 在顶边却把条画在底边、横屏 dock 在右边却画在内侧左边，等于用图形叫用户往反方向拉）。改成合规 handle 也救不活：位置问题无解，且 `BottomSheetDefaults.DragHandle` 自带 `padding(vertical = 22.dp)`（挂一根 4dp 的条要吃掉 48dp 高度），做成真可拖又撞 E-Ink 无动画红线。改为贴右上角的锚定卡片后，浮层没有「可抓取的自由边」——「从哪来」由锚定位置本身表达。

**② 字号档位文案改数值百分比**：`85% / 100% / 120% / 150%`，即 `FONT_SCALES` 字面值 + `%`（`reader_typography_font_size_percent`，`%1$d%%` 中英同形）。
- 为什么不是 px：`ReaderTypographyPanel` 是**全局一处**设置，而默认档正文在手机是 17.6px、平板是 22.5px（差 28%），任何「看起来像字号」的整数必然在一类设备上说谎。
- 为什么不按设备动态算 px（最诱人但必须否决）：判据不同源。`tablet_styles.css` 的生效条件是 **WebView 视口** `(min-width:600px) and (min-height:480px)`，而 Kotlin 只有 `smallestScreenWidthDp`；本仓已有确定性反例——800×500dp 平板横屏正文 Box 高 ≈356px < 480，平板 CSS 不命中、正文回落到 14.08px 手机模型，Kotlin 却仍判平板。这正是坑 16「同一属性两个开关」的同源形态。
- 百分比是 `textZoom = 125 × fontScale/100` 的**输入比例**，跨设备精确，零新常量、零新真相源。

**③ 行宽四档改「窄 / 中 / 宽 / 全宽」，并把 `+/−` 索引步进器作为控件**（`WIDTH_EM = [0, 18, 21, 23]` + `WIDTH_STEP_ORDER = [1, 2, 3, 0]`）：
- **语义修正**（用户报的「默认比宽还窄」）：旧 UI 从左到右排「默认 / 窄 / 中 / 宽」，而「默认」= 不输出 `max-width` = **铺满可用宽**（最宽）。现在「全宽」显示在最右端。存储语义不变（索引 0 仍 = 不限，默认 `widthStep = 0` 输出的空 CSS 逐像素不变），只加一个展示序映射，旧持久化值 `0..3` 全部仍能解码（`ReaderTypographyCodec` 的 `clamp(0, WIDTH_STEP_MAX)` 不动）。
- **数值重算**：旧 `[0,24,32,40]` 在平板横屏 `40em = 950px > tablet_styles.css 的 max-width:900px` → 「宽」比「全宽」还宽（用户还没报的第二处反序）。v5 按通用单调性判据 `最宽显式档 × 最坏 emPx ≤ 样式表 cap` 反解：zone800 = `800/(18×1.88) = 23.64em`、zone900 = `900/(19×1.88) = 25.20em` → 全局安全整数 **23em**（`23 × 33.84 = 778 < 800`、`23 × 35.72 = 822 < 900`）。**24em 不采用**：在 zone800 下 `24 × 33.84 = 812 > 800`，仍反序 12px。
- **控件形态**（用户③「手机横屏必须单行」）：旧的四档按钮 `TypographySegmentedButtons` 的 `maxWidth < 268.dp` 2×2 降级就是两行的来源；而它不可救——M3 1.2.1 `SegmentedButton` 的宽度公式恒含 `maxOf(IconSize 18dp, iconWidth) + IconSpacing 8dp`（传 `icon = {}` 也收不回），四档中文固有宽 ≈267dp、英文 ≈366dp，两列控制区只有 226dp；退一步用四个 `OutlinedButton` 等分，每档文本预算仅 **42.59dp**（`198.34 − 3×4` 再 `÷4` 再减 `2dp×2`），`Narrow`/`Medium` 自身就要 42.0–42.6dp，**系统字号 1.15× 时必然裁切**（`sp` 随系统字号缩放）。改用现成的 `TypographyIndexStepper` 后文本槽有 ≈90dp（2.1 倍），**结构上不可能换行**，2×2 分支与整段控件代码一起删除。
- **已知取舍（必须写明）**：索引步进器一次只显示一档，失去「一眼看见四档全貌」，且要从「窄」走到「全宽」需连点 3 次。换来的是：单行不可破、与字号/行距/段距同构、任意系统字号下不裁切。
- **默认档为什么仍是「不限」**：它等价于当前 CSS 的实际输出（默认观感逐像素不变）；单调递增的末档必须是最大，「不限」就是上确界；`onReset` 写 `DEFAULT` 即回到最宽，符合直觉。若改成 18/21/23 之一，手机横屏默认会从 814 收窄到 ≤528（−35%），而用户这一轮没有一条抱怨「默认太宽」。
- **旧值语义变化**：旧 `1/2/3`（= 24/32/40em）升级后变成 18/21/23em，**只会更窄、方向一致**；该功能截至 `v1.2.2` 尚未发布（`v1.2.2` tag 树里没有 `ReaderTypography.kt`，v1.3.0 才发布），但用户测试机写过 `typo_width_step`，故不做存储重排、只加展示序。

**④ 浮层几何统一为「锚定右上 + 只封顶」**：四形态共用**一段** modifier——`align(Alignment.TopEnd)` + `widthIn(max = 560.dp.coerceAtMost(maxWidth))` + `heightIn(max = maxHeight)` + Final-pass 吞触摸。v2~v4 的「竖屏顶部下拉 / 横屏侧边滑出」两套形态、`isTablet`/`isLandscape` 判据、0.55/0.62 与 0.70/0.75 两个比例**全部删除**：
- **为什么 TopEnd**：M3 对「由某控件触发的弹层」的硬要求是 anchored to its anchor（同侧同角连续）。横屏旧形态贴 `CenterEnd` 中右侧，与右上角的 `Aa` 隔着正文、视线要跳一次——这就是用户「平板横屏浮层在右边很不符合直觉」的准确来源。`Aa` 并非 `actions` 最右（刷新按钮在其右侧约 48dp），560dp 宽的卡片上这点错位视觉可忽略；若后续用户仍觉得没对齐，再把 `Aa` 移到 `actions` 末尾（3 行改动）。
- **为什么 560dp**：M3 `BottomSheetDefaults.SheetMaxWidth = 640.dp`（全屏宽 sheet 上限）与 `DropdownMenuItemDefaultMaxWidth = 280.dp`（菜单上限）之间，且恰好让面板内 `maxWidth >= 480.dp` 的两列阈值可达（`560 − 24 = 536`）。窄屏（手机竖屏 391dp）被正文 Box 夹成满宽，等价于「顶部下拉」的观感但不需要单独分支。
- **为什么高度只封顶**：面板已改为内容包裹高度（单列 ≈376dp / 两列 ≈220dp）。比例上限在多数形态永不触发，只会制造「面板比内容高出一截空白」或「明明放得下却被截断」。手机横屏 standard + 三键导航时正文 Box 可用高仅 ≈175dp（两列 ≈220dp）→ 会滚动：这是「六项 × 48dp 触控 = 288dp」的物理下限，**正确解是保留 48dp 触控 + 内层滚动，不是缩控件**。
- **不按设备类别分化**：几何全部由「可用空间」连续推导，`isTablet` / `isLandscape` 在浮层里一个都不需要，从源头避开 `isTablet()`（`screenWidthDp >= 600`，手机横屏会被误判）的判据陷阱。判断「真为大屏适配 vs 把手机形态放大」的标准是几何是否由物理条件推导——旧 `0.55 × 1280 = 704dp` 侧栏正是反例（横向拉长 1.7 倍、六段仍单列）。**若将来确实要按设备分支，必须用 `smallestScreenWidthDp >= 600`。**
- ⚠️ **两列阈值余量很小**：手机横屏 914dp 下浮层宽 `560dp`（被夹取后）→ 面板内宽 536dp，只比 480dp 阈值高约 56dp；v4 的旧几何是 480.68dp（仅高 0.68dp）。**不要顺手微调浮层内边距或宽度上限**，否则两列会静默翻单列。

**⑤ 三条常被引用错的 M3 1.2.1 事实**（官方 sources jar + `javap` 核对，非记忆；避免下一轮再被引错）：
1. **没有** `BottomSheetDefaults.DragHandleWidth / DragHandleHeight / DragHandleColor`。`BottomSheetDefaults` 只有一个 `@ExperimentalMaterial3Api fun DragHandle(modifier, width, height, shape, color)`，默认值在 **`internal object SheetBottomTokens`**（32dp / 4dp / `onSurfaceVariant @0.4f` / `extraLarge` = 28dp pill），**app 代码不可引用**。
2. `MenuTokens.ContainerColor` 是 **`ColorSchemeKeyTokens.Surface`**（不是 `surfaceContainer`），`ContainerElevation = Level2 = 3dp` 且**同时**传给 `tonalElevation` 与 `shadowElevation`。E-Ink 下 `surfaceTint` 取 `primary` = 纯黑，`surfaceColorAtElevation(3dp)` 的 alpha ≈ 8.2% → 白底被压成 **≈#EBEBEB 灰**，再加 3dp 阴影；`LocalTonalElevationEnabled = false` 只能关掉灰底，**阴影与入场动画（`updateTransition` + scale/alpha tween）都无法从外部关闭**。⚠️ 注意 `LocalTonalElevationEnabled` 是**全局** composition local，不要为了一个菜单去关它（会影响全应用 elevation）。
3. **`EInkLightColorScheme` 未覆盖 `outline` / `onSurfaceVariant` / `outlineVariant` / `surfaceVariant`**，它们回落 `ColorLightTokens`：`outline = #79707E`、`onSurfaceVariant = #49454F` —— **即灰**。任何新引入的 M3 组件若不显式传色，在 E-Ink 上必出灰。v5 的做法是**组件数净减**（只删不加），因此这条不需要在浮层里额外处理。

**v5 的红线自检**：WebView 组合位置仍恒定（浮层是尾兄弟节点，WebView 仍在 slot 0）；`loadDataWithBaseURL` 仍在 `LaunchedEffect(htmlContent)`；恢复 Effect 的 key 仍只有 `pageLoadTick` / `sizeSignature`；排版表仍只写尺寸（本次未碰 `template.html` / CSS）；字号仍只走 `textZoom`；E-Ink 仍无动画、无 scrim、无灰底无阴影、底栏 48dp / 7 键；浮层开合仍不改变 WebView 测量尺寸（`widthIn`/`heightIn` 只约束浮层自身）；Final-pass 吞触摸**原样保留**（v3/v4 真机验证的滚动 + 滚轮 + 不透传三者同时成立，不得回退）。

**v5 待真机确认项**：① 手机横屏 standard + 三键导航下两列面板需滚动（E-Ink 303dp 可用高应一屏可见），需确认滚动手势与鼠标滚轮在 `TopEnd` 锚定下仍好用；② `TopEnd` 贴边后与顶栏的视觉衔接（正文 Box 现为 horizontal 4dp / vertical 6dp，浮层右缘内缩 4dp；v1.3.1 起，此前为 10dp；standard 现状是 `surface` 底 + 12dp 圆角 + 零 elevation，是否「像从顶栏长出来」需截图判断）；③ `Aa` 与浮层右缘约 48dp 的错位是否可忽略；④ 系统字号放大到 1.15× 时行宽步进器的档位文本是否完整（索引步进器结构上应无裁切，但需实测确认）。

### v6：行宽单位从 `em` 改为百分比（2026-11-20，推翻 v5 的数值模型）

**用户第二轮真机反馈**：平板上把行宽选到「宽」，正文依然很窄，「显示得非常不宽」。

**真机实测（800×1280dp 平板，WebView 700dp 宽，同一篇文章同一屏）**：

| 档位 | 实测正文宽 | 占 WebView |
| --- | --- | --- |
| 全宽 | 667dp | **95%** |
| 宽（v5 = 23em） | **280dp** | **40%** |
| 中（21em） | — | 约 37% |
| 窄（18em） | — | 约 29% |

一档之差 **2.4 倍**。四档按左留白实测严格单调递减（174 → 122 → 87 → 38dp），说明**顺序对了但绝对位置全塌**。

**根因（为什么 `em` 根本调不稳）**：`max-width` 加在 `body` 上，而 `body` 的字号与内边距在平板被多处放大：
1. `tablet_styles.css` 把 `body{font-size:18px}`（≥840px 视口 `19px`），本身已比手机 `2.2rem×6.4px = 14.08px` 大 28%；
2. 再乘 `WebSettings.textZoom`（默认档 1.25）；
3. WebView 还有 **text autosizing**，会按视口宽二次放大计算字号——实测反解每 em ≈ 24.3px，而按 `18 × 1.25` 应只有 22.5px；
4. `body` 自身有 32px（平板）/ 48px（≥840px）的 `padding`，且 `box-sizing: border-box` 让 `max-width` **包含** padding，实际文字区更小。

**这四条叠加后，`em` 的实际像素值既算不准也随设备/字号漂移**。v5 为了让「最宽显式档不超过 tablet cap」而把上限压到 23em（`800 / (18×1.88) = 23.64em`），这个约束在防反序上是对的，但代价是把所有档位都推到很窄的区间 —— 保住了单调性，牺牲了「宽真的要宽」。

**修法**：`WIDTH_EM = [0,18,21,23]`（em）→ **`WIDTH_PERCENT = [0,55,70,85]`（百分比）**，CSS 输出 `max-width:85%`。
- `max-width:百分比` 相对**包含块宽**（WebView 视口），**只参与布局计算、完全不经过字体渲染链路** → 四档在任何设备、任何字号下都稳定落在 55/70/85/100% 的等比位置。
- 单调性**天然成立**，v5 那套「按 cap 反解安全界」的 zone800/zone900 计算**全部不再需要**（对应单测已改为断言「显式档严格递增且都 < 100%」）。
- 另加一条防回退单测 `width css uses percent not em`：一旦有人改回 em/px 立刻失败。

**存储语义不变**：`widthStep = 0` 仍是「不限」（不输出 `max-width`）；`WIDTH_STEP_ORDER = [1,2,3,0]` 展示序不变；`ReaderTypographyCodec` 的 clamp 上限仍是 0..3，旧持久化值不崩（1/2/3 从 24/32/40em 变成 55/70/85%，方向一致、只会更宽）。

**量测方法教训**（供后续真机核对复用）：爬截图像素统计正文宽时，**不能取"行长中位数"**——中文断行导致行尾不齐，中位数严重低估；也**不能取全局最小左缘**——会被宽图或贴边元素污染。可靠做法是**只在稀疏文字行上统计左缘最大值**（正文居中则左留白 = 右留白），或直接对比同一篇文章在不同档位下的**相对**左留白变化。

### 浮层的四形态尺寸与位置（v2 定形、v3 尺寸微调；**已被 v5 统一右上锚定取代，仅存档**）

> ⚠️ **v5 起本节描述的 docking 与比例全部不再生效**（见上一节）。保留它是为了解释「为什么当初那样做」以及回归时不要重复踩坑；**不要**照本节恢复任何比例分支。

原占空间横条的 `BoxWithConstraints` 高度上限 `(maxHeight * 0.65f).coerceIn(160.dp, 360.dp)` 是为「正文按权重给的可用高」设计的（修长手机横屏可用高只剩约 200dp 会被裁），浮层改按**停靠边**给宽/高上限，`BoxWithConstraints` 改取**正文 Box 的可用宽高**（非全屏），任何比例都不溢出、内层 `verticalScroll` 保证内容可滚到底。

形态判据（关键修正）：

- 横/竖用 `LocalConfiguration.current.screenWidthDp > screenHeightDp`（当初写的是「复用 `AdaptiveLayoutHelper.isLandscape()` 口径」——该函数已于 2026-12-01 随 issue #35 删除，口径不变：屏幕级判定、随 `configChanges` 重组实时更新；v5 之后浮层已不再按形态分支，本行仅存档）。
- 手机/平板用 `LocalConfiguration.current.smallestScreenWidthDp >= 600`。⚠️ **当时特意不能复用 `AdaptiveLayoutHelper.isTablet()`**（它用 `screenWidthDp >= 600`，手机横屏宽约 780dp 会被误判成平板）；该函数已于 2026-12-01 随 issue #35 删除，这条警告从此没有对应的误用源，保留仅为记录「为什么当初不用 `screenWidthDp`」。`smallestScreenWidthDp` 才是设备类别，与坑 15 `tablet_styles.css` 用 `(min-width:600px) and (min-height:480px)` 排除手机横屏的思路一致。

| 形态 | docking | 尺寸（相对正文 Box 可用区） | 列数 / 与导航关系 |
| --- | --- | --- | --- |
| 手机竖屏 | 顶部下拉 | `fillMaxWidth()`；高上限按可用高 0.75 且 `coerceAtMost(maxHeight)`（**v3 去掉 `min=280dp` 硬下限**，220dp 多窗口会溢出裁切） | 单列；底栏仍在（不占底栏，坑 8） |
| 手机横屏 | 尾侧（end）滑出 | `fillMaxHeight()`；宽按可用宽 0.62 夹取（v3 放宽） | **v3 两列可达**（阈值 480dp）；无 NavigationRail |
| 平板竖屏 | 顶部下拉 | `fillMaxWidth()`（可受 800dp 内容宽约束居中）；高按可用高 0.70 夹取 | 两列（`maxWidth >= 480.dp`） |
| 平板横屏 | 尾侧（end）滑出 | `fillMaxHeight()`；宽按可用宽 0.55 夹取 | 宽 ≥ 480dp 两列；**首侧是 NavigationRail，浮层放尾侧避开**（坑 7/14） |

两列以 `maxWidth >= 480.dp` 判定（**v3 从 600dp 下调**：覆盖浮层壳宽上限 ≤600dp，600dp 阈值在横屏恒不可达、六段单列堆叠；480dp 使横屏可达两列）、六个 section 共用一份定义（延续防漂移要求）；docking 边画静态把手，浮层根不透明白底 + 2dp 黑框（E-Ink）/ M3 surface（standard）。展开态与六草稿 `rememberSaveable`，旋转后顶↔侧形态切换但展开态/草稿保留。

> 注：上表尺寸沿用调研建议值，具体数值可在实现时按真机复核调整；`configChanges` 保证旋转不重建，`windowSizeClass` 与形态判定都必须在组合体内实时算，勿在 `onCreate` 算一次。

### 存储与字体资产

六个独立 `typo_*` DataStore key + `ReaderTypographyCodec`（宽容 + clamp：缺失 / 空串 / 非数字 / NaN / 越界一律回落 DEFAULT，绝不把脏值传给 WebView 或 Slider）。`DataStoreManager` **只新增、不改既有公开签名**；`clearAll()` 用 `preferences.clear()` 自动清掉这些 key。

`assets/fonts/` 17.8MB（含 14.8MB `NotoSerifSC-Regular.ttf`）与唯一引用它们的 `magick.css` 已于 2026-12-01 从仓库删除（issue #20；`magick.css` 的 18 处 `@font-face` 全部指向 `.woff2`，而 `fonts/` 下 0 个 `.woff2`——引用本就是对不上的死链）。「衬线」选项仍用 CSS 系统字体族（`Georgia` / `Times New Roman` / `serif`）实现，**未启用 NotoSerifSC**；若将来要启用，见 [TECH_DEBT.md](../TECH_DEBT.md) B2 的恢复步骤（从 git `a18f20a` / `4aa903a` 取回字体 → 加 `@font-face` → 删掉 `ignoreAssetsPatterns` 的 `*.ttf` → 同步改 `AssetPackagingGuardTest`）。

### 验收判据（issue 原文）

三档字号 × 手机/平板 × 明/暗共 12 组合都生效（不出现「手机变了平板没变」）；调节后不重载、位置偏差 ≤1 屏、不误标已读；行距 1.4 / 2.0 极端值下引用块 / 代码块 / 表格不重叠；退出重进 / 杀进程保留、`clearAll()` 回默认；E-Ink 无动画、底栏仍 48dp、无残影；中英文案齐全无硬编码；双 flavor 单测 + assemble 通过。

**v5 / v6 追加的可脚本化判据（`ReaderTypographyTest` 已覆盖）**：

1. `WIDTH_STEP_ORDER.map { WIDTH_PERCENT[it] }` 严格递增且末位为 0（「全宽」在最右端）；
2. 展示序 ↔ 存储索引双向映射对 `0..3` 往返一致，越界输入回落「不限」而不是崩；
3. 旧持久化值 `widthStep = 0..3` 全部仍能解码（宽容 + clamp，不抛）；
4. ~~通用单调性判据：`最宽显式档 × 18px × 最高 textZoom ≤ 800`（zone800）/ `× 19px × ≤ 900`（zone900）~~ —— **v6 起废弃**：改用百分比后与字号/设备无关，反序在数学上不可能，该 cap 反解判据已无意义，替换为「显式档严格递增且都 < 100%」；
5. `buildCss()` 在展示序上 `max-width` 严格递增（把「UI 顺序」与「CSS 实际效果」焊死，防止改了一边忘另一边）；
6. **`width css uses percent not em`（v6 防回退）**：断言 `buildCss()` 输出 `max-width:85%`，且不含 `max-width:\d+em` / `max-width:\d+px` —— 一旦有人改回字号相关单位立刻失败；
7. 字号 `FONT_SCALES` 严格递增，且显示值（百分比）→ `textZoomFor` 严格单调、默认档仍是 125。
