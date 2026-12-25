# UI 差异说明（standard / eink）

> **L2 参考**（2026-12-23 按 HEAD `b5cff60` / `v1.4.1` 核实）。现行硬约束以 [AGENTS.md](../AGENTS.md) 为准；设计演进与回归证据见 [KNOWN_PITFALLS.md](./KNOWN_PITFALLS.md)，平板相关见 [TABLET_ADAPTATION.md](./TABLET_ADAPTATION.md)。路径相对，代码以文件 + 符号名定位。

## 1. 差异从哪来

`standard` 与 `eink` 的 UI 差异只有两条真实机制：

1. **编译期 `BuildConfig.IS_EINK` 条件参数**（每个 flavor source set 只有 `res/`，**没有任何 flavor Java/Kotlin**；无 DI、无工厂、无同名源码替换）。
2. **资源**：`app/src/{standard,eink}/res/values*/` 的 `strings.xml` 均无 string key；`standard/res/values/colors.xml` 为空，`eink/res/values/colors.xml` 仅 4 个全仓零引用的 `eink_*` 颜色（未生效）。`app_name` 由 `app/build.gradle.kts` 的 `resValue` 生成（`MiniRead` / `MiniRead E-Ink`），不写进主 `strings.xml`，不随语言切换。

所有用户可见文案与 `contentDescription` 走 `res/values`（英）+ `res/values-zh`（中），Kotlin 不硬编码。

## 2. 配色与主题

| 项 | `standard` | `eink` |
| --- | --- | --- |
| 入口 | `ui/theme/Theme.kt` 的 `MinireadTheme` | 同左，强制浅色并忽略 `darkTheme` / `dynamicColor` |
| 色方案 | Android 12+ 动态色（`dynamicLightColorScheme` / `dynamicDarkColorScheme`），否则 `LightColorScheme` / `DarkColorScheme`（`ui/theme/Color.kt` 的 `Purple40` / `PurpleGrey40` / `Pink40` 及 80 系列） | 固定 `EInkLightColorScheme`：`primary` = `Black`，`secondary` = `DarkGray`，`tertiary` = `Gray`，`background` / `surface` / `primaryContainer` / `secondaryContainer` / `tertiaryContainer` = `White`，`onPrimary` / `onSecondary` / `onTertiary` / `onBackground` / `onSurface` / `on*Container` = `Black`/`White`（其余 M3 token 回落默认浅色） |
| 深色模式 | 跟随系统 | 不支持；始终浅色 |
| 正文主题 CSS | `ReaderThemeResolver.isDarkMode(isEink=false, systemNightMode)` 选 `custom.css` / `customdark.css`，运行期随 `uiMode` 切换 | `ReaderThemeResolver.isDarkMode(isEink=true, ...)` 恒 false，正文恒浅色 |

- `ReaderThemeResolver.isDarkMode` 是**唯一判据**，两处调用点必须一致：`loadHtmlContentAsync`（首次注入）与 `ArticleWebView` 的 `LaunchedEffect(pageLoadTick, isDarkTheme)`（就地替换 `miniread-theme-css` 的 `textContent`，不重载 HTML）。
- `custom.css` 与 `customdark.css` 各保持 **0 处 `prefers-color-scheme`**，避免与 Kotlin 的 `Configuration.uiMode` 形成第二个开关（issue #12/#18）。
- **不要**把 E-Ink 写成「绝对零灰度」：`EInkLightColorScheme.secondary/tertiary`、`miniCardSecondaryColor()` 的 `DarkGray`、`BottomNavigationBar` 未选中图标的 `DarkGray`、`FeedWhitelistPicker` 未选中 Checkbox 的 `DarkGray` 都是有意保留的次层级表达。

## 3. 导航、顶栏与底栏

