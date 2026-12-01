# MiniRead v1.4.0

> **补注（2026-12-01）**：本文描述 v1.4.0 tag（2026-12-01）发布当时的状态。凡本文与当前 `main` 冲突处，以 `AGENTS.md` 与 `CHANGELOG.md` 为准。

MiniRead 是基于 Jetpack Compose + Material Design 3 的 Miniflux 自建 RSS 服务 Android 客户端。

- **版本**：v1.4.0（versionCode 140）
- **Tag**：`v1.4.0`
- **渠道**：GitHub Releases（仅此渠道分发）

## 下载

两个产品变体可**同时安装在同一台设备**上，互不冲突：

| 变体 | APK 文件 | applicationId | 适用设备 |
|------|----------|---------------|----------|
| Standard（标准版） | `MiniRead-standard-v1.4.0.apk` | `com.i.miniread` | 常规 Android 手机 / 平板 |
| E-Ink（墨水屏版） | `MiniRead-eink-v1.4.0.apk` | `com.i.miniread.eink` | 电子墨水屏设备 |

## 本版重点 1：APK 体积减半（issue #20）

**release 包 15.68MB → 5.78MB（-63%）**，debug 31.40MB → 19.29MB。

删掉的是两个从来没起过作用的资产：`assets/fonts/`（19 个 ttf，17.8MB）与 `magick.css`。

判断依据不是「看起来没人用」，而是两条硬证据：

- `magick.css` 里有 18 处 `@font-face`，**全部指向 `.woff2`**；而 `fonts/` 目录里**一个 `.woff2` 都没有**，只有 `.ttf`。**这些引用本来就一条都对不上**——即使它被注入过，字体也加载不出来。
- 全仓没有任何 Kotlin 代码或 CSS `@import` 读取 `magick.css`。

「衬线」字体选项不受影响，它一直用的是系统字体族（`Georgia` 等）。

## 本版重点 2：阅读页定向拦截修复（issue #41）

这个功能用于给需要 Referer 的图片源（如某些图床）代发请求。之前它有三个互相叠加的问题，**真机验证后已确认修复**：

1. **所有资源都被标成 `text/html`** —— 图片、CSS、字体全部拿到错误的内容类型。
2. **把 `Content-Encoding`（`gzip`/`br`）当成字符集传给 WebView** —— 而我们交给 WebView 的字节已经是解压后的明文了。
3. **二进制资源也被按文本解码** —— 图片字节因此被破坏。

另外还发现并修复了第四个：**每次打开文章都会抛一次异常**。原因是 WebView 会把 `data:` URI 也送进拦截回调（包括 `loadDataWithBaseURL` 生成的正文本身），而 HTTP 客户端只接受 http/https。这个异常此前一直被静默吞掉，是在加了诊断日志之后才浮出来的。

现在开启拦截后，日志里会看到类似：

```
D/InterceptWeb: <-- 200 | ct=image/webp | mime=image/webp | enc=binary | ... | referer=https://sspai.com
```

`enc=binary` 表示二进制资源走的是正确路径。

## 其他变更

- **删除约 325 行零引用死代码**：两份 `EInkConfig`/`EInkUtils`（全仓零 import）、`AdaptiveLayoutHelper` 的 4 个零调用成员与 2 个死枚举（97 → 25 行）、`DataStoreManager` 的两个零消费方 Flow（254 → 221 行）。
- **`ReaderTypographyPanel` 去重**：663 → 629 行，排版控件里重复的三块样式配方收敛为一份。48dp 触控尺寸不变。
- **文档口径校正 10 处**：修正了一批与代码不符的陈述，包括一处与硬约束**相反**的说法（E-Ink 底栏被写成「保持默认 80dp」，实际必须 48dp）。
- **`markEntryAsRead` 的底层调用名修正**：它一直调用的是 `markEntryAsUnread`（靠请求体里的 `status` 字段才是对的），名字与行为相反，已重命名为语义中立的方法。
- 删除了 3 个零引用的构建脚本与若干零调用方法。

## 已知限制与未完成项

- **Android 7.0–11 的配色仍是 Compose 模板紫**（`#6650a4`）。系统取色（Material You）要求 API 31+，`minSdk` 为 25，这部分用户拿不到动态取色。已确定改用图标色 `#029888`（青绿），**本版未实施**，记录于 `TECH_DEBT.md` D1。
- **`Shapes` 未接入主题**：圆角仍散落为手写 `RoundedCornerShape(8/12/16.dp)`。记录于 `TECH_DEBT.md` D3。
- **未接入墨水屏厂商 SDK**（ONYX / Boyue 等），全刷/局刷仍是占位实现。

## 质量状态

- 纯 JVM 单测：**253 例**（双 flavor 各跑一次，共 506 次执行，0 失败）
- UI 冒烟测试：**5 例**（需 `connectedStandardDebugAndroidTest` + AVD）
- 双 flavor 构建通过；release 15.68MB → 5.78MB 实测（`clean` 后全量构建）

## 升级说明

- 从 v1.3.x 升级**无需任何迁移动作**。
- 删除的代码与资产全部零引用，对运行时行为无影响。
- 若你从未在隐藏设置页开启过定向拦截，本版对它没有可见变化。
- 若你之前调过阅读排版（字号/行距/行宽等），配置保持不变。
- ⚠️ **APK 体积变化明显**：如果你的设备空间紧张，这次升级会释放约 10MB。
