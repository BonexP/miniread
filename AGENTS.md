# AGENTS.md — MiniRead 仓库 AI 开发指令

> 本文件是本仓库对 AI Agent 的**唯一权威开发指令**。冲突时：**本文件 > 第三方技能／工具自带的通用规范 > 通用最佳实践**；外部技能的模板代码、尺寸量值、Gradle 配置与本文件冲突时无条件以本文件为准，不折中、不按技能改项目；技能覆盖不到之处才可采纳，且仍须通过本项目构建与双 flavor 单测。
> 本文只保留**当前有效**的机制、路径、硬约束、红线与链接。完整论证／历史回归点见 [doc/KNOWN_PITFALLS.md](doc/KNOWN_PITFALLS.md)；jj / git 命令、回退与实测见 [doc/VC_WORKFLOW.md](doc/VC_WORKFLOW.md)；技术债状态与已删除/已了结区见 [TECH_DEBT.md](TECH_DEBT.md)；发布操作 runbook 见 [.agents/skills/miniread-release/SKILL.md](.agents/skills/miniread-release/SKILL.md)。
> 路径一律为仓库相对路径；代码定位用**符号名／文件名**，不写易漂移的行号。核对快照：2026-12-23，HEAD `b5cff60`（v1.4.1）。

---

## 0. 硬约束与红线（唯一清单，动手前先读）

### 0.1 外部技能优先级

- 第三方技能（如市场安装的 `android-native-dev`）不会自动更新；重装或升级后必须重新核对它是否仍建议以下与本项目冲突的做法，**一律拒绝**：在 flavor 里写 `versionNameSuffix`、把底栏写成 80dp（本项目 E-Ink 硬性 48dp）、开启 `android.enableJetifier=true`（本仓库只开 `useAndroidX`）。已知冲突与证据见 KNOWN_PITFALLS 附录 A。

### 0.2 不可改的红线

#### 版本、构建、签名与发布

- **版本号唯一来源**：`app/build.gradle.kts` 的 `appVersionName` / `appVersionCode`，当前 **1.4.1 / 141**。只在真源维护；仅 debug 允许 `-debug` 后缀（`debugVersionSuffix`），**禁止**在 flavor 或 release buildType 加 `versionNameSuffix`。
- **构建形态**：debug `isMinifyEnabled=false`；release `isMinifyEnabled=true` + `isShrinkResources=true`。仅当环境变量 `KEYSTORE_FILE` 非空且文件存在（`hasReleaseKeystore`）时 release 才使用正式签名配置；否则**回退 debug 签名**，只允许用于本地回归/构建验证，禁止作为发布产物。正式发布由 CI 解码 keystore，并由 `release.yml` 的 **`Verify release signing`** 闸门把关：拒绝缺失/空 keystore 与缺失 APK；`zipalign -c -p 4`；`apksigner verify --print-certs`；拒绝 `Android Debug` 证书；要求两个 APK 的签名证书 SHA-256 与解码后 release keystore 的 SHA-256 一致。**不得削弱或删除该闸门**。
- 🚫 **推送远程（含 `git push origin main`）、打／移动／删除 tag、创建 GitHub Release 每次均需用户明确授权**，上次获授权不等于本次默认授权。`v*` tag 由 git 以**附注 tag** `git tag -a` 创建；禁止 `jj tag set`（只能产轻量 tag，会降级附注），避免 `jj git push --all`。`release.yml` 只由推送 `v*` tag 触发、只读 `github.ref_name`，不依赖附注本身。发布顺序与授权见 §9、§10.1。
- 当前 `app/build.gradle.kts` **没有** `androidResources.ignoreAssetsPatterns`；`assets/fonts/` 与 `assets/magick.css` 已从仓库删除（见 TECH_DEBT 删除区），不要再引用已不存在的配置。

#### 文案与资源

- **所有用户可见文案外置**：可见文本、`contentDescription`（无障碍）、Snackbar／Toast、对话框标题与按钮一律走资源。`app/src/main/res/values/strings.xml`（英文默认）与 `app/src/main/res/values-zh/strings.xml`（中文）的 key 必须逐字一致、同步增删；**禁止在 Kotlin 里硬编码中/英文字面量**。
- `stringResource()` 只能在 `@Composable` 作用域调用；在 `onClick`、协程 lambda、`AlertDialog` 的 `confirmButton` 等非 `@Composable` lambda 中先提取成 `val`。导航标签走 `@StringRes labelRes`（`Screen` / `NavigationRail`）。
- **不要定义 `app_name`**：它由 Gradle `resValue("string", "app_name", ...)` 按 flavor 生成（品牌名不随语言切换，属预期）。flavor 专属文案若需要，放 `app/src/{standard,eink}/res/values*/` 并保持双语同步；当前 flavor 的 strings/colors 实际为空或未被引用，见 §1。

#### E-Ink 与 Compose UI

- **Compose 侧 E-Ink 恒浅色**：`ui/theme/Theme.kt` 的 `EInkLightColorScheme` 强制浅色，忽略动态色与系统深色（standard 在 API 31+ 用动态色、跟随系统深色）。
- **E-Ink 底栏与导航尺寸**：`ArticleDetailScreen` 的 `BottomAppBar` 在 E-Ink 下必须 `Modifier.height(48.dp)` + `tonalElevation = 0.dp` + `contentPadding`（E-Ink 横向为 0、7 键 `weight(1f)` 均分；standard 6 键、横向 8dp）。回归点提交 `3707759`。`MainActivity.BottomNavigationBar` 的 E-Ink 分支为 48dp、纯白底、隐藏文字标签、20dp 图标；`ui/adaptive/NavigationRail.kt` 的 `AppNavigationRail` E-Ink 为纯白底、20dp 图标、无文字标签。
- **动画／灰度边界（不要绝对化）**：关键阅读、排版浮层与设置控件**刻意不使用动画**；但生产代码**没有** `snap()` / `spring()` 调用，也**没有全局禁用动画或灰度**。当前唯一显式 Compose 动画是 `ui/EntryListScreen.kt` 的 `EntryItem` 滑动删除背景 `AnimatedVisibility(fadeIn(tween(300)), fadeOut(tween(300)))`，**未按 flavor 区分**；`SnackbarHost` 自身淡入淡出保留。E-Ink 允许灰阶：`EInkLightColorScheme` 含 `DarkGray` / `Gray`，`MiniCard` 次要文字与底栏未选中项用 `DarkGray`。文档不得写「E-Ink 完全无动画／零灰度」。
- **统一提示条**：必须走 `ui/MinireadSnackbarHost.kt`，**禁止**直接写 `SnackbarHost(hostState)`（M3 1.2.1 默认 `InverseSurface` 反色，深色下发白、E-Ink 下变深色块）。standard 用 `surfaceVariant` / `onSurfaceVariant`；E-Ink 自绘 `Surface(RectangleShape, color = White, tonalElevation = 0.dp, shadowElevation = 0.dp, border = BorderStroke(2.dp, Black))`，内层文字 `bodyMedium`、无圆角／阴影／半透明／灰底。自绘版不支持 `withDismissAction`（全仓 `showSnackbar(...)` 均为单参，要支持须先补实现）。
- **列表卡片**：统一走 `ui/MiniCard.kt`（E-Ink 白底 + 2dp 黑框；standard 走 M3 token）；E-Ink 次要文字 `DarkGray` 是允许的灰阶。滑动背景不是卡片，不得改为复用 `MiniCard` 改变几何。
- **星标**：已收藏 `Icons.Filled.Star`，未收藏 `Icons.Outlined.StarBorder`。`StarBorder` 来自 `material-icons-extended`（`gradle/libs.versions.toml` 中无 version 字段，由 Compose BOM 托管；`implementation(libs.androidx.material.icons.extended)`）。**不要**用 `Icons.Outlined.Star`（core 中与实心同 path），不要自造 drawable／Canvas。

#### 阅读页 WebView（HTML / CSS / 主题）

