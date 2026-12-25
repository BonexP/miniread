# MiniRead 技术债与删除区

> **层级**：L2 参考（允许滞后，**冲突时一律以 [AGENTS.md](AGENTS.md) 为准**）。
> **快照日期**：2026-12-23（HEAD `b5cff60` / v1.4.1）。
> **标记**：🔒 = AGENTS §7 现行禁区（不要动）；✋ = 需用户单独确认／单独授权；📄 = 仅文档口径；✅ = 已核实／已同步；~~删除线~~ = 已了结，正文移至 §5 删除区。
> **定位约定**：路径为仓库相对路径，代码定位用符号名／文件名，不写行号。
> **范围**：§1 低风险可立即做 → §2 需单独确认 → §2.5 设计系统相关项 → §3 只记录不动（禁区、测试、未实现项）→ §4 会话来源候选（非仓库证据，不纳入正式清单）→ **§5 已删除／已了结区（不得无意复活）**。
> **本文件只记录，不实施任何技术债。** 历史论证见 [doc/KNOWN_PITFALLS.md](doc/KNOWN_PITFALLS.md)。

## 0. 证据来源与现状计数

- **源码 TODO**：`app/src` 全部 `.kt` 中带边界匹配的 `TODO` 注释 **4 处**、`FIXME` **0 处**（2026-12-23 核对）：
  1. `MainActivity.kt` 顶栏刷新 action 的 `Screen.ArticleDetail` 分支：`TODO` 内含 3 条设想（清除 WebView 缓存／显示刷新加载动画／刷新后滚动到顶部）→ **B3**；
  2. `ui/ArticleDetailScreen.kt`：`TODO(reader-header)`（Compose 顶栏信息栏本轮不做）→ **B4**；
  3. `ui/ArticleDetailScreen.kt`：`//todo 刷新视图`（标注被注释掉的 refresh `ActionButton`）→ **B3**；
  4. `ui/CategoryListScreen.kt`：`//TODO` 指出 `CategoryItem` 的 `unreadCount` 与 `Category.unreadCount` 重复 → **A1**。
- **纠正旧口径**：`viewmodel/MinifluxViewModel.kt` 的 `reloadArticleContent` KDoc 只有一行简短说明，**没有**列出三种实现方案；三条设想在 `MainActivity.kt` 的刷新分支 TODO 注释中。旧版「源码 TODO 共 5 处」「B3 KDoc 列方案」均已更正。
- 其他来源：`AGENTS.md` §0.2／§7／§8、`doc/KNOWN_PITFALLS.md`、`README.md`「主要功能」与「双构建变体」、`CHANGELOG.md` 各节「未做／遗留」、`RELEASE_NOTES.md` v1.4.1「已知限制与未完成项」（冻结快照）。
- **现状事实**：`app/src/main/assets/` 仅 `custom.css`、`customdark.css`、`normalize.css`、`tablet_styles.css`、`template.html` 5 个文件；`assets/fonts/`、`assets/magick.css` 不存在；`standard` / `eink` source set 只有 `res/`，无 Java/Kotlin；`app/build.gradle.kts` 无 `androidResources.ignoreAssetsPatterns`。
- 仓库内不存在其它 backlog／roadmap／TODO／PLAN 类文件；`doc/KNOWN_PITFALLS.md` 是论证文档而非清单，本文件不复制其论证，只做状态索引。

## 1. 低风险可立即做

### A1 · `CategoryItem` 的 `unreadCount` 与 `Category.unreadCount` 重复 ✅（活跃）
- **位置**：`ui/CategoryListScreen.kt` 的 `fun CategoryItem` / `fun CategoryListScreen`；`network/MinifluxApi.kt` 的 `data class Category`（`total_unread`）。源码 `//TODO` 仍在。
- **现状**：当前从 `categoryUnreadCounts` 映射单独传 `unreadCount` 给 `CategoryItem`，而 `Category` 已带 `unreadCount`。
- **建议**：先确认二者同源同义（前者来自 `fetchCategoriesUnreadCount()`，后者来自 `fetchCategories()` 的 `total_unread`）；确认后删掉 `CategoryItem` 的 `unreadCount` 形参，UI 直接读 `category.unreadCount`。
- **风险**：⚠️ 数据源不同，**未确认语义前直接删可能改变列表显示的未读数**；改后回归「分类列表未读计数」与「标记分类为已读」对话框。

