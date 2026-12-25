# 开发、测试与发布检查清单

> **L1 可执行检查清单**：只列动作与验证入口，不重复硬约束全文。规则真源是 [../AGENTS.md](../AGENTS.md)，构建命令见 [QUICK_BUILD_REFERENCE.md](QUICK_BUILD_REFERENCE.md)，发布 runbook 见 [../.agents/skills/miniread-release/SKILL.md](../.agents/skills/miniread-release/SKILL.md)。

## 提交前（每次改动）

- [ ] 用户可见文案（含 `contentDescription` / Snackbar / Toast / 对话框）走 `res/values`（英）+ `res/values-zh`（中），两文件 key 逐字一致；Kotlin 无硬编码中英文字面量。
- [ ] 若涉及 flavor 差异：共享代码在 `app/src/main/`，差异用 `BuildConfig.IS_EINK` 条件参数；E-Ink 只换样式、不重排；无 `BuildConfig.FLAVOR_TYPE` 字符串分支。
- [ ] 若涉及阅读页/排版/主题/阅读位置/拦截/存储红线：逐条对照 [../AGENTS.md](../AGENTS.md) §0.2 与 §8，不引入已删除的 `EInkConfig` / `EInkUtils` / `magick.css` / `assets/fonts/`。
- [ ] 纯逻辑放 `util/` 并配纯 JVM 单测（`app/src/test/`，禁 `android.*` / Robolectric）；新增/修改测试后同步测试计数口径。
- [ ] `./gradlew assembleStandardDebug assembleEinkDebug` 通过。
- [ ] `./gradlew testStandardDebugUnitTest testEinkDebugUnitTest` 全绿（当前例数见 [../AGENTS.md](../AGENTS.md) §0.2／§3）。
- [ ] 如改动涉及 R8 影响面（网络模型、定向拦截、图片加载），跑 `./gradlew assembleStandardRelease assembleEinkRelease` 并回归上述路径（本地无 keystore 时回退 debug 签名，仅作构建校验）。

## 真机 / AVD 回归（按需）

- [ ] 两个变体核心流程：登录、订阅/分类/今日列表、文章阅读与主题切换、排版六项调节、隐藏设置与帮助页。
- [ ] 阅读位置：旋转/分屏后不重载、不丢进度；排版调节后不打断阅读位置。
- [ ] 定向拦截开启时回归图片与 CSS 等子资源加载。
- [ ] UI 冒烟：`./gradlew connectedStandardDebugAndroidTest`（5 例，需 AVD/设备与 `~/.android/debug.keystore`）。

## 发布前（发版时）

- [ ] 版本号只改 `app/build.gradle.kts` 的 `appVersionName` / `appVersionCode`；无 flavor / release `versionNameSuffix`。
- [ ] 同步文档版本镜像与内容口径：按 [../.agents/skills/miniread-release/SKILL.md](../.agents/skills/miniread-release/SKILL.md) §2 / §2.5 执行；`CHANGELOG.md` 写入新版段并清空 `[Unreleased]`，`RELEASE_NOTES.md` 整份重写。
- [ ] 跑只读检查器，任一项 FAIL 不继续：

```bash
# 在仓库根目录执行（脚本自身会定位仓库根）
bash .agents/skills/miniread-release/scripts/check-release.sh
# 或 Windows PowerShell：
powershell -NoProfile -ExecutionPolicy Bypass -File .agents/skills/miniread-release/scripts/check-release.ps1
```

- [ ] `./gradlew clean assembleStandardRelease assembleEinkRelease testStandardDebugUnitTest testEinkDebugUnitTest` 通过；`aapt2 dump badging` 确认版号进包；记录 clean 后 APK 大小。
- [ ] 按发布 skill 的唯一序列完成提交、前移 `main`、推送、附注 tag 与 CI 验证；`Verify release signing` 通过，`gh release view` 确认两个 APK 均在。
- [ ] 🚫 推送远程 / 打 tag / 建 Release 每次先取得用户明确授权。