| 组件 | `standard` | `eink` |
| --- | --- | --- |
| 主顶栏（`MainActivity.MainContent` 的 `CenterAlignedTopAppBar`） | M3 默认高度、`titleLarge`、刷新图标默认 24dp、`Aa` 用 `titleMedium` | `Modifier.height(40.dp)`、`titleMedium`、刷新图标 18dp、`Aa` 用 `titleSmall` |
| 底部导航（`MainActivity.BottomNavigationBar`） | M3 默认高度（80dp）、`surface`、显示 `label`、默认图标尺寸与 `LocalContentColor` | `Modifier.height(48.dp)`、纯白底、`label = null`、20dp 图标、选中黑/未选中 `DarkGray` |
| 侧边导航（`AppNavigationRail`） | `surface` 容器、显示 `labelSmall` | 纯白容器、20dp 图标、不显示 `label` |

- 三个主入口（`Screen.Feeds` / `Screen.TodayEntryList` / `Screen.Categories`）的图标和标签共享同一份 `Screen.labelRes`；rail 与底栏的切换见 [TABLET_ADAPTATION.md](./TABLET_ADAPTATION.md)。
- **48dp 底栏红线**：`ArticleActionsBar` 在 E-Ink 下必须 `Modifier.height(48.dp)` + `tonalElevation = 0.dp` + 横向 `contentPadding = 0.dp` + 纯白底 + 顶部 2dp 黑线（`drawBehind`）；否则回落 M3 默认 80dp + Level2 灰底（历史回归点 `3707759`）。

## 4. 列表卡片、提示条与星标

### 列表卡片（`ui/MiniCard.kt`）

`MiniCard` 是 `FeedItem` / `CategoryItem` / `EntryItem` 双形态的**唯一**实现：

- `standard`：M3 `CardDefaults.cardColors()` 默认 token（`surfaceContainerLow` + 圆角 + 无边框）。
- `eink`：显式 `containerColor = Color.White`（防 `surfaceTint` 产生灰块）+ `Modifier.border(2.dp, Color.Black, MaterialTheme.shapes.medium)`；形状沿用 `MaterialTheme.shapes.medium`，未改为直角。
- 主标题 `miniCardTitleColor()`：`standard` 用 `primary`，`eink` 用 `Color.Black`；次要文字 `miniCardSecondaryColor()`：`standard` 用 `onSurface.copy(alpha = 0.7f)`，`eink` 用 `DarkGray`。
- `EntryItem` 滑动露出的操作提示背景不是 `MiniCard`：E-Ink 下为白底 + 2dp 黑框（`MaterialTheme.shapes.medium`），standard 为 `secondaryContainer`。

### 提示条（`ui/MinireadSnackbarHost.kt`）

全应用统一走 `MinireadSnackbarHost`，**禁止**直接 `SnackbarHost(hostState)`（M3 默认 `InverseSurface` 会在深色主题弹浅色条、在 E-Ink 浅色主题弹深色块）：

- `standard`：M3 `Snackbar`，`surfaceVariant` / `onSurfaceVariant`。
- `eink`：`EInkSnackbar` 自绘 `Surface(RectangleShape, Color.White, tonalElevation = 0.dp, shadowElevation = 0.dp, border = BorderStroke(2.dp, Color.Black))`，文字 `bodyMedium` 纯黑、可选 `TextButton` action；外层 `fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)`，无圆角/阴影/半透明/灰底。不能用 `Modifier.border` 套 M3 `Snackbar`（内部 12dp padding 会把边框推到容器外，阴影也无公开参数可关）。自绘版不支持 `withDismissAction`；`SnackbarHost` 自身淡入淡出仍保留。

### 星标（`ArticleDetailScreen.ArticleActionsBar`）

- `standard`：6 个操作图标 + 弹性占位 + 收藏 `Switch`（收藏态由 `Switch` 表达）。
- `eink`：7 键图标化等分（`weight(1f).fillMaxHeight()`，360dp 宽下单键约 51dp，满足 48dp 最小触控；不要改回固定 48dp + `SpaceBetween`，320dp 设备会溢出）：上一篇、下一篇、已读、未读、收藏、分享、外部打开；统一纯黑 tint、横向 `contentPadding = 0.dp`，不用 `Switch`。
- 收藏状态用 `Icons.Filled.Star`（已收藏）/ `Icons.Outlined.StarBorder`（未收藏，来自 `material-icons-extended`，版本由 Compose BOM 托管、**不写 version**）。**不能用 `Icons.Outlined.Star`**：`material-icons-core` 中它与 `Filled.Star` 是同一 path，画出来仍是实心；也不要自造 drawable/Canvas。
- 所有动作按钮的 `contentDescription` 走 `stringResource(R.string.article_action_*)`，E-Ink 不例外；边界不置灰（灰在 E-Ink 上是脏块）。