### A4 · 单测用例数口径 📄 ✅ 已同步（2026-12-23）
- **现状**：`AGENTS.md` §0.2 与 §3 记 **19 个测试文件 / 284 个用例**；实测 `app/src/test/` 下 `@Test` 共 **284** 个、文件 19 个，与文档一致。现成旧 JUnit XML（双 flavor 各 19 suite / 284 tests / 0 failures / 0 errors / 0 skipped）仅为历史结果佐证，本次未重新执行。
- **历史链**：208 → 232 → 240 → 241 → 250 → 252 → 253 → 284 **只保留在 `CHANGELOG.md` 各历史节**，是当时事实，不回溯改写。
- **建议**：后续新增／删除测试时只同步当前口径（`AGENTS.md` §0.2／§3 及 `check-release` 校验的 `**284 个用例**` 字面量）；`RELEASE_NOTES.md` 冻结为 v1.4.1 发布快照，不再回溯同步。

### A5 · flavor 残留空资源／未引用颜色（清理候选，仅记录）✋
- **位置**：`app/src/standard/res/values/strings.xml`、`values-zh/strings.xml`（0 key）；`app/src/eink/res/values/strings.xml`、`values-zh/strings.xml`（0 key）；`app/src/standard/res/values/colors.xml`（空）；`app/src/eink/res/values/colors.xml`（4 个 `eink_*` 颜色，全仓 0 引用）。
- **现状**：实际运行期 flavor 差异只来自 `BuildConfig.IS_EINK` 条件参数与 Gradle `resValue app_name`；`FLAVOR_TYPE` 仅由 Gradle 生成、当前源码零消费；旧 `flavor_*` 资源已于 2026-11-30 删除（见 §5 删除区）。这些占位／未引用资源不影响编译。
- **建议**：✋ 若要删除或保留为 flavor 覆盖占位，先确认构建与发布检查无依赖；**不要**为了「看起来有 flavor 资源」而填入中文默认值或重建 `flavor_*`。

## 2. 需单独确认 ✋（活跃项）

### B1 · `proguard-rules.pro` 仍 keep 不存在的 `com.i.miniread.model.**` ✅ ✋
- **位置**：`app/proguard-rules.pro` 的两条规则 `-keep class com.i.miniread.model.** { *; }` 与 `-keepclassmembers class com.i.miniread.model.** { *; }`；真实数据模型在 `network` 包，已被 `-keep class com.i.miniread.network.**` 覆盖。
- **现状**：`app/src/main/java/com/i/miniread/model` 不存在；两条 `model.**` 规则仍在（2026-12-23 核对）。
- **建议**：确认后**只删这两条**，保留四组细分的 Compose keep（ui／foundation／runtime／material3）与警示注释。
- **风险**：AGENTS §8 坑 3 要求删前核对当前文件；**改动必须回归 release 包体 + 定向拦截 + 图片加载**（坑 9／10）；⚠️ 勿误删四组细分 keep、勿加回 `-keep class androidx.compose.**` 全量规则（v1.2.1 教训：会连带保留 9905 个图标类）。

### B3 · 文章内容刷新是空壳，刷新 action 三项增强未做 ✅ ✋
- **位置**：`viewmodel/MinifluxViewModel.kt` 的 `fun reloadArticleContent`（仅打日志 + `loadEntryById(entryId)`，KDoc 只有一行）；`MainActivity.kt` 顶栏刷新 action 的 `Screen.ArticleDetail.route` 分支的 `TODO` 注释；`ui/ArticleDetailScreen.kt` 的 `//todo 刷新视图`（被注释掉的 refresh `ActionButton`）。
- **现状**：三条体验增强仍只是设想注释——① 清除 WebView 缓存；② 显示刷新加载动画；③ 刷新后滚动到顶部。未实现。
- **建议**：✋ 先确认产品意图——补齐，或删掉 `Screen.ArticleDetail` 分支的刷新调用与相关 TODO／注释代码，避免「点了像没反应」。
- **风险**：⚠️ 阅读页红线——`loadDataWithBaseURL` 必须留在 `LaunchedEffect(htmlContent)`、恢复 Effect 的 key 只能是 `pageLoadTick` 与 `sizeSignature`；「刷新后滚到顶」与阅读位置恢复冲突，需明确优先级；「加载动画」需符合关键控件刻意避免动画的边界（E-Ink 并非全局禁用所有动画，但排版浮层/关键控件不加动画），需单独设计而非直接套用。见 AGENTS §0.2、KNOWN_PITFALLS §13／§20。

