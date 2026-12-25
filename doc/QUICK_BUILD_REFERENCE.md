# MiniRead 构建命令速查

> **L1 命令矩阵**：只列命令、变体与产物路径。完整构建/签名/CI/排障见 [BUILD_GUIDE.md](BUILD_GUIDE.md)，双 flavor 机制见 [BUILD_FLAVORS_GUIDE.md](BUILD_FLAVORS_GUIDE.md)，发版见 [../.agents/skills/miniread-release/SKILL.md](../.agents/skills/miniread-release/SKILL.md)。Windows 用 `gradlew.bat`，下列为 Unix / Git Bash 写法。

## 构建

```bash
./gradlew assemble                    # 四个变体全部构建
./gradlew assembleDebug               # 所有 Debug
./gradlew assembleRelease             # 所有 Release（本地无 keystore 时回退 debug 签名）
./gradlew assembleStandardDebug
./gradlew assembleEinkDebug
./gradlew assembleStandardRelease
./gradlew assembleEinkRelease
./gradlew clean assemble              # 清理后全量构建（测体积前必须 clean）
./gradlew tasks                       # 查看可用任务
```

## 安装与卸载

```bash
./gradlew installStandardDebug
./gradlew installEinkDebug
./gradlew installStandardDebug installEinkDebug
./gradlew uninstallStandardDebug uninstallEinkDebug
```

## 测试与检查

```bash
./gradlew testStandardDebugUnitTest   # 纯 JVM 单测（当前例数见 AGENTS.md §0.2／§3）
./gradlew testEinkDebugUnitTest       # 纯 JVM 单测（当前例数见 AGENTS.md §0.2／§3）
./gradlew lintStandardDebug
./gradlew lintEinkDebug
./gradlew connectedStandardDebugAndroidTest  # UI 冒烟（例数见 AGENTS.md §0.2／§3），需设备/AVD 与 ~/.android/debug.keystore
```

## 变体与产物

| Build Variant | applicationId | APK 路径 |
| --- | --- | --- |
| `standardDebug` | `com.i.miniread` | `app/build/outputs/apk/standard/debug/app-standard-debug.apk` |
| `standardRelease` | `com.i.miniread` | `app/build/outputs/apk/standard/release/app-standard-release.apk` |
| `einkDebug` | `com.i.miniread.eink` | `app/build/outputs/apk/eink/debug/app-eink-debug.apk` |
| `einkRelease` | `com.i.miniread.eink` | `app/build/outputs/apk/eink/release/app-eink-release.apk` |

CI 发布包重命名模板：`MiniRead-standard-<tag>.apk` / `MiniRead-eink-<tag>.apk`。

## CI 触发速查

| 触发 | 工作流 | 结果 |
| --- | --- | --- |
| push / PR 到 `main`、`develop`；手动 dispatch | `build.yml` | 双 flavor 单测 + lint + 两个 Debug artifact；PR 另跑两个 Release 验证 R8 |
| 手动 dispatch | `build.yml` 的 `ui-smoke` | API 34 AVD 跑 `connectedStandardDebugAndroidTest` |
| push `v*` tag | `release.yml` | 解码 keystore → 双 flavor 单测 → 双 Release → zipalign/apksigner/SHA-256 校验 → GitHub Release 两 APK |

🚫 `git push origin main`、打 tag、推 tag 等公开操作每次需用户明确授权；发布命令序列见发布 skill。

## Android Studio

`View → Tool Windows → Build Variants` 选择变体 → Run；Gradle 面板可双击上述 `assemble*` / `test*` 任务。