## 5. 阅读页 WebView 与正文

`ArticleWebView` 是同一份实现，E-Ink 条件分支仅限：

| 项 | `standard` | `eink` |
| --- | --- | --- |
| 垂直滚动条 | 默认显示 | `isVerticalScrollBarEnabled = false`（减少刷新残影） |
| 焦点设置 | 默认 | `isFocusable = true`、`isFocusableInTouchMode = true`，初始化 `post { requestFocus() }` + 500ms 延迟再次请求 + `requestFocusFromTouch()` |
| 音量键翻页 | 不启用 | `MainActivity.onKeyDown` 仅 `IS_EINK` 且 `ACTION_DOWN` + `repeatCount == 0` 时，对 `activeWebView` 执行 `scrollBy(0, -500)` / `(0, 800)` |
| 主题 CSS | `custom.css` / `customdark.css` 按系统 | 恒 `custom.css` |

- **音量键不依赖 `currentFocus`**：`ArticleWebView` 通过 `DisposableEffect` 调 `MainActivity.setActiveWebView(webView)` 登记、离开时传 `null` 清理。WebView 未登记时音量键保持系统默认行为，无用户开关。
- 共享部分：`textZoom = 125`（默认档）、`javaScriptEnabled = true`、`allowFileAccess = false`、`allowContentAccess = false`、`cacheMode = LOAD_NO_CACHE`、`useWideViewPort = true`、响应式 viewport / CSP / `tablet_styles.css` 无条件注入、阅读位置与重锚逻辑。正文图片由 WebView + CSS 渲染，没有 Coil/`AsyncImage` 图片管线，没有 CSS `grayscale()`。

## 6. 阅读排版浮层（v5 / v6，两 flavor 共用结构）

入口：`MainActivity.MainContent` 全局顶栏的 `Aa` IconButton，仅阅读页显示；`showTypographyPanel` 用 `rememberSaveable` 提升在 `MainContent`。`ArticleDetailScreen` 在正文 `Box` **尾兄弟节点**条件插入 `TypographyOverlay`（`ArticleWebView` 始终在 slot 0，绝不包进 `if/else`、绝不放到浮层之前）。

### 浮层几何与手势

- 四形态统一 `align(Alignment.TopEnd)`（贴正文右上角、`Aa` 正下方）；`widthIn(max = 560.dp.coerceAtMost(maxWidth))`、`heightIn(max = maxHeight)` 只封顶，按内容包裹高度，内层 `verticalScroll`。
- 吞触摸用 `Modifier.pointerInput` + `awaitPointerEvent(PointerEventPass.Final)` 只消费 `!isConsumed` 残留，保证面板内滚动 / 鼠标滚轮可用且空白处不透传 WebView（不得回退到默认 `Main` pass 全量 consume）。
- 无 `Dialog` / `ModalDrawer` / `Popup` / `DropdownMenu` / scrim / 半透明 / 阴影 / 入场动画 / drag handle；遮挡正文是既定取舍，目的之一是不压缩 WebView 高度（避免平板横屏跌破 480px 媒体查询守卫）。
- E-Ink 形态：`Surface(RectangleShape, Color.White, tonalElevation = 0.dp, shadowElevation = 0.dp, BorderStroke(2.dp, Color.Black))`；standard 用 `RoundedCornerShape(12.dp)` + `surface` + 零 elevation；**只换样式，不改分组、间距节奏、档位数或文案**。

### 控件与档位（`ui/ReaderTypographyPanel.kt` + `util/ReaderTypography.kt`）