### B4 · 阅读页 Compose 顶栏信息栏未做（reader-header）✅ ✋
- **位置**：`ui/ArticleDetailScreen.kt` 的 `TODO(reader-header)`；`util/ArticleHtml.kt` 的 `formatPublishedAt` / `buildContent`；`CHANGELOG.md` `[1.1.0]` 历史记录。
- **现状**：订阅源 · 发布时间目前只注入到 WebView 正文的 `.miniread-meta`；Compose 侧顶栏信息栏明确「本轮不做」，元信息只在正文内。
- **建议**：✋ 作为独立功能立项（按 TODO 自带要点：Scaffold 加 `topBar`、复用 `ArticleHtml.formatPublishedAt`、E-Ink 顶栏与 48dp 底栏同风格（纯白、`tonalElevation = 0.dp`）），或明确「永久不做」并改掉源码 TODO 与文档表述。
- **风险**：`shouldShowTopBar == false` 时 `contentWindowInsets = WindowInsets(0)`；不要为隐藏顶栏在 content 里写 `if/else` 包 NavHost（违反 AGENTS §0.2 导航红线）；时间格式化必须复用 `ArticleHtml.formatPublishedAt`（minSdk 25、未开 desugaring，禁 `java.time`）。

### B5 · 阅读页字号「双模型」未统一（方案 B 被明确搁置）✅ ✋
- **位置**：`doc/KNOWN_PITFALLS.md` §20；`assets/template.html` 的 `html { font-size: 6.4px; }`；`assets/tablet_styles.css` 的 px 字号；`ui/ArticleDetailScreen.kt` 的 `applyTypoCss` / `WebSettings.textZoom`。
- **现状**：靠 `WebSettings.textZoom` 同时命中「手机 rem 基数 + 平板 px」两套模型；`BASE_TEXT_ZOOM = 125`，`fontScale = 100` 映射既有 `textZoom = 125`。「把平板表 px 全改 rem/em」的方案 B 已记录为「更干净但回归面大，暂不采用」。
- **建议**：✋ 只记录、暂不实施；确需重构平板字号体系时单独立项。
- **风险**：会触发坑 15／20 全套回归（rem 基数、媒体查询高度守卫、排版表后注入、`textZoom` 四档映射、调节后重锚）；`customdark.css` 的 `2rem` 已与 `custom.css` 的 `2.2rem` 对齐，勿回退。

### B6 · E-Ink 并未全局禁用动画：列表滑删背景淡入淡出无 flavor 分支 ✅ ✋
- **位置**：`ui/EntryListScreen.kt` 的 `EntryItem`（`AnimatedVisibility(enter = fadeIn(tween(300)), exit = fadeOut(tween(300)))`，无 `BuildConfig.IS_EINK` 分支）；`ui/MinireadSnackbarHost.kt`（`SnackbarHost` 自带淡入淡出保留，未改）。
- **现状**：生产代码**没有** `snap()` / `spring()` 调用，也没有全局禁用动画的开关（原 `EInkConfig.DISABLE_ANIMATIONS` / `getAnimationSpec` 已随 issue #32 删除）。唯一显式 Compose 动画是 `EntryItem` 滑删背景的淡入淡出；排版浮层只是静态条件显示（无动画 API）。E-Ink 组件中允许 `DarkGray` 灰阶（`MiniCard` 次要文字、底栏未选中项；`EInkLightColorScheme` 含 `DarkGray`/`Gray`），并非严格纯黑白二值。
- **建议**：✋ 只登记，是否给 `EntryItem` 增加 E-Ink 无过渡分支、是否接受 `SnackbarHost` 宿主淡入淡出，需产品／视觉单独确认后再改；文档不得写成「E-Ink 完全无动画／禁用所有动画」，也不得声称存在 `if (IS_EINK) snap() else spring()`。
- **风险**：`EntryItem` 的滑动背景几何独立于 `MiniCard`（padding 16dp vs 卡片 vertical 8dp），不要为「统一动画」顺手改成复用 `MiniCard` 改变滑动背景几何；改动动画需真机回归 E-Ink 残影。见 KNOWN_PITFALLS §18／§20。

