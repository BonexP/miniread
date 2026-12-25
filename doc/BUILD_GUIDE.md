# MiniRead 完整构建指南

> **L1 权威**：构建、签名、CI 与排障的完整说明。日常命令矩阵见 [QUICK_BUILD_REFERENCE.md](QUICK_BUILD_REFERENCE.md)；双 flavor 机制见 [BUILD_FLAVORS_GUIDE.md](BUILD_FLAVORS_GUIDE.md)；发版操作见 [../.agents/skills/miniread-release/SKILL.md](../.agents/skills/miniread-release/SKILL.md)。

## 1. 版本与工具链事实

版本号**唯一真源**是 [../app/build.gradle.kts](../app/build.gradle.kts) 顶部的 `appVersionName` / `appVersionCode`（当前值见 [../AGENTS.md](../AGENTS.md) §0.2／§1，本文不复制数字以免漂移）。`defaultConfig` 直接引用这两个 extra 值；只有 `debug` buildType 加 `versionNameSuffix = "-debug"`（`debugVersionSuffix`），**禁止**给 flavor 或 release 加版本名后缀。CI 发布按 `github.ref_name` 命名产物，与附注 tag 文本对应。

| 项 | 当前取值 |
| --- | --- |
| namespace / applicationId | `com.i.miniread`；`eink` flavor 追加 `.eink` |
| minSdk / targetSdk / compileSdk | 25 / 34 / 34 |
| Java / `kotlinOptions.jvmTarget` | 1.8 |
| AGP / Kotlin / Gradle wrapper | 8.4.0 / 1.9.10 / 8.6 |
| Compose BOM / `kotlinCompilerExtensionVersion` | 2024.02.00 / 1.5.3（无 KSP） |
| CI JDK | 17（Temurin） |
| `gradle.properties` | `org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8`，`android.useAndroidX=true`，`android.nonTransitiveRClass=true`；`org.gradle.parallel` 默认注释关闭 |

`material-icons-extended` 版本由 Compose BOM 托管，不写 version；`androidx.preference` 仍在依赖中（配套历史遗留 `SettingsFragment`）。

## 2. Android Studio 构建

1. 打开 `View → Tool Windows → Build Variants`，在 `app` 模块选择 `standardDebug` / `standardRelease` / `einkDebug` / `einkRelease`。
2. 点 Run / Debug 安装所选变体；`./gradlew tasks` 与 Gradle 面板列出全部可用任务。
3. `Build → Generate Signed Bundle / APK` 不是正式发布路径：本地无正式 keystore 时 release 会回退 debug 签名，仅用于回归。

## 3. 命令行构建与产物

Windows 用 `gradlew.bat`，Unix/Git Bash 用 `./gradlew`。命令清单见 [QUICK_BUILD_REFERENCE.md](QUICK_BUILD_REFERENCE.md)；此处只说明结果与约束：

- 四个变体：`standardDebug`、`standardRelease`、`einkDebug`、`einkRelease`。
- 产物路径：`app/build/outputs/apk/<flavor>/<buildType>/app-<flavor>-<buildType>.apk`。
- `debug`：`isMinifyEnabled = false`，`isDebuggable = true`，版本名带 `-debug`。
- `release`：`isMinifyEnabled = true` + `isShrinkResources = true`，版本名无后缀；启用 R8 后必须回归**定向拦截与图片加载**（见 [AGENTS.md](../AGENTS.md) 坑 10）。

## 4. 签名机制