六段按「符号字段 + 控件」**单行**排布（`TypographySection`：28dp 符号居左 + 8dp `Spacer` + `weight(1f)` 控件，`heightIn(min = 48.dp)`）。`BoxWithConstraints` 在 `maxWidth >= 480.dp` 时排两列（`sections.chunked(2)`）；560dp 浮层上限使面板内宽约 536dp，仅高于阈值 56dp，**不要顺手微调宽度上限或内边距**。六段只在 `sections` 列表定义一次，单/两列共用。

| 配置项 | 控件 | 值域 / 语义 |
| --- | --- | --- |
| 字号 | `TypographyIndexStepper` | `FONT_SCALES = [85, 100, 120, 150]`，档位文本是**数值百分比**（`85% / 100% / 120% / 150%`，`reader_typography_font_size_percent`）；走 `WebSettings.textZoom`，`textZoomFor` = `round(125 * fontScale / 100)`，默认 100 → 125 |
| 行距 | `TypographyStepper` | 1.4–2.0，step 0.1；`0f` 为 `UNSET = -1f`「跟随默认」（手机 1.6 / 平板 1.8） |
| 行宽 | `TypographyIndexStepper` | 存储 `WIDTH_PERCENT = [0, 55, 70, 85]`（0 = 不限，不输出 `max-width`），展示序 `WIDTH_STEP_ORDER = [1, 2, 3, 0]` → 「窄 / 中 / 宽 / 全宽」，`全宽` 在最右端；`buildCss()` 只输出 `max-width:百分比` + `margin:0 auto`，**不用 `em`/`px`**（v5 `em` 在平板上「宽」实测仅 280dp / 40%，与「全宽」667dp / 95% 差 2.4 倍，v6 改百分比后与字号、设备解耦，单调性天然成立） |
| 段落间距 | `TypographyStepper` | 0.8–2.0 em，step 0.1；同样有 `UNSET` 哨兵 |
| 字体族 | `TypographyTwoWaySwitch` | 无衬线（跟随 CSS）/ 衬线（系统 `Georgia,'Times New Roman',serif`） |
| 对齐 | `TypographyTwoWaySwitch` | 左对齐 / 两端对齐 |

- **48dp 触控与字形红线**：所有 `size(48.dp)` 的 `+`/`−` `OutlinedButton` 必须显式 `contentPadding = PaddingValues(0.dp)`，否则 M3 1.2.1 默认 24dp×2 内边距使内容宽为 0，`+`/`−` 字形不渲染（真机只看到空框、点击却生效）。到边界时忽略点击、**不置灰**。
- 按钮样式：standard 显式 `primaryContainer` 实色底 + `1.dp outline` 描边（防浅色主题「白底融白底」），圆角 8dp；E-Ink 白底黑字 + 2dp 黑框 + `RectangleShape`。两档 `Switch` 在 E-Ink 用白钮黑轨 / 黑钮白轨 + 黑边，选中侧标签黑底白字。
- 字段名用文本字形 `A / ↔ / ↕ / ¶ / Aa / ≡`，每个经 `clearAndSetSemantics { contentDescription = stringResource(...) }` 替换为字段名；`+`/`−`/`Switch` 的操作可访问名亦走 `stringResource`，`stringResource` 只在 `@Composable` 作用域提取。六个草稿全部 `rememberSaveable`。
- 配置持久化在 `DataStoreManager` 的 6 个 `typo_*` key，由 `ReaderTypographyCodec` 宽容解析 + clamp，脏值回落 `ReaderTypography.DEFAULT`；`clearAll()` 随 `preferences.clear()` 清除。
- **即时生效与阅读位置**：`LaunchedEffect(pageLoadTick, typography)` 区分「新页面首次应用」与「用户调节」；字号走 `textZoom`、其余尺寸由 `applyTypoCss` 就地替换 `<style id="miniread-typo-css">`（只写尺寸不写颜色，位于主题/平板表之后），**绝不重建 HTML**（`loadDataWithBaseURL` 只在 `LaunchedEffect(htmlContent)`）。用户调节时取改动前 `measureScrollSnapshot()` → 应用样式 → `delay(SCROLL_LAYOUT_SETTLE_DELAY_MS)` → `ReadingPositionResolver.resolve` → `scrollTo` 一次 + `scrollGuardUntil`。恢复 Effect 的 key 只有 `pageLoadTick` 与 `sizeSignature`，**绝不加 `typography` / `showTypographyPanel`**；浮层开合不改 WebView 尺寸，不触发重锚。