## 2.5 设计系统相关项（2026-11-21 调研遗留，只记录不实施）

### D1 · 三套互相矛盾的「品牌色」——只剩 `Color.kt` 未换 ⏸ ☑
- **位置（现行）**：`ui/theme/Color.kt`（`Purple40 = #6650a4` 等 Compose 模板色，Android 7.0–11 / API 25–30 的实际配色；`dynamicColor` 要求 API 31+，`minSdk = 25`）；`app/src/main/res/values/ic_launcher_background.xml`（`#029888` 青绿，仅 launcher 图标背景用）。
- **已了结（不计入当前位置）**：原 `app/src/standard/res/values/colors.xml` 的 `flavor_primary = #6200EE` / `flavor_secondary = #03DAC6` 等 `flavor_*` 死资源已于 2026-11-30 **删除**；该 `colors.xml` 现为空文件（`eink/res/values/colors.xml` 只剩 4 个零引用 `eink_*`，见 A5／§5）。`app/src/eink/java/.../EInkConfig.kt` 的 `Colors` 已随 issue #32 删除（见 §5 D2）。**不要再把 `flavor_primary` 或已删文件写成当前资源。**
- **现状**：`Color.kt` 仍是 Compose 模板原封文件（紫／粉），未实施换色；应用图标背景 `#029888` 是用户拍板的旧设备 fallback 品牌色。
- **建议**：剩余工作仅把 `Color.kt` 换成基于 `#029888` 的 M3 色板（`primary` / `primaryContainer` / `onPrimary` 等成对，满足 4.5:1 对比度）；`flavor_*` 清理已了结，勿重复。
- **风险**：改 `Color.kt` 影响 standard 所有页面（尤其 API 25–30 无动态取色），需截图回归；E-Ink 不受影响。

### D3 · `Shapes` 从未传给 `MaterialTheme` ⏸ ☑
- **位置**：`ui/theme/Theme.kt` 的 `MaterialTheme(colorScheme = ..., typography = ...)`——**没有 `shapes =`**。
- **现状**：全仓圆角要么用 M3 默认 scale，要么手写 `RoundedCornerShape(8.dp)` / `(12.dp)` / `(16.dp)` / `(0.dp)`；`ui/ReaderTypographyPanel.kt`、`ui/HiddenSettingsScreen.kt`、`ui/SettingsHelpScreen.kt`、`ui/FeedWhitelistPicker.kt` 各有手写值，直角 vs 圆角规则散落各处。
- **建议**：✋ 补 `MiniShapes`（standard 走 M3 scale，E-Ink 全 `RectangleShape`）并传给 `MaterialTheme(shapes = ...)`。属第 3 步，本轮未做。
- **风险**：改 `Shapes` 影响所有页面视觉，需 UI 测试 + 截图回归；`ReaderTypographyPanel` 的 `RoundedCornerShape(12.dp)`、`SettingsOutlinedButton` 的 `0dp` 直角、隐藏设置弹窗的 `RoundedCornerShape(8.dp)` 等需同步复核，不能破坏 E-Ink 黑白直角红线。

## 3. 只记录不动

### 3.1 🔒 AGENTS.md §7 现行禁区逐项