- `assets/template.html` 必须保留：`<meta name="viewport" content="width=device-width, initial-scale=1">`；`html { font-size: 6.4px; }` rem 基数（删除会让 rem 字号放大 ~2.5 倍）；CSP `<meta http-equiv="Content-Security-Policy" content="script-src 'none'">`；四个 style 槽的顺序 `normalize`（无 id）→ `miniread-theme-css` → `miniread-tablet-css` → `miniread-typo-css`（排版表必须在主题表／平板表之后），不要改 id。
- `assets/tablet_styles.css` 必须由 `loadHtmlContentAsync` **无条件注入**（走进程级缓存 `cachedTabletCss`），禁止按 `screenWidthDp` 条件注入；媒体查询必须带高度守卫 `(min-width:600px) and (min-height:480px)` 与 `(min-width:840px) and (min-height:480px)`。`custom.css` 与 `customdark.css` 各自保持 **0 处 `prefers-color-scheme`**（主题表由 Kotlin 整份选表，CSS 再判一次是第二个开关，issue #18 曾致对比度 1.34:1）。
- 跨表深色覆盖走 `body` 前缀（主题表在 `<head>` 先于平板表，同优先级会被后者覆盖）；`tablet_styles.css` 的 `blockquote` 不写任何颜色（只留布局），浅色平板 `blockquote` 配色在 `custom.css` 末尾平板断点块且必须在基础 `blockquote` 之后，深色在 `customdark.css`。
- 修改 CSP 或升级 WebView **必须真机回归**主题深浅切换、排版即时生效、自动已读——这些热更新依赖原生 `evaluateJavascript`，按 Chromium 语义不受页面 CSP 限制，不同 OEM WebView 可能有差异。
- **主题唯一判据**：`util/ReaderTheme.kt` 的 `ReaderThemeResolver.isDarkMode(isEink, systemNightMode)`（E-Ink 恒浅色、standard 跟随系统）。两处调用点都必须走它：`loadHtmlContentAsync` 首次注入，以及 `ArticleWebView` 的 `LaunchedEffect(pageLoadTick, isDarkTheme)` 运行期就地刷新（`applyThemeCss` 只替换 `miniread-theme-css` 的 `textContent`）。
- **字体**：`app/src/main/assets/` 仅 `custom.css`、`customdark.css`、`normalize.css`、`tablet_styles.css`、`template.html` 五个文件；四份注入式 CSS（`custom.css` / `customdark.css` / `tablet_styles.css` / `normalize.css`）与 `template.html` 全部 **0 处 `@font-face`**。`AssetPackagingGuardTest` 反向守卫「无 `@font-face`、`fonts/` 与 `magick.css` 不回来」；衬线档只用系统字体族 `Georgia, 'Times New Roman', serif`，未启用 `NotoSerifSC`。将来启用自定义字体按 TECH_DEBT 删除区 B2 步骤同步改守卫测试（当前无 `ignoreAssetsPatterns` 可删）。
- **加载**：`loadDataWithBaseURL` 必须留在 `LaunchedEffect(htmlContent)` 内（`ArticleWebView`）；绝不放到组合体主体，否则收藏 toggle 等重组会重载丢位置。
- **阅读位置**：恢复 `LaunchedEffect` 的 key **只能是 `pageLoadTick` 与 `sizeSignature`**，不得加 `content` / `savedPosition` / `entryId` / `typography` / `showTypographyPanel`。真页面加载（`pageLoadTick`）走比例恢复兜底；仅 `sizeSignature` 变（旋转/分屏）先过 `ReadingPositionResolver.needsRestoreAfterLayoutChange`（文档比例半屏容差），原生落点正确则**绝不 `scrollTo`**，不得用 `scrollY > 0` 弱判据。`onPageFinished` / `onRelease` 的强制补记**不得用 `scrollY == 0` 覆盖**已保存位置。`measureScrollSnapshot()` 的 `contentHeight` **不乘 `scale`**（写入/恢复同口径）；滚到底判定里的 `contentHeight * scale` 是既有并存口径，改一处须同步另一处。`resolve()` 贴底吸附仅在 `saved.viewportHeight` 可信（`0 < viewport <= contentHeight`）时生效。`AndroidView.onRelease` 顺序：先 `recordScrollPosition(force = true)`，再 `stopLoading`/`about:blank`/`destroy`，不得颠倒。
- **响应式**：视口按真实设备宽度响应式渲染，重排由 CSS 媒体查询决定，不要在 Kotlin 侧复制一份「是否平板」判据来绕过恢复逻辑。

#### 导航、自适应与加载宿主

- **单一 `NavHost`**：调用位置恒定为 `Row → Surface → NavHost`，起始路由 `TodayEntryList`；`if (useNavigationRail)` 只切换是否插入 `AppNavigationRail`，**不得改回 if/else 两份 NavHost**，也不得为了隐藏顶栏在 content 里写 `if/else` 包 `NavHost`。
- `AdaptiveLayoutHelper` 只剩 `shouldUseNavigationRail(windowSizeClass)`：`windowSizeClass >= WindowWidthSizeClass.Medium` 即用 rail（宽度 ≥600dp 的平板竖屏也用 rail）。`calculateWindowSizeClass(context as Activity).widthSizeClass` 必须在 `MainContent` 组合体内实时计算，**不得挪回 `onCreate` 单次计算**。
- `MainActivity` 的 `android:configChanges`（`orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|density|uiMode`）**不得删除**；依赖配置刷新的非 Compose 代码需自行在 `onConfigurationChanged` 处理。
- **E-Ink 音量键翻页**：`MainActivity.onKeyDown` 仅在 `BuildConfig.IS_EINK`、`ACTION_DOWN`、`repeatCount == 0` 时读取 `activeWebView` 滚动（上一页 −500／下一页 +800）；`activeWebView` 由 `ArticleDetailScreen` 通过 `setActiveWebView` 登记，离开页只解登记、不碰 view；该登记／清理不得删。

#### 阅读页排版（issue #19；现行 v5 形态 + v6 行宽）