## 7. 隐藏设置 / 帮助页 / 白名单选择器

E-Ink 只换样式、不重排（`val eink = BuildConfig.IS_EINK`）：

- 仅隐藏设置页（`HiddenSettingsScreen`）自带顶栏 `40.dp` + `titleMedium` + 20dp 返回/帮助图标；帮助页（`SettingsHelpScreen`）保持默认 `CenterAlignedTopAppBar`，无高度/标题样式/图标尺寸分支，仅示例卡片换 E-Ink 边框配色。`shouldShowTopBar == false` 时主 `Scaffold` 的 `contentWindowInsets = WindowInsets(0)`（避免二次消费状态栏高度）。编辑态 `rememberSaveable`。
- `SettingsOutlinedButton`：直角（`RoundedCornerShape(0.dp)`）+ `BorderStroke(2.dp, Color.Black)` + 黑字 + 全零 elevation；主 `Button` 黑底白字 + 全零 elevation；`OutlinedTextField` 只改边框/光标/容器色，**error 语义色保留 M3 默认**。
- `Switch` 选中白钮黑轨、未选中黑钮白轨 + 黑边；确认 `AlertDialog` 用 `RoundedCornerShape(8.dp)` + 同 shape 的 `Modifier.border(2.dp, Color.Black, dialogShape)`（四角 shape 不一致会露出方框）。
- `FeedWhitelistPicker` 自绘 `Dialog`（不可换 `AlertDialog`，其 `text` 槽无内建滚动会触发无限高度约束）：`DialogProperties(usePlatformDefaultWidth = false)` + `Surface.heightIn(max = 560.dp)` + `Box(weight(1f, fill = false))`；E-Ink 白底零阴影 + `BorderStroke(1.dp, Color.Black)`（`RoundedCornerShape(16.dp)`），行项 56dp 触控、Checkbox 未选中 `DarkGray`；`feeds` 用 `observeAsState()` 可空重载区分「未加载」与「已加载为空」，不裁剪失效已选 id。
- `SettingsHelpScreen` 定位用 `scrollToItem` 瞬移，**不用** `animateScrollToItem`（E-Ink 拖影）；`?section=` 的 `navArgument` 必须有 `defaultValue = ""`。

## 8. 动画边界与红线（不要绝对化）

生产代码中**不存在** `if (BuildConfig.IS_EINK) snap() else spring()`，也没有全局禁用动画的开关。准确口径是「关键阅读、排版与设置交互刻意瞬切，E-Ink 不使用滑入/位移/拖影动画，也不用 scrim/阴影/半透明」：

- 排版浮层直接 `if (visible)` 组合，无 `AnimatedVisibility` / `animate*AsState`；阅读位置恢复与排版重锚均单次 `scrollTo`；帮助页定位用 `scrollToItem`。
- **仍存在的动画**：`EntryListScreen.EntryItem` 的 `AnimatedVisibility` 使用两 flavor 无分支的 `fadeIn(animationSpec = tween(300))` / `fadeOut(tween(300))`（E-Ink 分支只把滑动背景换成白底 2dp 黑框）；`SnackbarHost` 自带淡入淡出未改。因此不要写「全应用绝对零动画」。

## 9. 已删除 / 不得复活

`EInkConfig.kt` / `EInkUtils.kt`（2026-12-01 删除）、`assets/magick.css` 与 `assets/fonts/`（issue #20 删除）、旧 `TypographyDockHandle` / 比例分支 / `isTablet` 分支、`currentFocus` 版音量键翻页、Coil/`AsyncImage` 灰度图片管线均非现状。历史论证见 [KNOWN_PITFALLS.md](./KNOWN_PITFALLS.md)，删除记录见 [AGENTS.md](../AGENTS.md) §7；不要按 2025 年旧 UI 差异文档中的伪代码或建议回改。
