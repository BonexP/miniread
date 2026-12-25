# 设备兼容性记录

> **L2 参考**（2026-12-23 按 HEAD `b5cff60` / `v1.4.1` 核实）。本文只记录**已发生的验证及其条件、局限**，以及**尚未验证**的设备与能力，**不是普适兼容性承诺**。现行红线和设计约束以 [AGENTS.md](../AGENTS.md) 为准；历史论证见 [KNOWN_PITFALLS.md](./KNOWN_PITFALLS.md)，UI 差异见 [UI_DIFFERENCES.md](./UI_DIFFERENCES.md)。路径相对，代码以文件 + 符号名定位。

## 1. 适用基线与边界

| 项 | 事实 |
| --- | --- |
| SDK 基线 | `minSdk 25` / `targetSdk 34` / `compileSdk 34`（`app/build.gradle.kts`） |
| 两个 APK | `standard`（`com.i.miniread`，`IS_EINK=false`）与 `eink`（`com.i.miniread.eink`，`IS_EINK=true`），applicationId 不同、可同机共存 |
| 渲染依赖 | Android 系统 WebView 渲染正文 HTML/CSS；`template.html` 含 CSP `script-src 'none'`，主题与排版热更新、自动已读判定依赖原生 `evaluateJavascript` |
| E-Ink 判定 | 仅编译期 `BuildConfig.IS_EINK`，**没有厂商设备检测、没有 ONYX / 海信 / 其它厂商 SDK** |

`EInkConfig.kt` / `EInkUtils.kt`（含 `isEInkDevice` / `RefreshMode` / `refreshScreen`）已于 2026-12-01 删除（issue #32，全仓零引用）。因此：

- **不支持**全局刷新 / 局部刷新 / 刷新模式选择 / 自动设备识别；任何型号都不会因安装 `eink` APK 而获得厂商级刷屏控制。
- 残影、闪烁、刷新速度与触摸延迟完全取决于设备硬件与系统 ROM，App 只能约束自身行为（高对比配色、无 scrim/阴影/半透明、关键交互瞬切、隐藏 E-Ink WebView 滚动条）。
- 正文图片由 WebView 与 CSS 渲染，没有 Coil/`AsyncImage` 图片管线，也没有 CSS `grayscale()` 转换。

## 2. 已记录的验证（含日期、条件与局限）

以下记录来自 [KNOWN_PITFALLS.md](./KNOWN_PITFALLS.md) 的 issue #19 演进过程；**本次文档重写未执行新的设备或 Gradle 验证**，也未把单机结果外推为全机型结论。

| 日期 | 环境 / 设备 | 条件与方式 | 记录到的结果 | 局限 |
| --- | --- | --- | --- | --- |
| 2026-11-19 | `Medium_Phone_API_36.0` 模拟器，411×914dp @420dpi | `assembleStandardDebug` → `adb install` → `uiautomator dump`（真实 bounds）→ `screencap` 像素采样 → `input swipe` / `input mouse scroll` | 确认 `PointerEventPass.Final` 只消费 `!isConsumed` 残留时，浮层滚动、鼠标滚轮与「不透传 WebView」同时成立；实测 `size(48.dp)` 的 `+`/`−` 按钮因 M3 默认 `contentPadding` 24dp×2 使内容宽为 0、字形不渲染；确认六段单行后的可视高度 | 仅 `standard` debug 与模拟器；未覆盖 E-Ink APK 与物理墨水屏 |
| 2026-11-19 | `Medium_Tablet` 模拟器，800×500dp @320dpi | 同上 v4 复测 | 平板横屏下正文 Box 高约 356px < 480px，`tablet_styles.css` 高度守卫不命中，正文回落手机模型（14.08px），而 Kotlin 侧窗口宽度仍满足 rail 判据；成为「排版不能按设备类别推算 CSS 像素」的确定性反例 | 仅该尺寸/方向组合，不代表所有平板横屏 |
| 2026-11-19 ~ 11-20 | 用户真机（机型 / Android / WebView 版本未在仓库留档） | 用户反馈驱动 v4/v5/v6 修复：`+/−` 字形不可见、假 drag handle、字号定性词、四档按钮换行、行宽「默认」与「宽」反序、浮层贴右侧中部与 `Aa` 脱节、平板上「宽」仍很窄 | 促成 v4 单行 + `contentPadding = 0.dp`、v5 右上锚定百分比字号 + 索引步进器、v6 行宽百分比 | 具体设备与系统版本未知，**不可当作某型号兼容性认证** |
| 2026-11-20 | 800×1280dp 平板，WebView 宽 700dp（同一篇文章、同一屏） | 用户第二轮真机反馈 + 截图像素量测（稀疏文字行左缘） | v5 `em` 模型下「全宽」667dp（95%）、「宽」23em 仅 280dp（40%），一档差 2.4 倍；v6 改成 `WIDTH_PERCENT = [0, 55, 70, 85]` 后取消了 `em` 双重放大路径 | 单机单篇文章量测；百分比布局相对包含块等比由代码保证，但跨机型像素未逐一实测 |

