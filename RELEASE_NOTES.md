# MiniRead v1.4.1

> **发布说明**：本文描述 v1.4.1 tag（2026-12-23）发布当时的状态，按约定冻结；后续发版将整份重写而非追加，历史演进见 [CHANGELOG.md](CHANGELOG.md)，当前版本真源见 [app/build.gradle.kts](app/build.gradle.kts)。文中「本次执行成功」为发布当时记录，非重新构建结论。

MiniRead 是基于 Jetpack Compose + Material Design 3 的 Miniflux 自建 RSS 服务 Android 客户端。

- **版本**：v1.4.1（versionCode 141）
- **Tag**：`v1.4.1`
- **渠道**：GitHub Releases（仅此渠道分发）

## 下载

两个产品变体可**同时安装在同一台设备**上，互不冲突：

| 变体 | APK 文件 | applicationId | 适用设备 |
|------|----------|---------------|----------|
| Standard（标准版） | `MiniRead-standard-v1.4.1.apk` | `com.i.miniread` | 常规 Android 手机 / 平板 |
| E-Ink（墨水屏版） | `MiniRead-eink-v1.4.1.apk` | `com.i.miniread.eink` | 电子墨水屏设备 |

## 本版重点：更稳的登录、阅读与列表

### 上线后第一眼能感觉到的变化

- **文章加载失败不再卡在“加载中”**：离线、401 或文章被删除时，正文区会显示“文章加载失败”和“重试”按钮；以前只停在加载文案，还会把错误带到分类页。
- **Today 页的“上一篇 / 下一篇”恢复**：从“今日”进入文章后，底部翻篇按钮可以正常切换；以前第一次打开时列表为空，按钮只会提示“已经是第一篇/最后一篇”。
- **自动已读更准确**：以前用物理像素比较正文高度，在高密度手机上，一些两三屏长的短文章打开后 500ms 就会被自动标为已读；现在统一按 CSS 坐标系判断。
- **分类页刷新会更新分类本身**：新增、改名或删除的分类，点顶栏刷新后就能看到；进入分类页只发一次请求。
- **未读计数失败不再“假装全读”**：计数请求失败时保留上次结果；首次尚未加载完时先显示全部订阅源，而不是把它们全部藏起来。
- **编辑订阅源排序更踏实**：后台未读计数刷新不会再把未保存的上下移动重置；标记订阅源/分类已读成功后，未读数会跟着刷新。
- **登录更宽容也更安全**：Base URL 缺少 `https://` 会自动补齐，缺少结尾 `/` 会自动加上，带子路径（如 `https://host/miniflux/`）会原样保留；token 输入框改为密码遮掩，输入变化会清除旧错误。

### 影响特定用户的问题修复

- **Android 7.1（API 25）**：列表页的时间格式化改回复用 `SimpleDateFormat` 的 `ArticleHtml.formatPublishedAt`，删掉了 `java.time` 与 `@RequiresApi(O)`，修复打开今日/条目列表时的崩溃风险。
- **Miniflux 部署在子路径下的用户**：`mark-all-as-read` 与收藏接口去掉前导 `/`，请求不再丢失 `/miniflux/` 前缀；`deleteFeed` 改用 `Response<Void?>` 安全处理 204 空响应。
- **冷启动**：`MainActivity` 从两处并行读 DataStore 改为单点初始化，避免先闪登录页；读取期间保持空白；保存过的旧 URL 会自动迁移为规范化格式。
- **外链与分享**：空的文章 URL 不再生成 `"null"` 分享文本，也不再触发 `Uri.parse(null)`；没有浏览器可打开链接时会给出 Snackbar 提示而不是崩溃。

### 安全与 WebView 加固

- 阅读页模板加入 CSP `script-src 'none'`，禁止正文 HTML 执行脚本；WebView 显式关闭文件与 content 访问；非 `http(s)` 链接不再交给 WebView 内部加载。
- 定向拦截的配置判定改为每次请求读取最新状态，不再被首次组合时的旧闭包定格；成功拦截的响应流在关闭时归还 OkHttp 连接。
- Retrofit 初始化与日志不再输出完整 Base URL，仅记录主机名；token 仍走 `EncryptedSharedPreferences`，备份排除规则不变。
- 拦截响应的 MIME / charset 判定抽到 `InterceptMime`，并新增 9 例纯 JVM 回归测试；Base URL 规范化抽到 `ServerUrl`，新增 22 例测试。

> ⚠️ **行为变化**：模板 CSP 会有意阻止文章内容中的脚本执行。依赖脚本的少数嵌入内容可能不再运行；这是对不可信 RSS 正文的收紧，截图/图片/正常排版不受影响。

## 已知限制与未完成项

- **CSP 与原生热更新需真机回归**：主题深浅切换、排版字号/行距/行宽即时生效以及自动已读依赖原生 `evaluateJavascript`。按 Chromium 语义它不受页面 CSP 限制，但不同 OEM WebView 可能有差异，建议升级后在自己的设备上实际切换一次主题和排版。
- **Android 7.0–11 的配色仍是 Compose 模板紫**（`#6650a4`）。系统取色（Material You）要求 API 31+，`minSdk` 为 25，这部分用户拿不到动态取色；改用图标色 `#029888` 仍记录在 `TECH_DEBT.md` D1，本版未实施。
- **`Shapes` 未接入主题**：圆角仍散落为手写值（`TECH_DEBT.md` D3）。
- **未接入墨水屏厂商 SDK**（ONYX / Boyue 等），E-Ink 版本仍通过高对比配色与减少动画优化。
- 文章页顶栏“刷新”在服务端正文没有变化时仍是空操作（`TECH_DEBT.md` B3，等待产品决策）。

## 质量状态

- 纯 JVM 单测：**284 例**（双 flavor 各跑一次，共 568 次执行，0 失败 / 0 错误 / 0 跳过；19 个测试文件）。
- 本次新增 `ServerUrlTest` 22 例、`InterceptMimeTest` 9 例，覆盖 URL 规范化与拦截 MIME/charset 规则。
- 本地 clean 构建通过：`clean assembleStandardRelease assembleEinkRelease testStandardDebugUnitTest testEinkDebugUnitTest`。
  - Standard release APK：6,061,412 bytes（约 5.78 MB）
  - E-Ink release APK：6,064,136 bytes（约 5.78 MB）
  - `aapt2 dump badging` 确认两款包均为 `versionCode='141' versionName='1.4.1'`
- 本地 release 因无正式 keystore 按项目约定回退 debug 签名，仅用于构建回归；正式发布由 GitHub Actions 的 `release.yml` 使用仓库 secrets 签名，并在上传前校验证书 SHA-256。
- UI 冒烟测试 5 例（`connectedStandardDebugAndroidTest`）仍依赖 AVD/真机，不包含在本地 JVM 单测中。

## 升级说明

- 从 v1.4.0 或更早版本升级**无需迁移操作**；已有 token、定向拦截配置、Feed 排序与阅读排版配置保持不变。
- 已保存但没有结尾 `/` 的 Base URL 会在首次启动时自动补全并写回；带子路径的实例地址会保留子路径。
- 若使用局域网 `http://` 实例且以前输入的是不带协议的 `host:port`，本版会按 `https://` 处理；请明确填写 `http://host:port/`（旧版这种输入本来也会被 Retrofit 拒绝）。
- 如果你依赖文章 HTML 内的脚本（例如个别内嵌互动内容），本版会按安全策略阻止其执行；普通图片、链接、代码块和排版设置不受影响。
