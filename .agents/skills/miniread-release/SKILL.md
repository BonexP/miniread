---
name: miniread-release
description: MiniRead 仓库（Jetpack Compose + Miniflux，双 flavor，jj+git colocated）的版本发布流程。用于打 tag、发 GitHub Release、升版本号、写 CHANGELOG/RELEASE_NOTES、同步文档版本口径。触发词：发布新版本 / 发版 / 打 tag / release / 升版本号 / 改 appVersionName / 发 GitHub Release / bump version / 这条 issue 该发什么版本。即使没明确说"发布"，只要涉及"改版本号"、"打版本标签"、"准备 release notes"、"这次改动该给 1.x 多少"，都要用本技能——本项目有 1 个版本真源 + 5 个文档镜像、jj 与 git 双 VCS 的指针陷阱、必须 clean 才能测准的包体积、以及 PowerShell 改中文文档会毁文件的编码坑，凭通用 git 经验做会出错。
---

# MiniRead 发布流程

本仓库的发布不是标准 `git commit && git tag && git push`。三个结构性差异让它容易出错：

1. **jj 与 git colocated**——两套 HEAD，混用时提交会"消失"（实际在 jj 历史里）
2. **版本号 1 个真源 + 5 个文档镜像**——漏一处就是文档与代码背离（本仓库历史上已发生过多次）
3. **APK 体积必须 `clean` 后测**——增量缓存会让删除的资产仍留在包里，读数直接差一半

下面按真实执行顺序。

---

## 0. 动手前：确认状态

```bash
git log --oneline -1 main          # main 在哪
git tag --list | tail -3           # 上一个 tag
git status --short                 # 工作区必须干净
grep -n 'appVersion' app/build.gradle.kts
```

如果工作区有未提交改动，先提交（`jj commit`）或明确丢弃。**不要在脏工作区上升版本号**——版本号改动会和无关改动混在一起。

---

## 1. 定版本号

版本号唯一来源是 `app/build.gradle.kts` 顶部两行：

```kotlin
val appVersionName by extra("1.4.1")
val appVersionCode by extra(141)
```

**这是 SemVer，但 `versionCode` 只有 3 位（140 → 141），不要写 1410。** 现有约定：minor 升一位进百位（130 → 140），patch 升个位（140 → 141）。

判定规则：

| 改动性质 | 版本 | 例子 |
|---|---|---|
| 删了公开 API / 整个目录 / 资产 | **minor** | v1.4.0 删了 `DataStoreManager` 两个 Flow + `assets/fonts/` |
| 新增功能 | **minor** | v1.3.0 阅读排版面板 |
| 纯 bug 修复 / 文档纠错 / 死代码清理 | **patch** | v1.3.1 调 padding |
| 仅文档 / 注释，无行为变化 | 通常 patch，也可攒着 | — |

拿不准时看 `git log --oneline <last-tag>..HEAD`，找有没有 `!` 或 `BREAKING`。

---

## 2. 改版本号（1 个真源 + 5 个文档镜像；其余 L1 只写指针）

`app/build.gradle.kts` 改完后，同步以下四份文档的五个镜像位置（`AGENTS.md` 出现两次）；`scripts/check-release.sh` / `.ps1` 会按精确字面量核对。**其它 L1 文档不得硬编码当前版本号或当前测试例数，只写指向 `AGENTS.md` §0.2／§1／§3 的指针**；`CHANGELOG.md`、`RELEASE_NOTES.md` 与带快照日期的 L2／L3 文档不纳入同步，历史数值不回写。

| 文件 | 要找的字面量 |
|---|---|
| `README.md` | `当前版本：vX.Y.Z（versionCode NNN）` |
| `AGENTS.md` | `（当前 **X.Y.Z / NNN**）` —— **出现两次**（§0.2 速查表 + §1 版本号章节） |
| `doc/README.md` | `当前版本：**vX.Y.Z**（versionCode NNN）` |
| `doc/BUILD_FLAVORS_GUIDE.md` | `（当前 **X.Y.Z / NNN**）` |

另外若测试例数变了，`AGENTS.md` 还有两处（§0.2 测试行 + §3 source set 表的 `**NNN 个用例**`）；当前实际值以 `app/build.gradle.kts` 与 `app/src/test/` 为准，本文不重复数字。禁止给 flavor 或 release buildType 加 `versionNameSuffix`（仅 debug 允许 `-debug`）。