测试基线（非设备兼容性矩阵）：纯 JVM 单测 19 个文件 / 284 例（`testStandardDebugUnitTest`、`testEinkDebugUnitTest`）；UI 冒烟测试 `ui/ListItemSmokeTest.kt` 5 例（`connectedStandardDebugAndroidTest`，需 `~/.android/debug.keystore` 文件访问）。它们的通过不证明任何具体 E-Ink 机型可用。

## 3. 未验证设备（不要写成「已测试」或「已支持」）

下列型号在早期文档中被列作「已测试 / 已知可用」，但原文同时注明「未实际测试」，仓库中也**没有对应的真机测试报告**：

- ONYX BOOX Nova Air / Note Air / Tab Ultra
- 海信 A5 / A9
- Likebook Mars / Muses、Boyue Likebook、Meebook 等其它 E-Ink Android 设备

正确表述：**未在本项目验证**；它们只需满足 `minSdk 25` 且可安装对应 APK，功能边界见第 4 节的条件性说明，不能声称已支持厂商刷新 API。ONYX SDK / 海信 SDK 均未接入。

## 4. 条件性能力与已知限制

| 能力 | 实际条件 / 限制 |
| --- | --- |
| E-Ink 音量键翻页 | 仅 `BuildConfig.IS_EINK`；`MainActivity.onKeyDown` 在 `ACTION_DOWN` 且 `repeatCount == 0` 时读取 `activeWebView`（由 `ArticleWebView` 的 `DisposableEffect` 调 `setActiveWebView` 登记/清理），`KEYCODE_VOLUME_UP` → `scrollBy(0, -500)`、`KEYCODE_VOLUME_DOWN` → `scrollBy(0, 800)`。**不依赖 `currentFocus`**。WebView 未登记、或设备 ROM / 厂商在系统层拦截并重映射音量键时，按键保持系统默认行为；没有用户开关 |
| WebView 焦点与滚动条 | `ArticleWebView` 仅 E-Ink 分支设置 `isFocusable` / `isFocusableInTouchMode`、请求焦点（含 500ms 延迟重试）与 `isVerticalScrollBarEnabled = false`；焦点请求是历史遗留优化，已不是音量键取用依据 |
| E-Ink 视觉一致性 | `EInkLightColorScheme` 强制浅色；显式覆盖的是 `primary` / `secondary` / `tertiary`、`background` / `surface`、`on*` 与 `primary/secondary/tertiaryContainer`，未覆盖的 M3 token（如 `surfaceVariant` / `outline` / `onSurfaceVariant`）仍回落浅色 token 默认值。因此新组件若不显式传色可能出现灰；关键控件（列表卡片、阅读底栏、Snackbar、排版面板）已按纯白 + 2dp 黑框或黑白线框收口，允许 `DarkGray` 作次层级；白名单选择器弹窗为 1dp 黑框 |
| 动画 | 关键阅读 / 排版 / 设置交互刻意瞬切、无 scrim/阴影/入场动画；但 `EntryListScreen.EntryItem` 的 `fadeIn/fadeOut(tween(300))` 与 `SnackbarHost` 淡入淡出为两 flavor 共享，**不是全应用零动画** |
| 阅读页主题与 CSP | `ReaderThemeResolver.isDarkMode(isEink, systemNightMode)` 是唯一判据（`loadHtmlContentAsync` 与 `ArticleWebView` 的 `LaunchedEffect(pageLoadTick, isDarkTheme)` 两处都走）；两份主题 CSS 各 0 处 `prefers-color-scheme`。升级 WebView 系统组件或改动 CSP 必须真机回归主题切换、排版即时生效与自动已读 |
| 平板 CSS 守卫 | `tablet_styles.css` 的 `(min-width:600px) and (min-height:480px)` 与 `(min-width:840px) and (min-height:480px)` 按 WebView 视口生效；矮横屏（如 800×500dp 平板正文 Box ≈356px）不命中，会回落手机字号模型，属已知且有据可查的行为 |
| 阅读位置与旋转 | `configChanges` + 单一 `NavHost` + `ReadingPositionResolver.needsRestoreAfterLayoutChange`；纯布局变化若原生落点正确则不 `scrollTo`。具体机型的 Chromium 滚动锚定行为未逐一实测 |
| 本地构建/签名 | 本机无 `KEYSTORE_FILE` 时 release 回退 debug 签名（`hasReleaseKeystore`），仅用于回归；正式机测应使用 CI 正式签名 APK |

## 5. 后续设备记录模板

新增真机记录时，请逐项填写并注明「单机记录」，不得由一台设备推广到全系列：

```markdown
- 日期：YYYY-MM-DD
- 设备型号 / 厂商 / Android 版本 / WebView 版本：
- APK flavor 与版本（如 eink 1.4.1 / 141，debug 或 release 签名）：
- 条件：网络、分辨率、方向、系统字号、是否开启深色/护眼/厂商刷新模式
- 验证项与结果（含日志或截图证据）：
- 局限与未覆盖项：
```

早期版本文档中的 ONYX/海信「刷新控制」示例是 2025 年未实现的规划，属于历史资料，见 [KNOWN_PITFALLS.md](./KNOWN_PITFALLS.md) 与 `doc/archive/`（L3 只读，不得据此判断现状）。