| 禁区 | 原因 | 处理 |
| --- | --- | --- |
| `util/InterceptionConfig.kt` 判定语义（`contains` + 非空白保护、Referer 顺序） | 空串让 `contains` 恒真 →「未配置」变「拦截一切」 | 不立债务，保留单测 |
| `ui/adaptive/` | 平板适配已完工，非必要不改（现只剩 `shouldUseNavigationRail`） | 不立债务 |
| `SettingsFragment.kt` + `res/xml/preferences.xml` + `androidx.preference` 依赖 | 保留现状（无入口），不要据此新建设置入口；platform 主题不支持 AppCompat，新界面一律 Compose | 见 §3.2；不得删依赖 |
| `.workbuddy/` | 本机私有目录，已 gitignore | 见 §4 C2 |
| `.jj/` | jj colocated 工作目录，不要删、不要写进 `.gitignore` | 回退 jj 属不可逆，需授权 |

> 已删除／已解除的旧禁区（`assets/magick.css`、`assets/fonts/`、`EInkConfig.kt` / `EInkUtils.kt`）已移至 §5 删除区；它们不再是禁区，但恢复须按删除区步骤同步守卫测试，不得无意复活。

### 3.2 🔒 `SettingsFragment` 无入口 + `androidx.preference` 依赖 ✅
- **位置**：`SettingsFragment.kt`、`res/xml/preferences.xml`、`res/values/arrays.xml`、`app/build.gradle.kts` 的 `androidx.preference` 依赖。
- **现状**：Manifest 未注册宿主 Activity；应用主题不支持 AppCompat，直接用会崩；`arrays.xml` 结构问题已在 1.0.1 修复（坑 2 已了结）。依赖虽标「未使用」，但 Fragment 仍 import `PreferenceFragmentCompat`，**删依赖会连带要求删 §7 禁区文件**。
- **建议**：🔒 全部保持现状；新界面一律 Compose。

### 3.3 `app/src/androidTest/` UI 冒烟测试（`ListItemSmokeTest`）✅
- **位置**：`app/src/androidTest/java/com/i/miniread/ui/ListItemSmokeTest.kt`（2026-11-21 起）。
- **现状**：**5 例**——`categoryItem_rendersTitle_andClickFires`（三个列表项中**只有 CategoryItem** 断言点击回调）、`feedItem_rendersTitle`、`entryItem_rendersTitle`（仅标题渲染断言）、`readerPanel_rendersAllSixSections`、`readerPanel_plusMinusGlyphsExist`。纯 JVM 单测仍在 `app/src/test/`（19 文件 / 284 例，禁 `android.*` / Robolectric），两者分工不同。旧「三个列表项渲染/点击」的概括不准确；历史 CHANGELOG 不改写，仅在当前文档校正。
- **跑法**：`./gradlew connectedStandardDebugAndroidTest`。⚠️ 该仪器测试**需要 `~/.android/debug.keystore`（及 `.lock`）的文件访问**，沙箱默认会拒，须显式放开。CI 仅在 `workflow_dispatch` 的 `ui-smoke` job 中启动 API 34 AVD 运行。
- **建议**：只登记、保持现状。UI 测试不要写死中英文案（跟随设备语言，本机模拟器为英文），一律 `context.getString(R.string.xxx)`；不要用 `assertIsDisplayed()` 断言面板内容（超一屏 + 强制绘制，易触发 `ReferenceQueueDaemon ... HardwareRenderer` 超时）。细则见 AGENTS §0.2／§8 坑 6、KNOWN_PITFALLS §6。