### ⚠️ 改文档的姿势很重要

**不要**用 `Get-Content -Raw | -replace | Set-Content` 改这些文件。

本仓库所有中文文档是 **UTF-8 无 BOM**，而 Windows PowerShell 5.1 默认按 ANSI 读取。`Get-Content -Raw` 读进来就已经是乱码，写回去会把整份文件毁掉——本次发布就把 README.md 的 81 行全变成了乱码，靠 `git checkout -- README.md` 才恢复。

正确做法，二选一：

- **用 `edit` 工具**（精确字符串替换，最安全，首选）
- **用 .NET 显式指定编码**：

```powershell
$c = [System.IO.File]::ReadAllText($f, [System.Text.Encoding]::UTF8)
$c = $c.Replace('旧','新')
[System.IO.File]::WriteAllText($f, $c, (New-Object System.Text.UTF8Encoding($false)))
```

改完**立刻** `git diff --stat` 确认只动了预期的行数。行数异常（比如 README 显示 81 行改动）说明编码已经坏了，马上 `git checkout -- <file>` 重来。

---

## 2.5 文档内容同步（比改版本号更重要）

**只改版本号是发布的一半，甚至是次要的一半。** 本仓库最大的历史问题不是版本号过期，而是**文档描述与代码实际不符**——第一轮审计就从 22 条里找出 10 条这类问题，其中一条（E-Ink 底栏被写成 80dp）与 AGENTS.md 自己的红线**方向相反**。

发布前必须按「本次改了什么代码」逐项过一遍下表。这不是可选项：文档分层规则里 L1「与当前代码同步维护，改代码必须同步」是硬约束。

### 按改动类型查表

| 你改了什么 | 必须同步的文档 | 具体位置 |
|---|---|---|
| **删了文件 / 目录 / 公开 API** | `TECH_DEBT.md` **§5 已删除／已了结区** | 登记删除日期、issue 号、删除依据与恢复步骤（否则下一个人会问“为什么删的”、误把旧代码加回来） |
| 同上 | `AGENTS.md` **§0.2 / §3 / §4 / §5 / §7** | 只删现行描述中的已删项；§7 禁区表只保留**现行禁区**，不给已删项加删除线；§3 source set 的「N 个 .kt」要改 |
| 同上 | `TECH_DEBT.md` §3.1 禁区逐项 | 已了结项从现行禁区表移出，正文移至 §5 删除区 |
| **删了资产 / 改了打包配置** | `AGENTS.md` **§8 坑 20**、`TECH_DEBT.md` §5 删除区 | 记录机制、实测体积、撤销步骤与守卫测试同步要求 |
| **新增 / 改了坑（bug 回归）** | `AGENTS.md` **§8 已知坑** + `doc/KNOWN_PITFALLS.md` | §8 写**编号索引与当前结论**，§0.2 写硬数值，KNOWN_PITFALLS 写「为什么」、回归点、实测数据 |
| **改了硬约束 / 红线** | `AGENTS.md` **§0.2 单一红线清单** | §0.2 是唯一红线清单（集中在文件前段防注入截断）；正文只写机制索引与论证入口，**不双写红线**；同步 KNOWN_PITFALLS / TECH_DEBT 对应条目 |
| **改了架构 / 数据流** | `README.md` 的功能与双变体段、`doc/TECHNICAL_SUMMARY.md` | README 是用户第一眼看到的，写错的代价最高 |
| **改了构建命令 / 变体 / CI** | `doc/QUICK_BUILD_REFERENCE.md`、`doc/BUILD_GUIDE.md`、`doc/BUILD_FLAVORS_GUIDE.md` | — |
| **改了测试数量 / 测试策略** | `AGENTS.md` §0.2 + §3（两处） | 脚本会自动查这一项 |
| **修了 issue** | `CHANGELOG.md` + 该 issue 的关闭评论 | 评论里写**改动 + 验证证据**，不只是“已修复” |

### 三个容易漏的文档动作

