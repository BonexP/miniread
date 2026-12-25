# 平板适配说明

> **L2 参考**（2026-12-23 按 HEAD `b5cff60` / `v1.4.1` 核实）。现行硬约束以 [AGENTS.md](../AGENTS.md) 为准；历史演化（旧工具栏形态、比例分支、`isTablet` 分支、drag handle 的删除原因）见 [KNOWN_PITFALLS.md](./KNOWN_PITFALLS.md)。路径相对，代码一律以文件 + 符号名定位。

## 1. 机制总览

MiniRead 没有独立的平板构建变体：`:app` 单模块、两个 flavor（`standard` / `eink`）共用同一套响应式布局。平板相关代码集中在：

| 层 | 文件 / 符号 | 职责 |
| --- | --- | --- |
| 依赖 | `gradle/libs.versions.toml` 的 `material3WindowSizeClass`（1.2.1），`app/build.gradle.kts` 的 `libs.androidx.material3.window.size` | 提供 `WindowWidthSizeClass` |
| 导航判据 | `ui/adaptive/AdaptiveLayout.kt` 的 `AdaptiveLayoutHelper.shouldUseNavigationRail` | 只保留一个方法：`windowSizeClass >= WindowWidthSizeClass.Medium` |
| 侧边栏 | `ui/adaptive/NavigationRail.kt` 的 `AppNavigationRail` | 3 个主入口的 `NavigationRail` |
| 宿主布局 | `MainActivity.kt` 的 `MainContent` / `BottomNavigationBar` | 实时计算窗口尺寸、唯一 `NavHost`、底栏切换 |
| 阅读页视口 | `assets/template.html` + `ui/ArticleDetailScreen.kt` 的 `loadHtmlContentAsync` | 响应式 viewport meta、无条件注入 `tablet_styles.css` |
| 平板 CSS | `assets/tablet_styles.css` | 按 WebView 真实视口生效的媒体查询 |
| 排版浮层 | `ui/ArticleDetailScreen.kt` 的 `TypographyOverlay` + `ui/ReaderTypographyPanel.kt` | 覆盖式浮层，按可用空间连续自适应，不按设备类别分化 |

`AdaptiveLayoutHelper` 中已删除的 `isTablet` / `isLandscape` / `getContentMaxWidth` / `shouldUseTwoPane` 与 `NavigationType` / `ContentType` 枚举不复存在；不要按旧实施总结恢复它们（issue #35）。

## 2. 导航适配：WindowSizeClass + 单一 NavHost

- `MainActivity` 在 `AndroidManifest.xml` 声明了 `configChanges`（含 `orientation` / `screenSize` / `screenLayout` / `smallestScreenSize` / `uiMode` 等），旋转与分屏**不重建 Activity**。因此 `MainContent` 在组合体内调用 `calculateWindowSizeClass(context as Activity).widthSizeClass` 实时重算；**不能挪回 `onCreate` 单次计算**。
- `AdaptiveLayoutHelper.shouldUseNavigationRail(windowSizeClass)` 以 `WindowWidthSizeClass.Medium`（宽度 ≥ 600dp）为阈值。只要窗口宽度达标，**平板竖屏也显示 rail**，并非「仅平板横屏」。
- `MainActivity.MainContent` 的结构恒定为 `Scaffold → Row → Surface → NavHost`：
  - `if (useNavigationRail)` **只决定是否在 `Row` 内插入 `AppNavigationRail`**；
  - `NavHost` 只有**一份**（`startDestination = Screen.TodayEntryList.route`），rail 与手机共用；
  - `BottomNavigationBar` 仅在 `shouldShowBottomBar && !useNavigationRail` 时显示。
- **红线**：不得改回 `if/else` 两份 `NavHost`。历史上两份逐字相同的副本会在旋转时销毁重建整个内容子树（WebView 重载、滚动位置丢失）。
- `AppNavigationRail` 入口为 `Screen.Feeds` / `Screen.TodayEntryList` / `Screen.Categories`，图标与 `labelRes` 均来自 `Screen` 与 `res/values*/strings.xml`；导航参数用 `popUpTo(startDestinationId) { saveState = true }` + `launchSingleTop` + `restoreState`。E-Ink 下容器纯白、图标 20dp、不显示 `label`；standard 用 `MaterialTheme.colorScheme.surface` 与 `labelSmall`。
- `BottomNavigationBar` 三个入口同源；E-Ink 下 `Modifier.height(48.dp)`、纯白底、隐藏 label、20dp 图标（选中纯黑、未选中 `DarkGray`），standard 用 M3 默认高度与标签。

## 3. 阅读页响应式渲染（WebView + CSS）

### 3.1 HTML 模板红线（`assets/template.html`）