### 3.4 已知限制／未落地功能（产品路线，不排期）✅
- **权威来源**：`RELEASE_NOTES.md`「已知限制与未完成项」（v1.4.1 冻结快照）、`README.md` 当前功能、`CHANGELOG.md` 各历史节（仅历史）；**不再引用已删除的 `app/src/eink/.../EInkUtils.kt` 注释或旧 `doc/BUILD_FLAVORS_GUIDE.md` Q5** 作为现状依据。
- **未落地项（不得写成现状）**：
  - 未接入墨水屏厂商 SDK（ONYX / Boyue 等），无全局／局部刷新、刷新模式控制；原 `EInkConfig.kt` / `EInkUtils.kt` 已删除（issue #32，见 §5 D2），`refreshScreen()` 从未真正实现。
  - 未启用自定义字体 `NotoSerifSC`；`assets/fonts/` 与 `magick.css` 已删除（issue #20，见 §5 B2），衬线档走系统字体 `Georgia` 等。
  - 无 Coil／AsyncImage 图片管线；阅读正文图片由 WebView + CSS 渲染。
  - Compose 侧阅读页信息顶栏未做 → B4；文章刷新增强未做 → B3。
  - 文章页顶栏「刷新」在服务端正文无变化时仍近似空操作（B3）。
  - 无离线缓存、无推送通知（旧 RELEASE_NOTES／KNOWN LIMITATIONS 登记，代码无对应模块）。
  - Android 7.0–11（API 25–30）配色仍是 Compose 模板紫 `#6650a4` → D1；`Shapes` 未接入主题 → D3。
  - E-Ink 并非全局无动画／零灰阶 → B6；关键控件无动画是有意取舍。
  - CSP 与原生 `evaluateJavascript` 热更新在不同 OEM WebView 上可能有差异：升级 WebView 或改 CSP 需真机回归主题切换、排版即时生效、自动已读（属于验证要求，不是代码债务）。
- **设计预期（不是债务）**：DataStore 与 secure prefs 被整体排除备份，所以配置不随云备份恢复，跨设备靠剪贴板 4 行格式；`app_name` 由 `resValue` 生成，不随语言切换；androidx.preference 未使用但保留（§3.2）。

### 3.5 授权类动作（不是债务）
- 推送远程（含 main）／打／移动／删除 tag／创建 Release／回退 jj 等每次需用户明确授权（AGENTS §0.2／§9／§10.1；VC_WORKFLOW §3／§8）。

## 4. 会话来源候选项（非仓库证据，不纳入正式清单）

> ⚠️ 以下来源为会话记录或本机私有目录，**不是仓库文档**，**不纳入正式清单**，仅作线索登记。

- **C1 · 「删 assets 属公开改动需单独授权」已了结**：B2 的物理删除已获用户裁定并执行（issue #20，2026-12-01），本机私有来源不再作为规则；授权边界以 AGENTS §0.2／§10.1 为准（推送／tag／Release／回退 jj／删除禁区等）。
- **C2 · `.workbuddy/memory/MEMORY.md` 的「遗留 / 未修」清单**：来源为本机私有目录（已被 gitignore、非仓库文档）。其中 `EInkConfig.getAnimationSpec()` 未被使用、`EInkConfig` 相关灰阶等条目**已随 issue #32 删除而过期**，不得再引用；所列 `NavHost` 未传 transition、部分 `LazyColumn` 缺 key、`MinifluxViewModel` 无 `isLoading`、`localizePublishTime` 的 API 下限、组合体内每帧调 `setCurrentEntryList`、KDoc／测试夹具残留具体域名等**仅为私有线索**，仓库文档未登记为技术债；如要立项，需先取得仓库内可引用的证据（设备实测或依赖源码）。其中「700ms 默认淡变」「缺 key」「可能崩」等结论仍仅见于私有文件，不升格为正式债务。
- **C3 · 已核对归入正式清单或说明者**：`CategoryListScreen` 的 `unreadCount` 重复 → A1；`proguard-rules.pro` 的 `model.**` → B1；`reloadArticleContent` 空壳 + `MainActivity` 刷新 TODO + `ArticleDetailScreen` 的 `//todo 刷新视图` → B3；`TODO(reader-header)` → B4；`androidTest` → §3.3；`SettingsFragment` → §3.2；`EntryItem` 淡入淡出无 flavor 分支 → B6；flavor 残留资源 → A5。A2／A3／B2／D2 已了结并在 §5 留档。

---

## 5. 删除区（已删除／已了结，不得无意复活）

> 这些条目**不是活跃债务**。保留用途：防止重新引入、解释守卫测试、给出经核实的恢复步骤。除 B2 的自定义字体启用步骤外，其余**不建议恢复**；任何恢复都需用户明确授权并同步文档与测试。

### 5.1 已删除的资源／类／配置