1. **已删除项统一进 `TECH_DEBT.md` §5 删除区**：写明删除日期、issue 号、依据与恢复步骤（含守卫测试同步要求），而不在 AGENTS §7 禁区表加删除线。这样现行禁区表保持干净，历史删除依据也不丢。
2. **AGENTS.md §0.2 单一红线清单 + 文档地图同步**：红线只维护 §0.2 一处，正文不双写；同时核对 AGENTS「配套文档分工」与 `doc/README.md` 完全一致（层级、角色、状态与维护规则）。
3. **`RELEASE_NOTES.md` 是整份重写，不是追加**：它描述“当前这版”，不是“历史累积”。上一版的内容属于 `CHANGELOG`。

### 怎么确认自己没漏

发布前跑这条，看这轮动了哪些文档：

```bash
git diff --stat "$(git describe --tags --abbrev=0)"..HEAD -- '*.md'
```

然后对照上表自问：**每个改动的代码文件，都有对应的文档更新吗？** 如果某轮只改了 `*.kt` 而一个 `.md` 都没动，要么改动真的无文档影响（极少），要么你漏了。

### 反向检查：从代码找文档（最有效的一招）

正向检查（“我改了 A，该更新哪些文档”）依赖你记得全。反向检查（“A 已经不存在了，文档还在提它吗”）不依赖记忆，**它能抓到正向检查一定漏掉的东西**。

```bash
# 上一版之后被删掉的源文件
git diff --name-only --diff-filter=D "$(git describe --tags --abbrev=0)"..HEAD -- 'app/src/**/*.kt' \
  | sed 's|.*/||; s|\.kt$||' | sort -u \
  | while read base; do
      # 这些名字在文档里还出现吗
      grep -rln --include='*.md' -F "$base" . \
        | grep -v '/doc/archive/' | grep -v 'CHANGELOG.md' | grep -v 'RELEASE_NOTES.md' \
        | grep -v 'MIGRATION_GUIDE.md' | grep -v 'DETAILED_MIGRATION.md' \
        | grep -v 'BRANCH_COMPARISON.md' | grep -v 'WORK_LOG.md' | grep -v 'API Reference.md'
    done
```

`check-release.sh` / `.ps1` 已内置这一项。

### ⚠️ L2 文档是重灾区，不要只扫 L1

第一轮审计只扫了 `AGENTS.md` 和部分 L2，结果漏掉 **70 处**——发布时才发现这些 L2 文档还在教人 `import com.i.miniread.eink.EInkConfig`（一个已删除的类，照抄直接编译失败）。下表是当时的历史残留分布（相关文档已在 2026-12-23 文档重构中重写，发布时仍须按当前文件逐项复核）：

| 文档 | 残留处数 |
|---|---|
| `doc/DEVICE_COMPATIBILITY.md` | 24 |
| `QUICK_START.md` | 12 |
| `doc/QUICK_REFERENCE.md` | 10 |
| `doc/BUILD_FLAVORS_GUIDE.md` | 9 |
| `doc/TECHNICAL_SUMMARY.md` | 9 |
| `doc/CHECKLIST.md` | 6 |

**判断哪些该改**：

- **L1 + L2 当前状态类** → 必须改。特别是含 `import` / 代码示例 / 目录树的，照抄会出错
- **L3 历史存档**（`doc/archive/`、`MIGRATION_GUIDE.md`、`DETAILED_MIGRATION.md`、`BRANCH_COMPARISON.md`、`WORK_LOG.md`）→ **历史正文与旧配置事实不改**；仅允许补/统一只读横幅、修断链、登记入口（改正文才是伪造历史）
- **L2 里明确标注为「历史 / 已完成」的段落** → 不改，但确认段落内已说明

拿不准时看该文档顶部有没有状态横幅（L2 要求标快照日期与状态）。没有横幅又描述“现在是 X”的，就是要改的。

### 检查器为什么只报 WARN 不报 FAIL

“文档提了已删除的名字”不一定错——`TECH_DEBT.md` §5 删除区与 AGENTS.md §7 现行禁区表分工后，当前文档仍可能提及已删除名字（如说明「已删除、勿重建」或登记恢复步骤）。所以这一项是 WARN，交给人判断是「正确标注的删除」还是「忘记改的残留」。

判据：那句话是在**描述它现在存在**（错），还是在**说明它已被删除**（对）。

