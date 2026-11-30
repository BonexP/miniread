# MiniRead v1.3.0

> **补注（2026-11-30）**：本文描述 v1.3.0 tag（2026-11-22）发布当时的状态。此后仓库有若干未发版改动（CI 接入、单测 241→250、`EInkConfig.Colors` 转 0 引用等），已记入 `CHANGELOG.md` 的 `[Unreleased]`。凡本文与当前 `main` 冲突处，以 `AGENTS.md` 与 `CHANGELOG.md` 为准。

MiniRead 是基于 Jetpack Compose + Material Design 3 的 Miniflux 自建 RSS 服务 Android 客户端。

- **版本**：v1.3.0（versionCode 130）
- **Tag**：`v1.3.0`
- **渠道**：GitHub Releases（仅此渠道分发）

## 下载

本次发布提供两个产品变体，可**同时安装在同一台设备**上，互不冲突：

| 变体 | APK 文件 | applicationId | 适用设备 |
|------|----------|---------------|----------|
| Standard（标准版） | `MiniRead-standard-v1.3.0.apk` | `com.i.miniread` | 常规 Android 手机 / 平板 |
| E-Ink（墨水屏版） | `MiniRead-eink-v1.3.0.apk` | `com.i.miniread.eink` | 电子墨水屏设备 |

## 本版重点：阅读页可调排版（issue #19）

阅读页顶栏新增「Aa」入口，点开即可调节**六项正文排版**，全部**全局生效、持久化、即时预览**，且调节时不打断当前阅读位置：

| 项目 | 范围 |
| --- | --- |
| 字号 | 四档 `85% / 100% / 120% / 150%` |
| 行距 | 1.4 – 2.0（step 0.1） |
| 行宽 | 窄 / 中 / 宽 / 全宽（55% / 70% / 85% / 不限） |
| 段落间距 | 0.8 – 2.0 em |
| 正文字体 | 无衬线 / 衬线 |
| 对齐 | 左对齐 / 两端对齐 |

### 设计取舍说明

这一版经历了五轮真机迭代（v2 → v6），几处结论值得说明：

- **面板形态**：从「顶栏下占空间横条」改为**覆盖式浮层**，四形态统一贴右上角、锚定在 `Aa` 按钮下方。遮挡正文是**既定取舍**——换来「开合不改变 WebView 尺寸」，从而避免平板横屏时正文被压到 <480px 而触发平板样式失效、真实重排。
- **字号用百分比而非 px**：默认档手机正文约 17.6px、平板约 22.5px，**任何"像字号"的整数必在一类设备上说谎**。百分比是 `textZoom` 的输入比例，跨设备精确成立。
- **行宽用百分比而非 em**：v5 曾用 `em`，但 `em` 相对字号、会被 `body{font-size}` 与 WebView text autosizing 双重放大——实测平板上「宽」档只占 WebView 宽度的 **40%**，而「全宽」占 95%，一档差 2.4 倍。改为 `max-width:百分比` 后只参与布局计算，与字号/设备解耦。
- **E-Ink 无动画、无遮罩、纯黑白**：面板瞬切出现，不用 Dialog/Drawer/Popup（scrim 在墨水屏上是灰块）。

## 其他变更

- **列表卡片双形态统一**：`CategoryItem` / `FeedItem` / `EntryItem` 三处各自手写的 standard/E-Ink 分支收敛为单一 `MiniCard`，`BuildConfig.IS_EINK` 分支 56 → 47 处。**视觉输出与改动前一致**（等价抽取，非重设计）。
- **新增 UI 冒烟测试**：`ListItemSmokeTest` 5 例（三个列表项渲染/点击 + 排版面板六段存在 + `+/−` 字形存在）。此前全仓单测全是纯逻辑、UI 层零覆盖。
  - 发布时该测试只在本地手动跑；**v1.3.0 发布后已接入 CI**：`build.yml` 增加 `workflow_dispatch` 手动 job 起 AVD 跑 `connectedStandardDebugAndroidTest`。

## 已知限制与未完成项

- **Android 7.0–11 的配色仍是 Compose 模板紫**（`#6650a4`）。系统取色（Material You）要求 API 31+，`minSdk` 为 25，因此这部分用户拿不到动态取色。已确定改用应用图标色 `#029888`（青绿），**本版未实施**，记录于 `TECH_DEBT.md` D1。
- **`Shapes` 未接入主题**：圆角仍散落为手写 `RoundedCornerShape(8/12/16.dp)`，未统一到 `MaterialTheme(shapes = ...)`。记录于 `TECH_DEBT.md` D3。
- **`EInkConfig.Colors` 内含灰色**（`#F5F5F5` / `#757575` / `#BDBDBD`），与「E-Ink 无灰」红线冲突；原唯一引用方示例文件已删除，现 0 引用、不影响真实界面。记录于 `TECH_DEBT.md` D2。

## 质量状态

- 纯 JVM 单测：**250 例**（双 flavor 各跑一次；241 + 后补 `ReadingPositionPolicyTest` 9 例）
- UI 冒烟测试：**5 例**（Medium_Tablet 上通过）
- 双 flavor 构建通过（`assembleStandardDebug` / `assembleEinkDebug`）

## 升级说明

- 从 v1.2.x 升级无需任何迁移动作。
- 排版配置是 6 个独立 `typo_*` DataStore key，`clearAll()`（重新登录）会一并清回默认值。
- **行宽档位的物理宽度与 v1.2.x 的等价概念不同**：旧版「窄/中/宽」为 24/32/40em，新版为 55%/70%/85% 相对宽度——若你之前调过行宽，升级后观感会变（通常是变宽），重新调一次即可。

## 1.2.2 内容

- **深色模式下引用段落终于看得清了**（issue #18）：此前深色主题里引用块底色仍是浅色、文字发灰，最低对比度只有 1.34:1，基本没法读。根因不是漏了一条颜色，而是深色样式表内部又做了一次「是不是深色」的判断——与应用侧的选择不同源，两者不同步时浅色规则就露了出来。现深色取值直接写进基础规则，引用块对比度提升到 9.02:1（WCAG AAA）。
- **平板引用块配色一并收拾**：平板样式表不再自己声明引用块颜色，浅色配色归主题表，深色竖线在手机 / 平板两档统一，不再随屏幕尺寸漂移。
- 浅色与 E-Ink 观感逐像素不变。