- **六项全局配置**：字号、行距、行宽、段落间距、字体族、对齐；全部持久化、即时生效、不打断阅读位置。排版表 `<style id="miniread-typo-css">` **只写尺寸不写颜色**，位于主题表／平板表之后。**绝不重建 HTML**：`applyTypoCss` 只就地替换 `miniread-typo-css` 的 `textContent`；`loadDataWithBaseURL` 只在 `LaunchedEffect(htmlContent)`。把排版拼进 `loadHtmlContentAsync` 会触发重载、阅读位置归零。
- **入口与浮层形态**：`Aa` 在 `MainActivity` 的 `CenterAlignedTopAppBar` 的 `actions`，仅阅读页（`isArticleDetail`）显示；`showTypographyPanel` 提升到 `MainContent` 并用 `rememberSaveable`，经参数传入 `ArticleDetailScreen`。浮层是正文 `Box` 的**尾兄弟节点**（在 `ArticleWebView` 之后），**绝不**把 WebView 包进 `if/else` 或把浮层放到 WebView 之前。四形态统一 `align(Alignment.TopEnd)`；壳用 `BoxWithConstraints` 取正文 Box 可用宽高，`widthIn(max = 560.dp.coerceAtMost(maxWidth))` + `heightIn(max = maxHeight)` **只封顶**，内层 `verticalScroll`；不按设备类别／宽高比分支，不用 `isTablet` / `isLandscape`（今后确需设备分支只能用 `smallestScreenWidthDp >= 600`）。遮挡正文是既定取舍。两列阈值 `maxWidth >= 480.dp`；手机横屏面板内宽约 536dp、余量小，不要顺手微调 560dp 上限或浮层内边距 12/8dp。
- **浮层禁用项**：不用 Dialog / ModalDrawer / Popup / DropdownMenu（scrim／灰底／阴影／入场动画），不做动画（直接条件显示，无 `snap()`）、无 scrim、无阴影、无 drag handle（`TypographyDockHandle` 已删，不要恢复）。不透明白底吞触摸：`pointerInput` **必须在 `PointerEventPass.Final` 只消费 `!isConsumed` 的残留事件**，绝不能用默认 `Main` pass 全量 consume（会堵死内层 `verticalScroll` 和鼠标滚轮）。E-Ink 只换黑白直角样式，不改档位数、间距节奏、`rememberSaveable`。
- **六段单行排布**：`TypographySection` 符号固定 `28dp` 宽居左 + `Spacer(8.dp)` + 控件 `Modifier.weight(1f)`，`Row.heightIn(min = 48.dp)` 垂直居中；六个 section 只在 `sections` 列表定义一次、各形态共用；两列模式用 `Box(Modifier.weight(1f)) { section() }`，不要层叠。浮层内边距 `horizontal = 12.dp, vertical = 8.dp`；标题行「恢复默认／关闭」`contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)`。
- **控件**：行距 1.4–2.0、段距 0.8–2.0（step 0.1，`UNSET = -1f` 表示跟随 CSS 默认）用 `+ / 值 / −` 步进器；字号与行宽四档都用 `+ / 档位文本 / −` 索引步进器（v5 起同构，边界忽略点击不置灰）；字体族、对齐两档用 `Switch` + 左右双标签。全部 `size(48.dp)` 步进器按钮必须显式 `contentPadding = PaddingValues(0.dp)`（M3 默认水平 24dp×2 会把内容宽吃成 0，`+`/`−` 字形不渲染）；触控命中区仍为 48dp。standard 的 `+ / −` 按钮必须显式实色底 + 描边（`primaryContainer`/`onPrimaryContainer` + `BorderStroke(1.dp, outline)`），不得用默认透明 `outlinedButtonColors()` + `border = null`；E-Ink 走白底黑字直角 2dp 黑框。不要用 `Slider`、不要恢复四档按钮。
- **字号**：`FONT_SCALES = [85, 100, 120, 150]`，档位文本是数值百分比（`reader_typography_font_size_percent`，`85% / 100% / 120% / 150%`），不是定性词、不按设备算 px。只走 `WebSettings.textZoom`：`BASE_TEXT_ZOOM = 125`，`textZoomFor(fontScale) = round(125 × fontScale / 100)`（默认 100 → 125；四档 → 106 / 125 / 150 / 188）。CSS 里改字号会出现「手机变了平板没变」，禁止。
- **行宽**：`WIDTH_PERCENT = [0, 55, 70, 85]`（索引 0 = 不限，不输出 `max-width`）；展示序 `WIDTH_STEP_ORDER = [1, 2, 3, 0]` → 窄／中／宽／全宽（`全宽` 恒在最右端）；UI 文案走中英资源，不能出现「默认最宽而宽更窄」。CSS 行宽只用 `max-width:百分比` + `margin:0 auto`，不写死 `width`，**不得回退 `em` / `px`**。字体族用 `Georgia,'Times New Roman',serif`，不引入字体文件。
- **样式与语义**：字段符号 字号 `A`／行宽 `↔`／行距 `↕`／段距 `¶`／字体 `Aa`／对齐 `≡`，以文本字形为主，每个符号挂 `contentDescription = stringResource(reader_typography_*)`（复用字段名 key，`clearAndSetSemantics`／`semantics`），不可硬编码；`material-icons-extended` 仅在 E-Ink 真机出现 tofu 时逐个兜底。六个草稿与档位索引 `rememberSaveable`（坑 17）。
- **重锚**：排版用独立 `LaunchedEffect(pageLoadTick, typography)`，区分新页面首次应用与用户调节。调节路径：改动前 `measureScrollSnapshot()` → 应用 `textZoom` 与 `applyTypoCss` → `delay(SCROLL_LAYOUT_SETTLE_DELAY_MS)`（150ms）→ `ReadingPositionResolver.resolve(before, latest)` → `scrollTo` **一次** + `scrollGuardUntil = now + SCROLL_GUARD_MS`（300ms）防误判滚到底标已读；归一化落盘。恢复 Effect 的 key 绝不加 `typography` / `showTypographyPanel`。
- **存储**：六个独立 `typo_*` DataStore key + `ReaderTypographyCodec`（宽容 + clamp：缺失／空／非数字／NaN／越界回落 DEFAULT 或 UNSET）；`clearAll()` 用 `preferences.clear()` 一并清除；`DataStoreManager` **只新增、不改既有公开签名**。

#### 隐藏设置 / 帮助 / 订阅源白名单

- **编辑态必须 `rememberSaveable`**：`HiddenSettingsScreen` 的 `enabled`、`domainsText`、`feedIdsText`、`refererRulesText`（及弹窗标志）——点「?」跳帮助页会离开组合，普通 `remember` 返回时四个字段全丢。
- `shouldShowTopBar == false` 时 `Scaffold` 的 `contentWindowInsets = WindowInsets(0)`，避免内层二次消费状态栏多出空白；不要用 content 里的 `if/else` 包 `NavHost`。
- **`FeedWhitelistPicker` 不能换成 `AlertDialog`**（M3 1.2.1 `text` 槽无内建滚动，`LazyColumn` 会撞 `infinite maximum height constraints`）：自绘 `Dialog` + `Surface.heightIn(max = 560.dp)` + `Box(Modifier.weight(1f, fill = false))` + `DialogProperties(usePlatformDefaultWidth = false)`。`feeds` 必须用 `observeAsState()` 的可空重载区分「尚未加载」与「已加载为空」；两种状态都**不许裁剪已选 id**，失效 id 必须在「可能已删除」分区显式展示并允许取消。
- 帮助页定位用 `scrollToItem`（瞬移），**不要** `animateScrollToItem`（E-Ink 拖影）；`?section=` 的 `navArgument` 必须 `defaultValue = ""`。
- 诊断只能调用 `InterceptionSettingsCodec.splitEntries`，不得另写 split；`FieldReport.validCount`、`InterceptionSettings.isActive` 由单测锁死，改任一侧须同步另一侧。
- **E-Ink 只换样式、不重排**（issue #16）：差异全走 `val eink = BuildConfig.IS_EINK` 条件参数；不加分组卡片、不改间距节奏／文案／`rememberSaveable`／`contentWindowInsets`。隐藏设置页（`HiddenSettingsScreen`）固定取值：顶栏 `Modifier.height(40.dp)` + `titleMedium`、返回／帮助图标 20dp；次要按钮走私有 `SettingsOutlinedButton`（0dp 直角 + `BorderStroke(2.dp, Black)` + `contentColor = Black`）；主 `Button` 黑底白字 + 全零 elevation；`OutlinedTextField` 只改边框／光标／容器色，**error 语义色保留 M3 默认**；`Switch` 选中白钮黑轨／未选中黑钮白轨 + 黑边。帮助页（`SettingsHelpScreen`）保持默认顶栏，仅示例卡片有 E-Ink 边框配色。
- `AlertDialog` 无 `border` 参数：黑框写 `Modifier.border(2.dp, Black, shape)`，`shape` 必须与内部 `Surface` 完全同为 `RoundedCornerShape(8.dp)`（落在 `BasicAlertDialog` 外层 Box，圆角不一致四角露方框）。`OutlinedTextFieldDefaults.colors(...)` 未传项保持 token 默认（`supportingText` 仍是 `onSurfaceVariant` 灰），不要顺手改纯黑。

#### 存储、架构、安全与测试