| 条目 | 状态与日期 | 事实与依据 | 守卫／恢复注意 |
| --- | --- | --- | --- |
| **B2 · `assets/fonts/`（19 ttf / 17.8MB）与 `assets/magick.css`** | ✅ 已删除（2026-12-01，issue #20） | 原路径不存在。`magick.css` 的 18 处 `@font-face` 全部指向 `.woff2`，而 `fonts/` 下 0 个 `.woff2`（引用是死链）；全仓无任何 Kotlin／CSS `@import` 读取 `magick.css`，它从未被注入。删除前过渡方案 `ignoreAssetsPatterns = ["magick.css", "*.ttf"]` 已随删除移除，当前 `app/build.gradle.kts` 无该配置。删除后 clean 实测：release 15.68MB → 5.78MB；debug 31.40MB → 19.29/19.30MB（不 clean 的增量缓存读数不可信）。可从 git `a18f20a` / `4aa903a` 取回。 | `AssetPackagingGuardTest` 三例：注入式四份 CSS 无 `@font-face`、`template.html` 无 `@font-face`、`assets/fonts/` 与 `assets/magick.css` 不存在。**启用自定义字体（如 NotoSerifSC）时**：① 从 git `a18f20a` / `4aa903a` 取回所需字体文件，放到 `app/src/main/assets/fonts/`；② 给注入式 CSS 加指向真实打包字体文件的 `@font-face`（不要恢复指向不存在 `.woff2` 的 `magick.css`；若确要恢复它须先修好链接并接入注入）；③ 同步改 `AssetPackagingGuardTest` 的三个断言为「字体文件确实在包内／引用可解析」，删除或放宽旧的「出现 `@font-face` 即失败」「字体目录不回来」反守卫；④ **无需删除任何 `ignoreAssetsPatterns` 配置项——它已不存在**；⑤ `clean` 后重新量体积并真机回归衬线档。 |
| **D2 · `EInkConfig.kt` / `EInkUtils.kt`（standard 与 eink 各两份）** | ✅ 已删除（2026-12-01，issue #32，经用户显式授权破例） | 原位于 `app/src/{standard,eink}/java/com/i/miniread/eink/`，共 4 个文件；全仓零 import、全部符号零引用（`EInkOptimized` / `isEInkDevice` / `optimizeTextRendering` / `refreshScreen` / `getAnimationSpec` / `DISABLE_ANIMATIONS` / `Colors` / `RefreshMode` / `TEXT_CONTRAST_ENHANCEMENT` / `FULL_REFRESH_INTERVAL` 等）。厂商 SDK 从未接入，`refreshScreen()` 一直是空实现；其中 `Colors` 的灰阶与「E-Ink 无灰」旧说法的冲突随之消失。 | 当前 `standard` / `eink` 只有 `res/`，无任何 flavor Java／Kotlin；不要以「flavor 专属优化」为名重建空壳类、动画开关或厂商刷新占位。现行 flavor 差异只来自 `BuildConfig.IS_EINK` + `resValue app_name`（`FLAVOR_TYPE` 仅生成、零消费；同名资源覆盖机制保留但无非空覆盖项）。 |
| **`flavor_*` 资源与 `FlavorUsageExample.kt` / `example/`** | ✅ `flavor_*` 已删除（2026-11-30）；示例文件不存在 | 原 `standard` / `eink` 的 `colors.xml` 5 色（`flavor_primary` 等）与双语 `strings.xml` 2 文案已删；`standard/res/values/colors.xml` 现为空，`eink` 仅剩 4 个未引用 `eink_*`（A5）。`FlavorUsageExample.kt`、`example/`、根目录 `build_test.sh` / `emergency_fix_test.sh` / `verify_build_config.sh` 均不存在，勿在文档或代码中引用。 | 不要重建 `flavor_*` 资源名、示例代码或把中文放进 flavor 默认 `values/`；需要 flavor 专属资源时走正常同名资源覆盖并双语同步。 |
| **`androidResources.ignoreAssetsPatterns` 配置** | ✅ 已移除（2026-12-01 随字体删除） | `app/build.gradle.kts` 当前没有该配置，`assets` 只剩 5 个阅读页文件。 | 任何文档／恢复步骤不得再要求「删掉 `ignoreAssetsPatterns` 中的 `*.ttf`」；若将来重新用排除规则，须显式新增配置并在申请授权后执行。 |