`app/build.gradle.kts` 通过 `hasReleaseKeystore` 决定是否配置正式签名：仅当环境变量 `KEYSTORE_FILE` 非空**且对应文件存在**时，`signingConfigs.release` 读取 `KEYSTORE_FILE`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`；否则 `buildTypes.release` 回退 `signingConfigs.debug`。

- 本地回退签名**只用于构建回归**，不能作为分发包；`local.properties` 只保存 SDK 路径，不参与签名。
- 正式发布由 CI 的 `release.yml` 解码 `KEYSTORE_BASE64` 到 `$RUNNER_TEMP/my-release-key.jks` 并注入上述四个环境变量。
- `release.yml` 在上传前执行 `Verify release signing` 安全闸：对每个 release APK 跑 `zipalign -c -p 4`、`apksigner verify --print-certs`，拒绝含 `Android Debug` 的证书，并要求证书 SHA-256 与解码出的 release keystore 完全一致；任一不满足即 fail the build，不会发布 debug 签名的 release 包。

所需 GitHub Secrets（`Settings → Secrets and variables → Actions`）：

| Secret | 用途 |
| --- | --- |
| `KEYSTORE_BASE64` | release keystore 的 Base64 内容（CI 解码到临时文件） |
| `KEYSTORE_PASSWORD` | keystore 密码 |
| `KEY_ALIAS` | 签名密钥别名 |
| `KEY_PASSWORD` | 密钥密码 |

生成 Base64：`base64 -w 0 your-keystore.jks`（Linux）或 `base64 -i your-keystore.jks | pbcopy`（macOS）。不要把 keystore 或密码提交到仓库。

## 5. GitHub Actions

### `build.yml`（[../.github/workflows/build.yml](../.github/workflows/build.yml)）

触发：`push` / `pull_request` 到 `main`、`develop`，以及 `workflow_dispatch`。`build` job 依次执行：

1. 双 flavor 纯 JVM 单测：`testStandardDebugUnitTest testEinkDebugUnitTest`（当前例数见 [../AGENTS.md](../AGENTS.md) §0.2／§3）。
2. 双 flavor lint：`lintStandardDebug lintEinkDebug`。
3. 分别构建 `assembleStandardDebug`、`assembleEinkDebug`，上传两个 artifact：`MiniRead-standard-debug`、`MiniRead-eink-debug`（保留 30 天）。
4. 仅 `pull_request` 时额外跑 `assembleStandardRelease`、`assembleEinkRelease`，验证 R8 / 资源收缩能通过（此时无 keystore，回退 debug 签名，仅作构建校验）。

`ui-smoke` job 仅在 `workflow_dispatch` 时启动：用 `reactivecircus/android-emulator-runner@v2` 起 API 34 AVD（必要时生成 `~/.android/debug.keystore`），执行 `connectedStandardDebugAndroidTest`（`ListItemSmokeTest` 5 例：三个列表项标题渲染、排版面板六段存在、`+/−` 字形存在；**仅 `CategoryItem` 断言点击回调**）。

### `release.yml`（[../.github/workflows/release.yml](../.github/workflows/release.yml)）

**唯一触发条件**：`push` 到 `v*` tag（如 `v1.4.1`）；不依赖附注 tag 内容，只用 `github.ref_name`。`permissions.contents: write`，`cancel-in-progress: false`。

完整流程：

1. Checkout、JDK 17（`setup-java@v4`）、Gradle（`setup-gradle@v4`）、Android SDK（`android-actions/setup-android@v4`，v2 会因 Google 移除 `tools` 包失败）。
2. 解码 `KEYSTORE_BASE64` 到 `$RUNNER_TEMP/my-release-key.jks`，写入 `KEYSTORE_FILE` 到 `$GITHUB_ENV`。
3. 双 flavor 单测：`testStandardDebugUnitTest testEinkDebugUnitTest`。
4. 分别构建 `assembleStandardRelease`、`assembleEinkRelease`，注入 keystore 相关 secrets。
5. `Verify release signing`：`zipalign -c -p 4` + `apksigner verify --print-certs`、拒绝 Android Debug 证书、比对证书 SHA-256 与 keystore 指纹。
6. 重命名为 `MiniRead-standard-${{ github.ref_name }}.apk` / `MiniRead-eink-${{ github.ref_name }}.apk`。
7. `softprops/action-gh-release@v2` 创建 GitHub Release 并上传两个 APK，正文列出两变体文件、applicationId 与同机共存说明。

🚫 **推送远程 / 打 tag / 建 Release 每次需用户明确授权**；发布操作按 [../.agents/skills/miniread-release/SKILL.md](../.agents/skills/miniread-release/SKILL.md) 执行，tag 归 git 独占（`git tag -a`），不得用 `jj tag set` 或 `jj git push --all`。

## 6. 故障排除

| 症状 | 原因与处理 |
| --- | --- |
| `Task 'assembleStandard' not found` | Gradle 任务区分大小写；用 `assembleStandardDebug` 等完整变体任务名 |
| Release 包是 debug 签名 | 检查 `KEYSTORE_FILE` 是否非空且文件存在；四个签名环境变量只对 Gradle 进程可见。CI 上出现此情况会被 `Verify release signing` 拦下，先查 secrets 与 Base64 解码 |
| 切换 Build Variant 后代码提示异常 | Android Studio `File → Invalidate Caches... → Invalidate and Restart` 后重新同步 |
| APK 找不到 | 查 `app/build/outputs/apk/<flavor>/<buildType>/app-<flavor>-<buildType>.apk` |
| `connectedStandardDebugAndroidTest` 报 keystore 相关错误 | 仪器测试需要 `~/.android/debug.keystore`（及 `.lock`）；受限沙箱下需放开该路径的文件访问，CI 的 `ui-smoke` job 会在缺失时用 `keytool` 生成 |
| 删除资源后体积没变小 | 增量缓存会保留旧资产；体积测量前必须 `./gradlew clean`，见发布 skill |
| R8 / 资源收缩后定向拦截或图片加载异常 | release 默认开启 `isMinifyEnabled` + `isShrinkResources`；先回归这两条路径，再决定调整混淆配置（见 [AGENTS.md](../AGENTS.md) 坑 10） |
| CI `android-actions/setup-android@v2` 报 `Failed to find package 'tools'` | 必须使用 v4，v2 请求的 `tools` 包已被 Google 移除 |
| `gradlew: Permission denied` | 在 Linux/macOS/Git Bash 跑 `chmod +x ./gradlew`；注意仓库级 jj EOL 配置须保持 `working-copy.eol-conversion = "input-output"`，否则 `gradlew` 可能被写成 CRLF |

## 7. 相关文档

- [QUICK_BUILD_REFERENCE.md](QUICK_BUILD_REFERENCE.md) — 命令与产物速查
- [BUILD_FLAVORS_GUIDE.md](BUILD_FLAVORS_GUIDE.md) — 双 flavor 机制
- [CHECKLIST.md](CHECKLIST.md) — 可执行检查清单
- [../.agents/skills/miniread-release/SKILL.md](../.agents/skills/miniread-release/SKILL.md) — 唯一发布 runbook