- **单模块 `:app`、MVVM、单一 `MinifluxViewModel`、无 DI、无 Repository**：ViewModel 直接调用 `RetrofitInstance.api`；除非用户明确要求，不引入 Hilt／Koin／Dagger，不新造 DI／工厂层。纯逻辑抽 `util/` 并配纯 JVM 单测。
- **Flavor 机制**：差异用 `BuildConfig.IS_EINK`（布尔）条件参数与编译期资源／`resValue`；不按运行时反射或 `BuildConfig.FLAVOR_TYPE` 字符串做业务分支。当前 `standard` / `eink` source set **只有 `res/`**、无任何 flavor Java／Kotlin；真实生效的差异只有 `BuildConfig.IS_EINK` 与 `resValue app_name`（`FLAVOR_TYPE` 仅由 Gradle 生成，当前源码零消费；详见 §1）。
- **`DataStoreManager` 是唯一存储门面，既有公开签名不可改**（历史唯一例外：issue #37 经用户授权删除两个零消费方 Flow `getBaseUrlFlow` / `getApiTokenFlow`；不得再增删既有公开签名）。token 走 `SecureTokenStore`（EncryptedSharedPreferences，含旧明文 token 迁移）；DataStore 与 secure prefs 在 `res/xml/backup_rules.xml` 和 `res/xml/data_extraction_rules.xml` 中均被整体排除（云备份 + 设备迁移）。因此 `InterceptionClipboardFormat` 的 4 行 `key=value`（`enabled` / `domains` / `feedIds` / `refererRules`，末尾无换行）是唯一跨设备备份手段，**格式不得变动**。
- **定向拦截**：默认中性（关闭、域名／白名单／Referer 全空），不存任何真实实例地址或硬编码地址（`InterceptionExamples` 只从当前 baseUrl 派生）。`InterceptionConfig.matchesBaseUrl` 的 `contains(ignoreCase = true)` + `target.isBlank()` 保护语义不得改；`refererFor` 顺序敏感取首个命中。`InterceptionRuntime.isInterceptionActiveFor` 四条件全真：总开关开、目标域名非空、`feedId` 在白名单、baseUrl 命中任一目标域名；每次请求读 `InterceptionRuntime` 最新快照。`ArticleDetailScreen.interceptWebRequest` 用单例 `interceptionHttpClient` 自行重发：只处理 http(s)、异常／非 2xx／空 body 关闭响应并回退 WebView 默认加载；MIME/charset 走 `InterceptMime`（Content-Type → 扩展名 → `application/octet-stream`；二进制 encoding 为 null）。改动拦截必须回归图片加载与定向拦截。
- **网络安全**：`res/xml/network_security_config.xml` 的 `base-config cleartextTrafficPermitted="true"` 显式允许明文（自建 Miniflux 常为局域网 http），不要随意收紧；WebView `allowFileAccess = false`、`allowContentAccess = false`；外部打开只接受 http(s) 链接。
- **测试**：纯逻辑单测全在 `app/src/test/`，纯 JVM + JUnit4，**禁用 `android.*` / `org.robolectric`**；当前 19 个测试文件、**284 个用例**。两个 workflow 都运行 `testStandardDebugUnitTest` + `testEinkDebugUnitTest`。UI 冒烟测试在 `app/src/androidTest/java/com/i/miniread/ui/ListItemSmokeTest.kt`，共 5 例：`categoryItem_rendersTitle_andClickFires`（渲染 + 断言点击回调）、`feedItem_rendersTitle` 与 `entryItem_rendersTitle`（仅渲染断言，不测点击）、`readerPanel_rendersAllSixSections`、`readerPanel_plusMinusGlyphsExist`。跑法 `./gradlew connectedStandardDebugAndroidTest`，需要 `~/.android/debug.keystore(.lock)` 文件访问（沙箱默认拒绝，须显式放开）。UI 测试不得写死中英文案（跟随设备语言），用 `context.getString(R.string.xxx)`；不得用 `assertIsDisplayed()` 断言排版面板内容（超一屏 + 强制绘制易触发 `ReferenceQueueDaemon ... HardwareRenderer` 超时）。
- **历史数值不改写**：`CHANGELOG.md` 的旧测试链与历史结论、`RELEASE_NOTES.md` 的 v1.4.1 快照是历史记录，不回溯同步；改测试只同步当前口径（本文两处版本号、§3 的用例数）。

---

## 1. 项目概览

MiniRead 是基于 **Jetpack Compose + Material 3** 的 Miniflux（自建 RSS）Android 阅读客户端。单模块 `:app`、MVVM、唯一 `MinifluxViewModel`、无 DI、无 Repository。

| 项 | 当前取值 |
| --- | --- |
| 语言／构建 | Kotlin 1.9.10；AGP 8.4.0；Gradle wrapper 8.6；`composeOptions.kotlinCompilerExtensionVersion = "1.5.3"`；无 KSP |
| UI | Jetpack Compose；Compose BOM `2024.02.00`；`material3` 1.2.1；`material-icons-extended` 无 version（BOM 托管） |
| 网络／存储 | Retrofit 2.11.0 + Gson Converter + OkHttp `logging-interceptor` 4.12.0；DataStore Preferences 1.0.0；`androidx.security.crypto` 1.1.0-alpha06；`androidx.preference` 1.2.1 保留（被 `SettingsFragment` 引用） |
| SDK／JVM | namespace `com.i.miniread`；minSdk 25 / targetSdk 34 / compileSdk 34；Java source/target 1.8、`jvmTarget = "1.8"` |
| 版本 | 真源 `app/build.gradle.kts` 的 `appVersionName` / `appVersionCode`，当前 **1.4.1 / 141**；仅 debug 加 `-debug` 后缀，release 无后缀 |

### 两个 flavor

| flavor | applicationId | `app_name` | `BuildConfig.FLAVOR_TYPE` | `BuildConfig.IS_EINK` |
| --- | --- | --- | --- | --- |
| `standard` | `com.i.miniread` | MiniRead | `"standard"` | `false` |
| `eink` | `com.i.miniread.eink`（`applicationIdSuffix = ".eink"`） | MiniRead E-Ink | `"eink"` | `true` |

- 两个 applicationId 不同，可同机共存；Manifest 只引用 `@string/app_name`，主 `strings.xml` 不定义 `app_name`。
- **flavor 现状（已核实）**：`app/src/standard` 与 `app/src/eink` 只有 `res/`，没有 Java／Kotlin；两边的 `values/strings.xml` 与 `values-zh/strings.xml` 均无 string key，`standard/res/values/colors.xml` 为空，`eink/res/values/colors.xml` 仅 4 个 `eink_*` 颜色且全仓零引用。当前真正生效的差异来自 `BuildConfig.IS_EINK` 条件参数与 Gradle `resValue app_name`；`FLAVOR_TYPE` 仅在 Gradle 生成，当前源码零消费，不属于生效差异。同名资源覆盖机制仍在，但目前没有实际非空覆盖项。不要再宣称存在 `EInkConfig` / `EInkUtils` / `FlavorUsageExample` / `flavor_*` / 独立 flavor 代码目录。
- 构建与签名事实见 §0.2「版本、构建、签名与发布」；`app/build.gradle.kts` 当前没有 `androidResources.ignoreAssetsPatterns`。

---

## 2. 常用命令与 CI

> Windows 可用 Git Bash 的 `./gradlew` 或 `gradlew.bat`；CI 在 Linux、JDK 17 上运行。完整命令矩阵见 [doc/QUICK_BUILD_REFERENCE.md](doc/QUICK_BUILD_REFERENCE.md)。

| 任务 | 命令 |
| --- | --- |
| 单测（双 flavor） | `./gradlew testStandardDebugUnitTest testEinkDebugUnitTest` |
| 构建 Debug | `./gradlew assembleStandardDebug` / `./gradlew assembleEinkDebug` |
| 构建 Release（R8 + 资源收缩） | `./gradlew assembleStandardRelease` / `./gradlew assembleEinkRelease` |
| Lint（双 flavor） | `./gradlew lintStandardDebug lintEinkDebug` |
| UI 冒烟（需模拟器 + debug keystore 访问） | `./gradlew connectedStandardDebugAndroidTest` |
| 本地 clean 全量验证 | `./gradlew clean assembleStandardRelease assembleEinkRelease testStandardDebugUnitTest testEinkDebugUnitTest` |

- 产物路径：`app/build/outputs/apk/{standard,eink}/{debug,release}/app-<flavor>-<buildType>.apk`；CI Release 会重命名为 `MiniRead-<flavor>-<tag>.apk`。
- 改动 `assets/`、资源或打包配置后测量 APK 体积必须先 `clean`（增量缓存会让已删除资产仍留在包内，读数虚高）。改中文文档用 UTF-8 无 BOM + `edit` 工具或 .NET 显式 UTF-8，不要用 PowerShell 5.1 默认编码 `Get-Content | Set-Content`。

### CI 实际行为