### 5.2 已删除／已了结的代码与符号

| 条目 | 状态与日期 | 事实 | 注意 |
| --- | --- | --- | --- |
| **A2 · `FeedListViewModel` 死代码** | ✅ 已了结（2026-11-30） | `FeedListViewModel` / `FeedState` / `FeedWithUnreadCount` 连同 `fetchFeedCounters()`、`cachedCounters` 已删除，无残留。 | 对应 KNOWN_PITFALLS §5；勿重建。 |
| **A3 · `deleteFeed` 双重载** | ✅ 已了结（2026-11-30） | 无调用的 `Long` 重载已删除；`MinifluxApi.deleteFeed` 仅 `Int` 版本。 | 对应 KNOWN_PITFALLS §4；勿重建。 |
| **旧 `AdaptiveLayoutHelper` 符号与两枚举** | ✅ 已删除（2026-12-01，issue #35） | 现仅 `shouldUseNavigationRail(windowSizeClass)`；`isTablet` / `isLandscape` / `getContentMaxWidth` / `shouldUseTwoPane` / `NavigationType` / `ContentType` 均不存在。 | 不要以平板适配为名重建；需要设备类别判断时按 AGENTS 只用 `smallestScreenWidthDp >= 600`，布局用 `WindowWidthSizeClass`。 |
| **`DataStoreManager` 两个未消费 Flow** | ✅ 已删除（经用户授权，issue #37） | `getBaseUrlFlow` / `getApiTokenFlow` 不存在；当前公开读取为 `getReaderTypographyFlow()` 与 6 个 `typo_*` 读写等；`clearReadingPosition` 也不存在。 | 这是「公开签名不可改」的唯一历史例外；不得再增删既有公开签名，也不要引用已删 Flow。 |
| **排版旧实现：`TypographyDockHandle`、`WIDTH_EM`、`Slider(steps=3)`、行宽四档按钮、方向性 docking/比例尺寸** | ✅ 已被取代（v5／v6，2026-11-20） | 当前排版浮层统一右上锚定、无把手、无动画；行宽用 `WIDTH_PERCENT = [0, 55, 70, 85]` 百分比，字号与行宽均为索引步进器，六段单行。 | 见 KNOWN_PITFALLS §20 的「排版决策演进摘要」；不要恢复 `em` 模型、比例分支、滑块、四档按钮或 `TypographyDockHandle`。 |
| **`if (IS_EINK) snap() else spring()` / `EInkConfig.DISABLE_ANIMATIONS` 说法** | ✅ 已被推翻 | 生产代码无 `snap()` / `spring()` 调用，也没有全局动画开关；`EntryListScreen.EntryItem` 滑删背景 `AnimatedVisibility(fadeIn/out(tween(300)))` 无 flavor 分支，`SnackbarHost` 淡入淡出保留（B6）。 | 文档不得再把这些写成现行机制；不得捏造 `EInkConfig` 引用或「E-Ink 完全无动画」。 |

### 5.3 仅历史记录、不按现状同步的文档

- `CHANGELOG.md`：所有历史版本段、旧测试链（208→…→253→284 中的历史值）与当时结论只读；不按现状回写历史数值。历史记录若曾夸大 UI 冒烟点击范围，以当前 AGENTS §0.2／§8 与 KNOWN_PITFALLS §6 为准，不篡改历史条目。
- `RELEASE_NOTES.md`：当前为 **v1.4.1 冻结快照**（APK 名、字节数、284 例、限制说明等不改）；下次发版整份重写。
- `doc/archive/` 12 份历史正文与 `doc/MIGRATION_GUIDE.md`、`doc/DETAILED_MIGRATION.md`、`doc/BRANCH_COMPARISON.md`、`doc/WORK_LOG.md` 等 L3 历史存档只读：其中 `EInkConfig`、`EInkUtils`、`FlavorUsageExample`、旧版本号、旧配置示范、`usesCleartextTraffic` 等是历史考古，**不得照抄为现状**，也不得据此「清理」当前代码。
- `API Reference.md`：Miniflux 上游 API 快照，外部资料，不是本项目实现；本项目接口唯一真源是 `network/MinifluxApi.kt`。