---

## 3. 写 CHANGELOG

格式是 Keep a Changelog。结构：

```markdown
## [Unreleased]

## [X.Y.Z] - YYYY-MM-DD

### Changed
- ...

### Fixed
- ...

### Removed
- ...
```

**两个易漏点：**

1. **清空 `[Unreleased]`** —— 上一轮攒的条目要并入新版本段，`[Unreleased]` 本身留成空标题（否则下次读会以为还没发）
2. **补链接定义**（文件末尾）：

```markdown
[Unreleased]: https://github.com/BonexP/miniread/compare/vX.Y.Z...HEAD
[X.Y.Z]: https://github.com/BonexP/miniread/releases/tag/vX.Y.Z
```

写条目时**基于 `git log <last-tag>..HEAD`**，不要凭记忆。历史上 CHANGELOG 出现过编造的数字（把 debug 包体积记成 29.93MB，实际 19.30MB），就是因为凭记忆写。

有破坏性变更时，段末加一行显式警告，说明删了什么、为什么运行期无影响。

---

## 4. 重写 RELEASE_NOTES

面向用户，不是开发者。当前文件描述的是**上一版**状态，整份重写（不要往上追加）。

必含：版本号、tag、两个 APK 的下载表格（文件名含 tag）、本版重点（用用户能懂的话说清"解决了他什么问题"）、已知限制、质量状态、升级说明。

写"本版重点"时，讲**证据**而不是结论。例如不要写"修复了图片加载问题"，写"日志里 `enc=binary` 是修复生效的标志，修复前这里会显示 `enc=gzip`"——用户能自己验证。

---

## 5. 构建验证

```bash
./gradlew clean assembleStandardRelease assembleEinkRelease testStandardDebugUnitTest testEinkDebugUnitTest
```

（Windows 上若 `~/.gradle` 不可写，先 `$env:GRADLE_USER_HOME="$PWD\.gradle-local"` 并加 `--no-daemon --no-watch-fs`）

**`clean` 不能省。** 如果本次动过 `assets/`、`androidResources`、或删过资源，不 clean 测出来的 APK 体积是错的——增量缓存会让已删除的资产仍留在包里。本次发布就因为没 clean，把 debug 包错记成 29.93MB 并据此误判了文档里的正确值。

核对产物：

```bash
# 版本号真的进包了吗
aapt2 dump badging app/build/outputs/apk/standard/release/app-standard-release.apk | head -1
# → versionCode='141' versionName='1.4.1'

# 单测
# 读 app/build/test-results/**/*.xml，累加 testsuite.tests / failures / errors
```

---

## 6. 提交（jj）

```bash
jj st                    # 确认只有预期文件
jj commit -m "release: vX.Y.Z"
```

⚠️ **jj 的唯一工作副本 `@`**：所有改动都在同一个 `@` 里自动快照，没有暂存区。所以：
- 不要试图按文件拆分多次提交（做不到，除非 `jj split` 改历史）
- 多代理并行改文件是安全的，但**谁都不该在这一步跑 jj/git**

---

## 7. ⚠️ 把 main 指向新提交（最容易出错的一步）

`jj commit` **不会**移动 `main` bookmark。此时：

```
main → 旧提交
  └─ 新提交（悬空在 main 之上）
```

写法（**这是 `AGENTS.md`「凡 git 写操作先 `git switch main`」的唯一例外**：jj 刚改写 `@`、main 尚未前进时，必须先用 jj 把 main 前移）：

```bash
jj bookmark set main -r <新提交的 change-id 或 commit-id>
```

### 此时不要先 `git switch main`

`git switch main` 在 jj 改写 `@` 之后会把 jj 的工作副本**重置回 main 指向的旧提交**。本次发布就因此让 11 个提交看起来"消失了"（它们仍在 jj 历史里，只是 `@` 不在那儿了）。

若已经踩了：`jj log -r 'all()'` 找回 change-id，再 `jj bookmark set main -r <id>`。

---

## 8. 推送 main

```bash
git switch main          # 此时 main 已指向新提交，switch 是安全的
git log --oneline -1 main # 确认版本号提交在 HEAD
git push origin main     # 🚫 需用户明确授权
```

推送前**再核一次磁盘上的版本号**，不要凭记忆：