| 文件 | 触发 | 行为 |
| --- | --- | --- |
| `.github/workflows/build.yml` | push / PR 到 `main`、`develop`；`workflow_dispatch` | 所有触发：`testStandardDebugUnitTest testEinkDebugUnitTest`、`lintStandardDebug lintEinkDebug`、`assembleStandardDebug`、`assembleEinkDebug`，上传两个 debug APK artifact。仅 PR：另跑 `assembleStandardRelease` + `assembleEinkRelease` 验证 R8／资源收缩可编译（无 keystore，自动回退 debug 签名，仅构建验证）。仅 `workflow_dispatch`：额外 `ui-smoke` job 启动 API 34 AVD 运行 `connectedStandardDebugAndroidTest`（5 例）。 |
| `.github/workflows/release.yml` | 仅 push `v*` tag | 解码 `KEYSTORE_BASE64` 到 `$RUNNER_TEMP/my-release-key.jks` 并导出 `KEYSTORE_FILE`；先跑双 flavor 单测；再以 `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD` / `KEYSTORE_FILE` 构建两个 release APK；执行 **`Verify release signing`** 闸门（见 §0.2：缺 keystore／缺 APK 即失败、`zipalign -c -p 4`、`apksigner verify --print-certs`、拒绝 Android Debug、比对 keystore 证书 SHA-256）；重命名为 `MiniRead-standard-${github.ref_name}.apk` / `MiniRead-eink-${github.ref_name}.apk`；`softprops/action-gh-release@v2` 创建 GitHub Release。 |

---

## 3. 目录地图

### source set

| source set | 内容 |
| --- | --- |
| `main` | 共享代码与资源。`app/src/main/java/com/i/miniread/` 共 **41 个 `.kt`**：根包 2（`MainActivity.kt`、`SettingsFragment.kt`）、`network/` 1、`ui/` 14（9 Screen + 5 辅助）、`ui/adaptive/` 2、`ui/theme/` 3、`util/` 18、`viewmodel/` 1；另有 `res/`、`assets/`。 |
| `standard` | 仅 `res/`：`values/strings.xml`、`values-zh/strings.xml`、`values/colors.xml`（当前为空或仅占位注释）。 |
| `eink` | 仅 `res/`：`values/strings.xml`、`values-zh/strings.xml`（当前空）、`values/colors.xml`（4 个未被引用的 `eink_*` 颜色）。 |
| `test` | 纯 JVM 单测，19 个文件、**284 个用例**；禁用 `android.*` / Robolectric。 |
| `androidTest` | `ui/ListItemSmokeTest.kt` 5 例 UI 冒烟（描述与限制见 §0.2「测试」）。 |

`app/src/main/assets/` 当前仅 5 个文件（`custom.css`、`customdark.css`、`normalize.css`、`tablet_styles.css`、`template.html`）；`assets/fonts/`、`assets/magick.css` 已删除，不在仓库内。

### 包职责

| 路径 | 职责 |
| --- | --- |
| `MainActivity.kt` | Compose 宿主；`sealed class Screen` 路由；顶栏 `CenterAlignedTopAppBar`（刷新 action、`Aa` 排版入口仅阅读页）、`BottomNavigationBar`、`AppNavigationRail` 与**单一 NavHost**；`windowSizeClass` 在 `MainContent` 实时计算；E-Ink 音量键 `onKeyDown` / `activeWebView`。 |
| `SettingsFragment.kt` | `PreferenceFragmentCompat` 读 `res/xml/preferences.xml`；历史遗留、当前无入口（§7 禁区）。 |
| `ui/` Screen（9） | `LoginScreen`、`FeedListScreen`、`CategoryListScreen`、`EntryListScreen`、`TodayEntryListScreen`、`SubFeedScreen`、`ArticleDetailScreen`（WebView + 底栏 + 拦截 + 阅读位置 + 排版）、`HiddenSettingsScreen`（连点顶栏标题 7 次进入）、`SettingsHelpScreen`（纯说明）。 |
| `ui/` 辅助（5） | `FeedWhitelistPicker`（白名单多选自绘 Dialog）、`MiniCard`（列表卡片双形态唯一实现）、`MinireadSnackbarHost`（全应用统一提示条）、`ReaderTypographyPanel`（排版浮层与六段控件）、`SettingsHelpContent`（帮助页元数据，只放资源 id）。 |
| `ui/adaptive/` | `AdaptiveLayout.kt`：`AdaptiveLayoutHelper.shouldUseNavigationRail(windowSizeClass)`；`NavigationRail.kt`：`AppNavigationRail`。非必要不改。 |
| `ui/theme/` | `Color.kt`、`Theme.kt`（`EInkLightColorScheme`、`MinireadTheme`、dynamicColor/深色判据）、`Type.kt`。 |
| `viewmodel/MinifluxViewModel.kt` | 唯一 `AndroidViewModel`：全部 API 调用、LiveData 状态、已读／收藏／翻篇／排序／阅读位置。 |
| `network/MinifluxApi.kt` | `interface MinifluxApi`（所有 `v1/...` 接口）+ 数据类（`Feed` / `Entry` / `Category` / `EntriesResponse` 等）+ `object RetrofitInstance`（`initialize(baseUrl)` / `api`）。 |
| `util/`（18） | `ArticleHtml`、`DataStoreManager`、`DomainHelper`、`FeedSelection`、`FeedSorter`、`InterceptionClipboardFormat`、`InterceptionConfig`、`InterceptionDiagnostics`、`InterceptionExamples`、`InterceptionRuntime`、`InterceptionSettings`（含 `InterceptionSettingsCodec`）、`InterceptMime`、`ReaderTheme`、`ReaderTypography`（含 `ReaderTypographyCodec`）、`ReadingPosition`（`ReadingPositionResolver` / `ReadingPositionPolicy`）、`SecureTokenStore`、`ServerUrl`、`TimeWindow`。 |
| `app/proguard-rules.pro` | release R8 规则；仍含两条不存在的 `com.i.miniread.model.**` keep（活跃债 TECH_DEBT B1）。 |
| `res/xml/` | `network_security_config.xml`（明文流量白名单）、`backup_rules.xml`、`data_extraction_rules.xml`（排除 DataStore 与 secure prefs）、`preferences.xml`（历史遗留）。 |

---

## 4. 当前机制要点（实现索引）

- **数据流**：`DataStoreManager`（Preferences DataStore）存 base_url、feed 排序、拦截 4 个 `intercept_*` key、6 个 `typo_*` key；token 由 `SecureTokenStore` 加密保存并迁移旧明文；`InterceptionRuntime` 持有拦截配置与 baseUrl 内存快照（启动 `load()`、登录／切换实例后 `refreshBaseUrl()`、保存后 `save()`／`reset()`）；`ReaderTypography` 通过 `DataStoreManager.getReaderTypographyFlow()` 驱动排版。
- **主题**：standard 跟随系统深浅色并在 API 31+ 用动态色；E-Ink 恒 `EInkLightColorScheme`。WebView 主题由 `ReaderThemeResolver` 整份选 `custom.css` / `customdark.css` 并经 `applyThemeCss` 就地替换；排版由 `applyTypoCss` 就地替换。
- **导航**：`calculateWindowSizeClass(context as Activity).widthSizeClass` → `AdaptiveLayoutHelper.shouldUseNavigationRail` → 条件显示 `AppNavigationRail` 或 `BottomNavigationBar`；两者共用唯一 `NavHost`。不要把这段再复制到别处。
- **阅读页**：`ArticleDetailScreen.ArticleWebView` 负责加载、主题/排版热更新、滚动写入与恢复、`shouldInterceptRequest` → `interceptWebRequest`；`recordScrollPosition` / `measureScrollSnapshot` / `ReadingPositionResolver` / `ReadingPositionPolicy` 实现持久化与恢复；禁止破坏 §0.2 的 key 与口径。
- **纯逻辑与测试**：`ServerUrl`（地址规范化）、`InterceptMime`、`InterceptionConfig` / `InterceptionSettingsCodec` / `InterceptionDiagnostics` / `InterceptionExamples`、`ReaderTheme`、`ReaderTypography`、`ReadingPosition`、`FeedSelection`、`FeedSorter`、`ArticleHtml`、`DomainHelper`、`TimeWindow` 等均有纯 JVM 单测；`AssetPackagingGuardTest` 守卫注入式 CSS 无 `@font-face` 且字体资产不回来。

---

## 5. 常见任务定位路径