- `<meta name="viewport" content="width=device-width, initial-scale=1">`：布局视口改为真实设备宽度，旋转 / 分屏后按新视口重排。
- `<style>html { font-size: 6.4px; }</style>`：rem 基数（`16 × 0.4`），删除会让全部 rem 字号放大约 2.5 倍。
- `<meta http-equiv="Content-Security-Policy" content="script-src 'none'">`：正文按不可信 HTML 处理；主题与排版的运行期热更新、自动已读判定依赖原生 `evaluateJavascript`，改动 CSP 或升级 WebView 必须真机回归。
- 三个带 id 的样式槽（顺序不可变）：`miniread-theme-css`（主题表）、`miniread-tablet-css`（平板表）、`miniread-typo-css`（排版表，位于主题表与平板表**之后**，只写尺寸不写颜色）；`normalize` 槽无 id。其中**只有 theme 与 typo 是运行期就地刷新入口**（`applyThemeCss` / `applyTypoCss` 替换 `textContent`）；`tablet` 仅随 HTML 首次注入 `$tablet_css`，不做运行期就地刷新。

### 3.2 无条件注入与媒体查询

`loadHtmlContentAsync`（`ui/ArticleDetailScreen.kt`）读取 `tablet_styles.css` 并走进程级缓存 `cachedTabletCss`，通过 `$tablet_css` **无条件注入**；不在 Android 侧按 `screenWidthDp >= 600` 做条件注入。是否生效完全由 CSS 媒体查询按 WebView **真实视口**（CSS px ≈ dp）判定：

| 媒体查询 | 主要规则（`assets/tablet_styles.css`） |
| --- | --- |
| `(min-width: 600px) and (min-height: 480px)` | `body`：`max-width: 800px`、`margin: 0 auto`、`padding: 32px`、`font-size: 18px`、`line-height: 1.8`；`h1 40px` / `h2 32px` / `h3 24px`；`p` 段距 24px、两端对齐；图片、代码块、表格、列表的平板间距 |
| `(min-width: 840px) and (min-height: 480px)` | `body`：`max-width: 900px`、`padding: 48px`、`font-size: 19px`；`h1 48px` |

- 两条查询都带 `min-height: 480px` 高度守卫，用于排除手机横屏（WebView 内容区高度常仅 200~350px）。块内基准字号（`body` / `h1`–`h3` / `p`）用 `px`，`code` 为 `0.9em`、`table` 为 `0.95em`，均不依赖 `html` 的 rem 基数。
- 深色样式**不在** `tablet_styles.css`：由 `ReaderThemeResolver.isDarkMode(isEink, systemNightMode)` 整份选择 `customdark.css` / `custom.css`（`themeCssFor` 明/暗各缓存一份），两表各保持 0 处 `prefers-color-scheme`。深色平板覆盖在 `customdark.css` 中带 `body` 前缀；`tablet_styles.css` 的 `blockquote` 只写布局不写颜色（浅色平板配色在 `custom.css` 末尾平板断点块、位于基础规则之后）。
- 四份注入式 CSS（`normalize.css` / `custom.css` / `customdark.css` / `tablet_styles.css`）均无 `@font-face`，由 `app/src/test/` 的 `AssetPackagingGuardTest` 反向守卫；`assets/fonts/` 与 `assets/magick.css` 已删除（issue #20）。

### 3.3 两套判据相互独立

| 维度 | 判据 | 对象 | 典型表现 |
| --- | --- | --- | --- |
| 导航栏 | `WindowWidthSizeClass.Medium`（≥ 600dp） | 窗口宽 | 平板竖屏、宽屏手机横屏都可能显示 rail |
| 正文平板 CSS | 媒体查询宽 ≥ 600/840px **且** 高 ≥ 480px | WebView 视口 | 800×500dp 平板横屏正文 Box 高约 356px < 480px，rail 显示但平板 CSS 不命中，正文回落手机模型 |

反例说明「Kotlin 判平板、CSS 未命中」是真实存在的，因此**任何阅读排版逻辑都不能按设备类别推算 CSS 像素**（见 [KNOWN_PITFALLS.md](./KNOWN_PITFALLS.md) v5/v6）。

## 4. 阅读排版浮层与平板

排版入口 `Aa` 位于 `MainActivity.MainContent` 的 `CenterAlignedTopAppBar.actions`，仅 `isArticleDetail` 时显示；`showTypographyPanel` 在 `MainContent` 用 `rememberSaveable` 持有，传给 `ArticleDetailScreen`。浮层几何在手机与平板上**完全同一套**，由可用空间连续推导（v5/v6）：