```bash
grep -n 'appVersion' app/build.gradle.kts
```

---

## 9. 打 tag（git 独占）

```bash
git tag -a vX.Y.Z -m "MiniRead vX.Y.Z   # 🚫 打 tag 需用户明确授权

<三到五行要点，会进 GitHub 注记>"
git cat-file -t vX.Y.Z    # 必须是 "tag"，不是 "commit"
```

必须是**附注 tag**（`-a`）；`v1.0.0` 起至当前 `v1.4.1` 均为附注 tag。轻量 tag 会被 `git cat-file -t` 显示为 `commit`。

**禁止用 `jj tag set`**——它只能产轻量 tag，会把附注降级。

---

## 10. 推送 tag，触发 CI

```bash
git push origin vX.Y.Z   # 🚫 需用户明确授权；推送即创建 GitHub Release
```

`.github/workflows/release.yml` **仅在 `v*` tag 上触发**，只读 `github.ref_name`（不依赖附注内容）。真实流程：

1. Checkout + JDK 17 + Gradle + `android-actions/setup-android@v4`（v2 会因 Google 移除 `tools` 包失败）。
2. 解码 `KEYSTORE_BASE64` 到 `$RUNNER_TEMP/my-release-key.jks`，写入 `KEYSTORE_FILE` 到 `$GITHUB_ENV`。
3. 双 flavor 单测：`testStandardDebugUnitTest testEinkDebugUnitTest`。
4. 分别构建 `assembleStandardRelease`、`assembleEinkRelease`（注入 `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD` / `KEYSTORE_FILE`）。
5. `Verify release signing`：对每个 APK 跑 `zipalign -c -p 4`、`apksigner verify --print-certs`，拒绝 Android Debug 证书，要求证书 SHA-256 与解码出的 keystore 一致；失败即中断，不发布。
6. 重命名为 `MiniRead-standard-${{ github.ref_name }}.apk` / `MiniRead-eink-${{ github.ref_name }}.apk`。
7. `softprops/action-gh-release@v2` 发布 GitHub Release 并上传两个 APK。

监控：

```bash
gh run list --repo BonexP/miniread --limit 3
gh run watch <run-id> --repo BonexP/miniread --exit-status
```

---

## 11. 验证产物

```bash
gh release view vX.Y.Z --repo BonexP/miniread --json tagName,url,assets
```

预期两个资产，各约 5.78MB（v1.4.1 实测：6,061,412 / 6,064,136 bytes）：

```
MiniRead-standard-vX.Y.Z.apk    5.78 MB
MiniRead-eink-vX.Y.Z.apk        5.78 MB
```

`release.yml` 的 `Verify release signing` 步骤会**在签名是 Android Debug 或证书 SHA-256 不匹配时直接 fail the build**。它通过 = 真实 release keystore 签名。本地构建回退 debug 签名是预期的（本地无 keystore），仅用于回归，但 CI 上发生就是故障。

---

## 发布前自检

跑 `scripts/check-release.sh`（Linux/macOS/Git Bash）或 `scripts/check-release.ps1`（Windows PowerShell）。两者逻辑等价，输出应当一致。它们只读，核对：

- 5 个文档镜像与 `app/build.gradle.kts` 的唯一真源一致（AGENTS.md 里有两处，必须都在）
- 无上一版「`X.Y.Z / NNN`」成对口径残留（**裸版本号不算残留**——文档里大量用它做历史叙述，如「与 `v1.0.0`~`v1.3.1` 一致」「v1.3.1 起改为 4/6dp」）
- `CHANGELOG.md` 有对应版本段、`[Unreleased]` 为空、链接定义存在
- `AGENTS.md` 的测试例数与 `app/src/test/` 实际 `@Test` 数一致（当前值以真源为准）
- 反向检查「上一个 release tag..HEAD 之间被删的 `.kt` 文件是否仍被当前文档当它存在」（WARN，人工判定「已标注删除」还是「残留」）
- 工作区干净

```bash
# Git Bash / Linux / macOS
bash .agents/skills/miniread-release/scripts/check-release.sh

# Windows PowerShell —— 注意必须 Bypass
powershell -NoProfile -ExecutionPolicy Bypass -File .agents/skills/miniread-release/scripts/check-release.ps1
```