| 我要做 X | 改哪些文件／注意 |
| --- | --- |
| 加新页面／改路由 | `MainActivity.kt` 的 `sealed class Screen` + 唯一 `NavHost` + 新建 `ui/XxxScreen.kt`；遵守 §0.2 导航红线。 |
| 改定向拦截参数（域名／白名单／Referer） | 应用内隐藏设置页 `ui/HiddenSettingsScreen.kt`（「?」直达 `ui/SettingsHelpScreen.kt` 10 小节；白名单 `ui/FeedWhitelistPicker.kt`，底层仍写回逗号分隔文本）；存储 `util/DataStoreManager.kt` 的 4 个 `intercept_*` key；解析／判定 `InterceptionSettings.kt` / `InterceptionConfig.kt` / `InterceptionRuntime.kt`；消费 `ui/ArticleDetailScreen.kt` 的 `interceptWebRequest`；诊断 `InterceptionDiagnostics.kt`；帮助元数据 `SettingsHelpContent.kt` 与 `settings_help_*` 文案。 |
| 改 E-Ink 行为 | 运行期判 `BuildConfig.IS_EINK`（当前无 flavor 专属 Java/Kotlin，只有 `res/` 占位；如需新 flavor 资源走同名资源覆盖并同步双 flavor）；遵守 §0.1 的外部技能裁决与 §0.2 的 E-Ink 红线。 |
| 加／改界面文案 | `app/src/main/res/values/strings.xml` + `values-zh/strings.xml`（key 逐字一致）；flavor 专属放 `app/src/{standard,eink}/res/values*/`；不定义 `app_name`；见 §0.2 文案红线。 |
| 加依赖 | `gradle/libs.versions.toml` + `app/build.gradle.kts`；不要把 BOM 托管的库写死 version；不新增 DI。 |
| 加纯逻辑 + 单测 | 纯函数放 `util/`；测试放 `app/src/test/java/com/i/miniread/`，JUnit4、禁 `android.*` / Robolectric。 |
| 改阅读页排版 | 配置／纯逻辑 `util/ReaderTypography.kt` + `util/DataStoreManager.kt` 6 个 `typo_*` key；CSS 槽 `assets/template.html` 的 `miniread-typo-css` 与 `ui/ArticleDetailScreen.kt` 的 `applyTypoCss` / 排版 Effect；面板 `ui/ReaderTypographyPanel.kt`；文案 `reader_typography_*`；红线见 §0.2 排版全节。 |
| 改主题／配色 | `ui/theme/Color.kt`、`Theme.kt`、`res/values/{colors,themes}.xml` 与 flavor 的 `res/values/colors.xml`；阅读正文颜色只归 `custom.css` / `customdark.css`；注意 TECH_DEBT D1/D3。 |
| 改 token / baseUrl 存储 | `util/DataStoreManager.kt`（公开签名不可改）+ `util/SecureTokenStore.kt`；不要破坏备份排除与剪贴板导入格式。 |
| 改 API 接口 | `network/MinifluxApi.kt`（接口与数据类同文件）。 |
| 发新版本 | 读 `.agents/skills/miniread-release/SKILL.md`；改 `app/build.gradle.kts` 两个版本 extra → 同步本文两处版本口径、`README.md`、`doc/README.md`、`doc/BUILD_FLAVORS_GUIDE.md` → 跑 `.agents/skills/miniread-release/scripts/check-release.sh`（Git Bash／Linux）或 `.agents/skills/miniread-release/scripts/check-release.ps1`（Windows）只读自检 → §9 发布流程（每次推送／tag／Release 需用户明确授权）。 |

---

## 6. 约定规范（非红线部分）

- 新增／修改纯逻辑优先抽到 `util/` 并补纯 JVM 单测；新界面一律 Compose，不要恢复 `SettingsFragment` 入口或引入 AppCompat。
- 依赖版本集中在 `gradle/libs.versions.toml`；不要为 `material-icons-extended` 写 version（BOM 托管）；不要为了让 R8 安静而重新加入 `-keep class androidx.compose.**` 全量规则（v1.2.1 已删过，见坑 3）。
- 明文流量由 `res/xml/network_security_config.xml` 显式允许；云备份排除见 `backup_rules.xml` / `data_extraction_rules.xml`；不要随意放宽或收紧。
- 新增测试导致例数变化时只同步 §0.2 与 §3 的当前值，不改历史记录；发布前用 `.agents/skills/miniread-release/scripts/check-release.sh` 或 `.agents/skills/miniread-release/scripts/check-release.ps1` 校验文档版本口径与测试例数。
- 提交与 VCS 走 §10；版本控制属于 jj + git colocated，不要凭纯 git 习惯操作。

---

## 7. 禁区（当前有效；已删除／已了结项在 TECH_DEBT 删除区）

| 禁区 | 原因／处理 |
| --- | --- |
| `util/InterceptionConfig.kt` 的判定语义 | `matchesBaseUrl` 的 `contains` + `target.isBlank()` 非空白保护不得改（空串会让「未配置」变「拦截一切」）；`refererFor` 顺序语义不得改。 |
| `ui/adaptive/` | 平板适配已完工，非必要不改；`AdaptiveLayoutHelper` 现只剩 `shouldUseNavigationRail`，旧 `isTablet` / `isLandscape` / `getContentMaxWidth` / `shouldUseTwoPane` / `NavigationType` / `ContentType` 已删除（issue #35），不得重建。 |
| `SettingsFragment.kt` + `res/xml/preferences.xml` + `androidx.preference` 依赖 | 保留现状（无入口），不要据此新建设置入口；应用主题是 platform `android:Theme.Material.Light.NoActionBar`，不支持 AppCompat，新界面一律 Compose。依赖虽标「未使用」，但 Fragment 仍 import `PreferenceFragmentCompat`，删依赖会连带触碰禁区，不得以清理为名删除。 |
| `.workbuddy/` | 本机私有目录，已被 `.gitignore` 忽略，不改不提交。 |
| `.jj/` | jj colocated 工作目录；不要删除、不要写进 `.gitignore`（jj 自动生成 `.jj/.gitignore`，git 已能忽略）；仓库级配置不在 `.jj/` 内（见 §10.1 第 1 条）；回退 jj 属不可逆，见 VC_WORKFLOW §3 且需用户明确授权。 |

> **已删除／已了结、不得无意复活**（`assets/fonts/` 与 `assets/magick.css`、`EInkConfig.kt` / `EInkUtils.kt`、`FlavorUsageExample` / `flavor_*`、`FeedListViewModel` / `FeedState` / `FeedWithUnreadCount` / `fetchFeedCounters`、`deleteFeed(Long)`、旧 `AdaptiveLayoutHelper` 符号、已授权的两个 Flow 等）统一登记在 [TECH_DEBT.md](TECH_DEBT.md) 的「删除区」。恢复任何一项都须按该处步骤同步守卫测试与文档；未落地的功能（厂商 E-Ink 全刷／局刷控制、自定义字体 `NotoSerifSC`、Coil／AsyncImage、Compose 阅读页信息顶栏、文章刷新增强、离线缓存、推送）不得写成现状。

---

## 8. 已知坑索引（编号稳定；结论见 §0.2 与 KNOWN_PITFALLS）

> 详细根因、回归点、实测数据与验收判据见 [doc/KNOWN_PITFALLS.md](doc/KNOWN_PITFALLS.md) 对应编号。本文不再重复长篇论证。