- `TypographyOverlay` 是正文 `Box` 的**尾兄弟节点**：`ArticleWebView` 始终在 slot 0，组合位置恒定；浮层开合不重建 WebView、不改变 WebView 测量尺寸，因此不触发重锚，也不挤走正文高度（避免平板横屏跌破 480px CSS 高度守卫而真实重排）。
- 四形态统一 `align(Alignment.TopEnd)`（贴正文内容区右上角、`Aa` 正下方）；`widthIn(max = 560.dp.coerceAtMost(maxWidth))`、`heightIn(max = maxHeight)` **只封顶不按比例**，面板按内容包裹高度，内层 `verticalScroll` 接管超高内容。
- `ReaderTypographyPanel` 内 `BoxWithConstraints` 以 `maxWidth >= 480.dp` 决定单列 / 两列（`sections.chunked(2)`）。560dp 宽度上限使面板内宽约 536dp，只比阈值高 56dp：**不要顺手微调浮层宽度上限或内边距**，否则会静默翻单列。
- 六段单行排布（`TypographySection`：28dp 符号 + 8dp `Spacer` + `weight(1f)` 控件，`heightIn(min = 48.dp)`）；所有 48dp 步进按钮显式 `contentPadding = PaddingValues(0.dp)`，否则 M3 默认 24dp×2 内边距会把 `+`/`−` 字形压成 0 宽。
- 吞触摸在 `PointerEventPass.Final` 只消费 `!isConsumed` 残留，保证内层滚动 / 鼠标滚轮可用且空白处不透传给 WebView；无 `Dialog` / `ModalDrawer` / `Popup` / `DropdownMenu` / 半透明 scrim / 阴影 / drag handle / 入场动画。
- 字号档位文案为数值百分比（`FONT_SCALES = [85, 100, 120, 150]`，走 `WebSettings.textZoom`）；行宽档位 `WIDTH_PERCENT = [0, 55, 70, 85]`，展示序 `WIDTH_STEP_ORDER = [1, 2, 3, 0]`（窄/中/宽/全宽），`buildCss()` 只输出 `max-width:百分比` + `margin:0 auto`（索引 0 不输出）。这保证百分比与字号、设备解耦，在平板不会重现 v5 `em` 模型「选宽反而不宽」的反序问题。详细控件与语义见 [UI_DIFFERENCES.md](./UI_DIFFERENCES.md)。

旧比例分支（0.55/0.62/0.70/0.75）、双形态停靠、`TypographyDockHandle`、`isTablet` 分支均**已删除**，仅作历史记录见 [KNOWN_PITFALLS.md](./KNOWN_PITFALLS.md)。

## 5. 旋转 / 分屏与阅读位置

- `loadDataWithBaseURL` 只在 `LaunchedEffect(htmlContent)` 执行；收藏 toggle 等仅重组场景不会重载页面。
- 恢复 Effect 的 key **只能是 `pageLoadTick` 与 `sizeSignature`**（`LocalConfiguration` 的 `screenWidthDp`/`screenHeightDp`）；绝不能加入 `content` / `savedPosition` / `entryId` / `typography` / `showTypographyPanel`。
- 真·页面加载与纯布局变化分开处理：仅 `sizeSignature` 变化时先 `delay(SCROLL_LAYOUT_SETTLE_DELAY_MS)`，再交 `ReadingPositionResolver.needsRestoreAfterLayoutChange` 判断原生落点是否已正确，正确则**绝不 `scrollTo`**（期望日志 `Layout change: native position ok ... skip restore`），否则按文档比例换算恢复一次并置 `scrollGuardUntil`。
- `measureScrollSnapshot()` 的 `contentHeight` 不乘 `scale`；滚到底判定中的 `contentHeight * scale` 是既有口径，改动其一必须同步另一处。`onPageFinished` / `onRelease` 的强制补记不许用 `scrollY == 0` 覆盖已保存位置。

## 6. 构建与回归入口

```bash
./gradlew assembleStandardDebug
./gradlew assembleEinkDebug
```

人工回归要点（需在真机 / 模拟器执行，本文不代表已重新跑过）：

1. 宽 ≥ 600dp（含平板竖屏）显示 `AppNavigationRail`，窄于 600dp 显示 `BottomNavigationBar`；旋转时 rail / 底栏切换且正文不重载（logcat 不应出现新的 `Page finished loading`）。
2. 平板 CSS 媒体查询按 WebView 视口生效；用 800×500dp 之类矮横屏核对 480px 高度守卫确实排除平板样式。
3. 打开 `Aa` 浮层：右上锚定、单/两列切换、面板滚动与鼠标滚轮可用、点击空白处不透传正文；E-Ink 下纯白底 + 2dp 黑框、无 scrim / 阴影 / 动画。
4. 调节字号 / 行距 / 行宽：即时生效、不重载 HTML、阅读位置按文档比例重锚、不误标已读；旋转 / 分屏后位置保持。