### 脚本自身的两个 Windows 坑（已经踩过，写在这里省你一次）

1. **`.ps1` 必须存成 UTF-8 with BOM**。PowerShell 5.1 对无 BOM 的 `.ps1` 按 ANSI 解码，中文会变成乱码，且乱码里的引号会让**整个脚本解析失败**（报 `Missing closing '}'` 一堆，看不出真因）。改完脚本后确认前 3 字节是 `EF BB BF`：

   ```powershell
   $p = 'path\to\check-release.ps1'
   $c = [System.IO.File]::ReadAllText($p, [System.Text.Encoding]::UTF8)
   [System.IO.File]::WriteAllText($p, $c, (New-Object System.Text.UTF8Encoding($true)))
   ```

2. **执行策略会拦 `.ps1`**。本机 `LocalMachine = RemoteSigned`，未签名的本地脚本会被拒（报 `PSScriptException: UnauthorizedAccess`）。用 `powershell -ExecutionPolicy Bypass -File` 单次绕过，不要改全局策略。

任一项 FAIL 就别往下走。

---

## 硬性纪律（违反需用户明确授权）

| 项 | 说明 |
|---|---|
| **推送 / 打 tag / 建 Release** | 公开不可逆，每次都要用户明确说"可以推"。不要因为"上次也推了"就默认授权 |
| **版本号唯一来源** | 只在 `app/build.gradle.kts`。禁止 flavor 或 release 加 `versionNameSuffix`（仅 debug 允许 `-debug`） |
| **tag 归 git** | 禁止 `jj tag set`、避免 `jj git push --all`（会把历史 `tracked=false` 的 tag 纳入） |
| **正式发布签名** | 必须走 CI secrets + `Verify release signing`；本地回退 debug 签名的 release 包不得分发 |
| **`working-copy.eol-conversion = "input-output"`** | 仓库级配置，缺失时 `jj st` 会把 115 个文件全判为已修改 |
| **`clean` 再测体积** | 改过 assets 就必须 clean，否则读数不可信 |
| **不用 PowerShell 的 ANSI 路径改中文文档** | 见 §2 |

---

## 检查清单

发布时逐项过一遍：

- [ ] 工作区干净，`main` 位置已确认
- [ ] 版本号已定（minor / patch 有理由）
- [ ] `app/build.gradle.kts` 两行已改
- [ ] **文档内容同步**：按 §2.5 的表格逐项过，特别是删代码/删文件/改红线
- [ ] **反向检查**：`check-release` 的「已删除但文档仍当它存在」这项是 PASS 或已逐个确认
- [ ] **L2 文档也扫过**（QUICK_START / BUILD_FLAVORS_GUIDE / BUILD_GUIDE / QUICK_BUILD_REFERENCE / CHECKLIST / TECHNICAL_SUMMARY / UI_DIFFERENCES / DEVICE_COMPATIBILITY 等当前状态类文档）
- [ ] 代码示例里没有 `import` 已删除的类
- [ ] L3 历史存档仅补/统一只读横幅、修断链或登记入口，**历史正文与旧配置事实未改**
- [ ] README / AGENTS（×2）/ doc/README / BUILD_FLAVORS_GUIDE 五个文档镜像已同步
- [ ] `git diff --stat` 行数正常（不是成百上千）
- [ ] CHANGELOG 新版段已写、`[Unreleased]` 已清空、链接定义已补
- [ ] RELEASE_NOTES 已整份重写
- [ ] `clean` + 双 flavor release 构建通过
- [ ] 双 flavor 单测全绿
- [ ] `aapt2 dump badging` 确认版号进包
- [ ] `jj commit`
- [ ] **`jj bookmark set main -r <commit>`**（jj 改写 `@` 后、git 写操作前的唯一例外）
- [ ] `git switch main` → 确认 HEAD 指向新提交 → 授权后 `git push origin main`
- [ ] 授权后 `git tag -a` + `git cat-file -t` 确认是 `tag`
- [ ] 授权后 `git push origin vX.Y.Z`
- [ ] CI 绿灯，`Verify release signing` 通过（zipalign / apksigner / SHA-256）
- [ ] `gh release view` 确认两个 APK 都在