| 编号 | 状态 | 当前结论／链接 |
| --- | --- | --- |
| 1 | 现行禁区 | `SettingsFragment` 无任何入口、Manifest 未注册宿主 Activity，platform 主题不支持 AppCompat；新界面用 Compose。见 §7、KNOWN_PITFALLS §1。 |
| 2 | 已修复 | `res/values/arrays.xml` 已为合法 `<item>` 结构，数组名不变；不要改回非法数组。 |
| 3 | 活跃债（TECH_DEBT B1） | `app/proguard-rules.pro` 仍 keep 不存在的 `com.i.miniread.model.**`（真实模型在 `network/`）。删规则前核对当前文件；不得误删四组 Compose 细分 keep 或加回全量 keep；改动必须回归 release 包体 + 定向拦截 + 图片加载。 |
| 4 | ✅ 已消除 | `MinifluxApi.deleteFeed` 仅 `Int` 版本，无 `Long` 重载；勿重建。 |
| 5 | ✅ 已消除 | `FeedListViewModel` / `FeedState` / `FeedWithUnreadCount` / `fetchFeedCounters` 已删除；勿重建。 |
| 6 | 现行 | `app/src/androidTest/` 有 UI 冒烟 `ui/ListItemSmokeTest.kt` 5 例（只有 `categoryItem_rendersTitle_andClickFires` 测点击；另两列表项仅渲染断言）；纯 JVM 单测仍在 `app/src/test/`；运行需放开 `~/.android/debug.keystore(.lock)` 访问；细则见 §0.2 测试。 |
| 7 | ✅ 已修复（现行红线） | NavHost 已合并为一份，旋转不重建内容子树；不要改回 if/else 两份。见 §0.2 导航。 |
| 8 | 现行红线 | E-Ink `BottomAppBar` 必须 48dp + `tonalElevation = 0.dp` + `contentPadding`；回归点 `3707759`（v0.3.4）。见 §0.2。 |
| 9 | 现行红线 | `interceptWebRequest` 走 OkHttp 自行重发（单例 `interceptionHttpClient`），异常返回 `null` 回退 WebView；改动必须回归图片加载。见 §0.2 存储与安全。 |
| 10 | 现行红线 | release 默认开 R8（`isMinifyEnabled` + `isShrinkResources`），改混淆／资源收缩必须回归定向拦截与图片加载；出问题才考虑把这两项置 false。 |
| 11 | 历史薄弱点／现行规则 | i18n 曾多处硬编码、flavor strings 曾把中文放 `values/`；新增文案必须走 `stringResource` 并双语同步。见 §0.2 文案。 |
| 12 | 现行红线 | `MainActivity` 的 `android:configChanges` 不得删；`loadDataWithBaseURL` 只在 `LaunchedEffect(htmlContent)`；非 Compose 配置逻辑自行在 `onConfigurationChanged` 处理。 |
| 13 | 现行红线 | 阅读位置持久化与恢复：恢复 Effect key 只能 `pageLoadTick` / `sizeSignature`；纯布局变化先 `needsRestoreAfterLayoutChange`；强制补记不得用 `scrollY == 0` 覆盖；`contentHeight` 计量口径与滚到底口径并存。完整约束见 §0.2「阅读位置」，论证见 KNOWN_PITFALLS §13。 |
| 14 | ✅ 已修复（验收保留） | 单一 NavHost 根治子树重建；验收判据：旋转后 logcat 不再出现 `Page finished loading`，应出现 `Layout change: native position ok ... skip restore`。 |
| 15 | 现行红线 | 响应式渲染：`template.html` 保留 viewport、`html { font-size: 6.4px; }`、CSP；`tablet_styles.css` 无条件注入且两个媒体查询带 `min-height:480px`；见 §0.2 阅读页 WebView。 |
| 16 | 现行红线 | E-Ink 正文主题：`ReaderThemeResolver.isDarkMode` 唯一判据、两处调用都走；`custom.css` / `customdark.css` 各 0 处 `prefers-color-scheme`；跨表深色覆盖走 `body` 前缀、`blockquote` 例外。见 §0.2。 |
| 17 | 现行红线 | 隐藏设置／帮助／白名单：编辑态 `rememberSaveable`、`WindowInsets(0)`、选择器自绘 Dialog、`feeds` 可空 `observeAsState`、不裁剪失效 id、`scrollToItem`、`?section=` `defaultValue=""`、E-Ink 只换样式、AlertDialog 黑框 `shape` 一致。见 §0.2。 |
| 18 | 现行红线 | Snackbar 统一走 `MinireadSnackbarHost`，不得直接 `SnackbarHost(hostState)`；E-Ink 自绘黑白直角 2dp 框；宿主淡入淡出保留。见 §0.2。 |
| 19 | 现行红线 | E-Ink 空心星用 `Icons.Outlined.StarBorder`（`material-icons-extended`，BOM 托管），不用 `Icons.Outlined.Star`；不自造 drawable。见 §0.2。 |
| 20 | 现行红线 | 阅读页排版六项：见 §0.2 排版全节。字体资产已删除（issue #20）：四份注入式 CSS 与 `template.html` 无 `@font-face`，由 `AssetPackagingGuardTest` 守卫；恢复／启用自定义字体按 TECH_DEBT 删除区 B2（当前无 `ignoreAssetsPatterns` 可删）。 |

---

## 9. 发布流程

**唯一操作 runbook 是 [.agents/skills/miniread-release/SKILL.md](.agents/skills/miniread-release/SKILL.md)**（发布前先跑 `.agents/skills/miniread-release/scripts/check-release.sh` 或 `.agents/skills/miniread-release/scripts/check-release.ps1`）；本节只定政策与顺序，详细命令在 runbook 与 [doc/VC_WORKFLOW.md](doc/VC_WORKFLOW.md)。

1. 确认 `main` 上 `app/build.gradle.kts` 的 `appVersionName` / `appVersionCode` 已更新；按 runbook 同步版本镜像（`README.md`、本文两处、`doc/README.md`、`doc/BUILD_FLAVORS_GUIDE.md`）与当前测试例数，更新 `CHANGELOG.md` 并整份重写 `RELEASE_NOTES.md`。
2. 本地验证：`clean` 后双 flavor release 构建 + 双 flavor 单测（命令见 §2），确认版本进入 APK。
3. 提交走 jj：`jj commit -m "release: vX.Y.Z"`。**随后必须先把 `main` 指向新提交**：`jj bookmark set main -r <新提交>`；**不要**在新提交尚未被 `main` 指向时先 `git switch main`（会把 jj 工作副本重置回旧 `main`）。之后 `git switch main` 确认 HEAD 指向新提交，再执行 git 写操作。完整顺序与踩坑恢复见 VC_WORKFLOW §7；若误操作，提交仍在 jj 历史中，可用 `jj log -r 'all()'` 找回。
4. 🚫 **获得用户明确授权后**：`git push origin main`（如尚未推送）→ `git tag -a vX.Y.Z -m "..."`（必须附注 tag；用 `git cat-file -t vX.Y.Z` 确认输出 `tag`）→ `git push origin vX.Y.Z` 触发 `.github/workflows/release.yml`。移动／删除 tag、创建 GitHub Release 同样每次需明确授权。
5. CI 跑双 flavor 单测 → 构建两个 release → **`Verify release signing`** 闸门（见 §0.2／§2）→ 重命名 `MiniRead-standard-<tag>.apk` / `MiniRead-eink-<tag>.apk` → 发布 GitHub Release。本地无 keystore 的 release 回退 debug 签名**仅用于本地回归**，正式发布只走 CI（secrets 提供 keystore）。

---

## 10. 版本控制工作流（Git + jj）纪律

本仓库自 2026-10-16 起以 **colocated 模式**同时使用 git 与 **jj（0.46.0）**：`.jj/` 与 `.git/` 同级共存。jj 官方不支持的 submodule / Git LFS / git hooks / `.gitattributes` / partial clone / `git worktree`，本仓库一个都没用；将来若引入任意一项，需重新评估 jj 适用性。命令表、回退步骤与实测见 [doc/VC_WORKFLOW.md](doc/VC_WORKFLOW.md)。

### 10.1 硬性纪律

1. ⚠️ **必须保留仓库级配置 `working-copy.eol-conversion = "input-output"`**。它**不在 `.jj/` 内**：jj 0.38 起仓库级配置移出仓库，实际在 `%APPDATA%\jj\repos\<config-id>\config.toml`，`<config-id>` 即 `.jj/repo/config-id` 的内容（当前 `56a476adacc04af8cabf`）。自查：`jj config path --repo`、`jj config list --repo`；改配置用 `jj config edit --repo`，不要去 `.jj/repo/` 找 `config.toml`。本机 `core.autocrlf=true` 而该项默认 `none`，缺失时 `jj st` 会把 115 个文件全判为已修改，且有把 `gradlew` 写成 CRLF 的风险。**重建 `.jj` 或换机器会生成新 config-id，配置必然丢失**：重设并强制重读一次——`jj config set --repo working-copy.eol-conversion input-output` + `jj restore`（仅需一次）。**不要**用 `git add --renormalize` 或新增 `.gitattributes` 绕过。
2. ⚠️ **发布 tag 归 git，jj 只读**：jj 侧 `tracked=false` 是既有常态；建／移／删／推 tag 一律用 git，推送后 `jj git fetch` 让 tag 可见即可。若坚持用 jj 推 tag，未先 fetch 会 `stale info` 失败，`--force` 不是合法参数。bookmark 重写后会自动 force-push，tag 不会。
3. ⚠️ **通用规则：执行写操作的 git 命令前先 `git switch main`**（`git log/diff/show/status` 只读不受影响）。jj 改写 `@`（`jj commit` / `jj edit` 等）会把 git HEAD 置于 detached，此时 `git fetch && git merge --ff-only origin/main` 会静默失效（只移动游离 HEAD）。**唯一例外**：`jj commit` 之后新提交尚未被 `main` 指向时，**不得先 `git switch main`**（会把 jj 工作副本重置回旧 main），必须先用 `jj bookmark set main -r <新提交>` 把 `main` 前移，再 `git switch main` 确认 HEAD；详见 §9 第 3 条与 VC_WORKFLOW §7–§8。正确节奏是「每次 jj 改写 `@` 后，在 main 已指向目标提交的前提下重新挂回一次」。
4. ⚠️ **tag 归 git 独占且必须附注**：`git tag -a` / `-d` / `-f` / `git push origin <tag>` 是唯一路径；`v1.0.0` 起（含当前 `v1.4.1`）全部为附注 tag，更早 `v0.*` 为轻量 tag。**禁止** `jj tag set` 动发布 tag（只能轻量 tag，会降级附注）；避免 `jj git push --all`（会把 `tracked=false` 的历史 tag 纳入候选）。发布链路不依赖附注（`release.yml` 只用 `github.ref_name`），附注用于把发布要点写进注记。
5. **推送远程（含 main）、打／移动／删除 tag、创建 Release 属公开不可逆动作，每次均需用户明确授权**。清理上游已消失的本地分支同理且必须先确认完全合并（VC_WORKFLOW §3 用 `-d` 而非 `-D`）；回退 jj（删除 `.jj/` 与本机配置目录）同样不可逆、需明确授权。

### 10.2 常用命令

完整表见 [doc/VC_WORKFLOW.md](doc/VC_WORKFLOW.md) §2。要点：日常提交 `jj commit -m "..."`（无暂存区，改完自动快照）；开新工作 `jj new main -m "意图"`；撤销 `jj undo` / `jj op restore <op-id>`；同步远端 `jj git fetch` → `jj rebase -d main`；发版 tag 用 git 附注 tag；**不要把发布 tag 交给 jj**。

### 10.3 回退 jj（完全退回纯 git）

三行核心命令、清理 82 个 `refs/jj/*` 残留、`%APPDATA%` 孤儿配置目录处理见 [doc/VC_WORKFLOW.md](doc/VC_WORKFLOW.md) §3。该操作不可逆，执行前须确认 `.jj/` 纪律并取得用户明确授权。

### 10.4 其它已核实的坑

见 [doc/VC_WORKFLOW.md](doc/VC_WORKFLOW.md) §4：本地 tag 与远端不一致时 `git fetch --tags` 会 `would clobber existing tag`；colocated 下不要用 git 做提交／改写历史／切工作副本（会 divergent change）；`jj st` 比 `git status` 慢属预期（工作区快照）。

---

## 配套文档分工（冲突以本文件为准）

> 与 [doc/README.md](doc/README.md) 的文档地图逐项一致；每个主题只有一个权威拥有者，完整导航与维护规则见该文。

| 文档 | 层级与定位 |
| --- | --- |
| [AGENTS.md](AGENTS.md) | L1 **唯一权威开发指令**：§0.2 单一红线清单、硬约束、禁区、已知坑索引、发布与 VCS 纪律。 |
| [README.md](README.md) | L1：项目门面——简介、下载与首次使用、功能、双变体、源码构建与文档入口。 |
| [doc/README.md](doc/README.md) | L1：**唯一文档地图**、分层、主题归属与维护规则。 |
| [doc/QUICK_BUILD_REFERENCE.md](doc/QUICK_BUILD_REFERENCE.md) | L1：构建／测试／CI 命令与产物矩阵（唯一命令速查）。 |
| [doc/BUILD_GUIDE.md](doc/BUILD_GUIDE.md) | L1：完整构建、签名、CI 与排障。 |
| [doc/BUILD_FLAVORS_GUIDE.md](doc/BUILD_FLAVORS_GUIDE.md) | L1：双 flavor 现行机制。 |
| [doc/CHECKLIST.md](doc/CHECKLIST.md) | L1：可执行开发／测试／发布检查清单。 |
| [.agents/skills/miniread-release/SKILL.md](.agents/skills/miniread-release/SKILL.md) | L1：唯一发布 runbook（从属运营手册）；只读检查脚本为 `.agents/skills/miniread-release/scripts/check-release.sh`（Git Bash／Linux）与 `.agents/skills/miniread-release/scripts/check-release.ps1`（Windows）。 |
| [CHANGELOG.md](CHANGELOG.md) | L1：只读发布历史；历史数值与结论不回写。 |
| [RELEASE_NOTES.md](RELEASE_NOTES.md) | L1：v1.4.1 冻结发布快照；下次发版整份重写。 |
| [doc/KNOWN_PITFALLS.md](doc/KNOWN_PITFALLS.md) | L2：§8 各坑的根因、回归点、实测数据、验收判据与外部技能冲突附录。 |
| [doc/VC_WORKFLOW.md](doc/VC_WORKFLOW.md) | L2：jj / git 命令表、回退步骤、eol 配置诊断、tag 与 HEAD 实测、发布指针顺序。 |
| [TECH_DEBT.md](TECH_DEBT.md) | L2：活跃技术债状态、需授权项、产品未实现项、**§5 已删除／已了结区**。 |
| [doc/TECHNICAL_SUMMARY.md](doc/TECHNICAL_SUMMARY.md) | L2：架构与关键机制实现快照。 |
| [doc/QUICK_REFERENCE.md](doc/QUICK_REFERENCE.md) | L2：当前有效符号、路径、配置与代码片段速查。 |
| [doc/TABLET_ADAPTATION.md](doc/TABLET_ADAPTATION.md) | L2：平板适配机制（WindowSizeClass、媒体查询、排版浮层与阅读位置）。 |
| [doc/UI_DIFFERENCES.md](doc/UI_DIFFERENCES.md) | L2：`standard` / `eink` UI 差异与动画边界。 |
| [doc/DEVICE_COMPATIBILITY.md](doc/DEVICE_COMPATIBILITY.md) | L2：已发生的设备验证记录与未验证项。 |
| [QUICK_START.md](QUICK_START.md) | L2：入门速览（版本与命令只引用真源）。 |
| [doc/archive/README.md](doc/archive/README.md) | L3：13 份历史过程文档目录入口（含 `doc/archive/*.md` 12 份过程文档），只读／可能过期。 |
| [doc/MIGRATION_GUIDE.md](doc/MIGRATION_GUIDE.md) | L3：迁移到 Flavor 架构的指南（历史），只读／可能过期。 |
| [doc/DETAILED_MIGRATION.md](doc/DETAILED_MIGRATION.md) | L3：详细迁移记录（历史），只读／可能过期。 |
| [doc/BRANCH_COMPARISON.md](doc/BRANCH_COMPARISON.md) | L3：原 `main` / `eink` 分支对比（历史），只读／可能过期。 |
| [doc/WORK_LOG.md](doc/WORK_LOG.md) | L3：Flavor 合并工作日志（历史），只读／可能过期。 |
| [API Reference.md](API%20Reference.md) | 外部资料：Miniflux 上游 API 快照，非本项目实现；本项目接口唯一真源是 `network/MinifluxApi.kt`。 |
