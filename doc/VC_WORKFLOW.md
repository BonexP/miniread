# 版本控制工作流：命令、回退与实测（AGENTS.md §10 展开）

> 本文是 [AGENTS.md](../AGENTS.md) §10 的展开，不是第二份权威指令；冲突时**一律以 AGENTS.md 为准**。
> AGENTS §10.1 的五条硬性纪律必须留在唯一权威文件内；本文提供**详细命令、回退步骤、诊断与实测数据**。
> 本文属 **L2 参考**。核对快照：**2026-12-23**（`jj --version` = `0.46.0-7d382314f9420b4b8d932245b49c99492c812b9f`；仓库级配置含 `working-copy.eol-conversion = "input-output"`）。命令与路径以当前环境为准，执行前先核。
> 🚫 **推送远程（含 `git push origin main`）、打／移动／删除 tag、创建 Release 每次均需用户明确授权**；回退 jj 等不可逆操作同样需要授权。

---

## 1. 背景

本仓库自 **2026-10-16** 起以 **colocated 模式**同时使用 git 与 **jj（Jujutsu 0.46.0）**：`.jj/` 与 `.git/` 同级共存，两类命令都可用。引入前已按「换行符／性能／发布链路／回退」四道闸门实测，结论为适合本项目（原始数据见本机私有 `.workbuddy/reports/jj-pilot-report-2026-10-16.html`，不随仓库分发）。

**为什么本仓库能用**：jj 官方不支持的 submodule / Git LFS / git hooks / `.gitattributes` / partial clone / `git worktree`，本仓库一个都没用到。⚠️ 将来若引入其中任意一项，需重新评估 jj 的适用性。`.jj/` 是 colocated 工作目录：不要删除、不要写进 `.gitignore`；仓库级配置不在 `.jj/` 内（见 §5）。

---

## 2. 常用命令

| 目的 | 命令 |
| --- | --- |
| 状态／日志／diff | `jj st` / `jj log` / `jj diff` |
| 日常提交（无暂存区，改完即自动快照） | `jj commit -m "..."`（等价于 describe + new） |
| 开新工作（≈ 建分支） | `jj new main -m "意图"` |
| 撤销上一步／跳到任意历史操作 | `jj undo` / `jj op log` / `jj op restore <op-id>` |
| 把新提交纳入 `main`（发版／推送前，见 §7–§8） | `jj bookmark set main -r <新提交>`；**之后**才 `git switch main` |
| 发版打 tag（git 独占，附注 tag；需授权） | `git tag -a vX.Y.Z -m "MiniRead X.Y.Z — 要点1、要点2"` → `git push origin vX.Y.Z` |
| 移动 tag 让 CI 重跑（git；需授权） | `git tag -f -a vX.Y.Z -m "..."` → `git push origin --delete vX.Y.Z` → `git push origin vX.Y.Z` |
| 验证 tag 类型 | `git cat-file -t vX.Y.Z`（必须输出 `tag`，不是 `commit`） |
| 让 jj 看见新 tag | `jj git fetch`（`tracked` 仍可能为 `false`，正常） |
| 同步远端（≈ git pull） | `jj git fetch` → `jj rebase -d main` |
| 自查仓库级 eol 配置 | `jj config path --repo` / `jj config list --repo` |

- 发布完整顺序（唯一）：见 §8 与 [.agents/skills/miniread-release/SKILL.md](../.agents/skills/miniread-release/SKILL.md)。**tag 建／移／删／推一律用 git 附注 tag**，不要用 `jj tag set`（只能产轻量 tag，会把附注降级；用于非发布场景时默认拒绝移动已有 tag，必须显式 `--allow-move` 也仍不用于发布 tag）。避免 `jj git push --all`（会把 `tracked=false` 的历史 tag 纳入候选）。
- **推送、tag 变更、Release 每次均需用户明确授权**（AGENTS §0.2／§9／§10.1 第 5 条）。

---

## 3. 回退 jj（完全退回纯 git）

```bash
rm -rf .jj
git for-each-ref --format='%(refname)' refs/jj | while read -r r; do git update-ref -d "$r"; done
git switch main
```

三行缺一不可：第二行清除残留 `refs/jj/*` 引用（2026-10-16~18 实测 **82 个**：49 个 `keep` + 33 个 `remote-tags`，数量随使用变化）；第三行修掉 detached HEAD。执行后 **git 侧**的 refs／index／`git status`／git 本地配置／文件哈希与引入前基线完全一致（当时实测）。

⚠️ **「完全一致」仅限 git 侧**：`%APPDATA%\jj\repos\<config-id>\`（本仓库为 `56a476adacc04af8cabf`，即 `.jj/repo/config-id` 的内容）不会随 `.jj` 删除而消失，其中的 `config.toml` 仍留在磁盘，只是不再被任何仓库读取。确认不再使用 jj 后可定向清理：

```bash
ls "$APPDATA/jj/repos/"                          # 先确认目录（Git Bash 下 $APPDATA 可用）
rm -rf "$APPDATA/jj/repos/56a476adacc04af8cabf"  # 只删本仓库这一份；其余按需
```

清理陈旧分支的安全做法（**先校验已合并，再删**；删除远程分支或本地分支前同样需用户确认）：

```bash
git fetch --all --prune
git rev-list --count origin/main..<branch>   # 必须为 0 才可删
git branch -d <branch>                       # 用 -d 而非 -D
```

> ⚠️ 以上回退命令会删除 `.jj/` 与本机 jj 配置目录，属于不可逆操作。执行前须按 AGENTS §7 确认 `.jj/` 的纪律，并取得用户明确授权。

---

## 4. 其它已核实的坑

1. **本地 tag 与远端不一致**时，`git fetch --tags` 会报 `would clobber existing tag` 并跳过该 tag。确认以远端为准后 `git tag -f <tag> <远端 commit>` 对齐即可（本地旧对象不会丢失）。
2. **colocated 下不要用 git 做提交／改写历史／切工作副本**（会造成 divergent change）。提交一律走 jj；git 只用于只读查看、按本文件的发布顺序重新挂 HEAD、以及 tag／分支清理。
3. **性能预期**：jj 每条命令都会走一次工作区快照，`jj st` 实测约 **991ms** vs `git status` 约 748ms（当时工作区含 625MB / 7240 个已忽略构建文件）。属预期行为，不是故障。

---

## 5. eol-conversion 完整诊断（AGENTS §10.1 第 1 条的展开）

本机 `core.autocrlf=true`（磁盘 CRLF／仓库 LF），而仓库级 `working-copy.eol-conversion` **默认 `none`**：缺失时 `jj st` 会把 **115 个文件**全部判为已修改（实测 21628 增 / 21628 删，纯行尾差异），且 `gradlew` 有被写成 CRLF 的风险（会破坏 Linux CI）。

配置**不在 `.jj/` 内**：jj 0.38 起仓库级配置因安全原因移出仓库，实际存于 `%APPDATA%\jj\repos\<config-id>\config.toml`，`<config-id>` 即 `.jj/repo/config-id` 的内容（本仓库当前为 `56a476adacc04af8cabf`）。自查两条：

```bash
jj config path --repo          # 应打印上述路径
jj config list --repo          # 应含 working-copy.eol-conversion = "input-output"
```

改配置用 `jj config edit --repo`，**不要**去 `.jj/repo/` 下找 `config.toml`（那里没有）。

**重建 `.jj` 会生成新的 config-id，旧配置目录随即成为孤儿、新仓库读不到它——配置必然丢失**；换机器同理。因此必须重设并强制重读一次：

```bash
jj config set --repo working-copy.eol-conversion input-output
jj restore        # 仅需一次，强制 jj 重读工作副本
```

修复后磁盘字节**零改动**（115 个 CRLF 文件与 `gradlew` 哈希均保持不变）。**不要**试图用 `git add --renormalize` 或新增 `.gitattributes` 绕过（jj 不读 `.gitattributes`）。

---

## 6. tag 的既有常态（AGENTS §10.1 第 2/4 条的展开）

- 实测（2026-10-18）`jj tag list -T 'name ++ " " ++ tracked'` 显示 `v1.0.0`~`v1.0.3` 全部 `tracked=false`——jj 从未跟踪这些远端附注 tag，这是既有常态；当前状态以命令输出为准，无需为 `tracked=false` 做处理。2026-12-23 用 `git for-each-ref --format='%(refname:short) %(objecttype)' refs/tags` 核对：`v1.0.0` 起至当前 `v1.4.1` 全部为附注 tag（objecttype=`tag`），更早 `v0.*` 为轻量 tag。
- 建／移／删／推 tag 一律用 git；jj 侧只需推送后 `jj git fetch` 让 tag 可见（`tracked` 仍可能为 `false`）。
- 若坚持用 jj 推 tag，未先 fetch 会失败：`Warning: ... refs/tags/vX (reason: stale info)` → `Error: Failed to push some bookmarks`；`--force` **不是** jj push 的合法参数。
- 不对称提示：**bookmark 重写后会自动 force-push，tag 不会**。
- `git tag -a` / `-d` / `-f` / `push` 是唯一发布路径；**禁止**用 `jj tag set` 动发布 tag——只能产轻量 tag，会把附注降级为普通 commit 引用；也**避免** `jj git push --all`（会把 `tracked=false` 的历史 tag 一并纳入候选）。发布链路本身不依赖附注 tag（`release.yml` 只用 `github.ref_name`），附注仅用于把发布说明写进 GitHub Release 注记。

---

## 7. jj 改写 `@` 与 git HEAD（通用规则与唯一例外）

`jj commit` / `jj edit` 等改写 `@` 时会把 git 的 HEAD 置于 detached 状态 → 此时既有的 `git fetch && git merge --ff-only origin/main` 会**静默失效**（只移动游离 HEAD，`refs/heads/main` 不前进）。

**通用规则：凡要执行写操作的 git 命令，先 `git switch main`**（`git log/diff/show/status` 等只读命令不受影响）。实测（2026-10-17）：`git switch main` 之后不会被再次 detach——在 `main` 已指向目标提交的前提下连跑 `jj st` 与 `jj log`，HEAD 仍稳定在 `refs/heads/main`。正确的说法是「**每次 jj 改写 `@` 之后，在 main 已指向目标提交的前提下重新挂回一次**」。

⚠️ **唯一例外（发布／纳入 main 时）**：`jj commit` 刚产生的新提交还没有被 `main` 指向（`main → 旧提交`，新提交悬在其上）。此时**不得先 `git switch main`**——它会把 jj 工作副本 `@` 重置回 `main` 指向的旧提交，让新提交看起来「消失」（提交仍在 jj 历史里，只是 `@` 不在那儿）。必须先用 jj 把 `main` 前移，再 `git switch main`：

```bash
# 1) 确认并提交（工作区改动都在同一个 @ 中自动快照）
jj st
jj commit -m "release: vX.Y.Z"

# 2) 找到刚产生的新提交（新的空 @ 的父提交）；记下它的 change-id 或 commit-id
jj log

# 3) 先移动 main bookmark 到新提交（不要在这一步之前 git switch）
jj bookmark set main -r <新提交的 change-id 或 commit-id>

# 4) 确认 main 已指向新提交后，才重新挂回 git HEAD
git switch main
git log --oneline -1 main      # 必须看到版本号提交
git status --short             # 应为空（或只剩预期的未跟踪文件）
```

5）后续 `git push origin main`、`git tag -a vX.Y.Z -m "..."`、`git cat-file -t vX.Y.Z`、`git push origin vX.Y.Z` 均按 §8 执行，且**每一步推送／tag 前都需用户明确授权**。

**若已经误操作先 `git switch main`**：不要重做提交。用 `jj log -r 'all()'` 找回新提交的 change-id／commit-id，执行 `jj bookmark set main -r <id>` 让 `main` 指向它（此时 `@` 可能仍在旧位置，需要时再 `git switch main` 或按 runbook 校正）；提交不会丢失。

---

## 8. 发布时的 git / jj 顺序（与 AGENTS §9、发布 runbook 一致）

本节与 `.agents/skills/miniread-release/SKILL.md` 及 AGENTS §9 采用**同一顺序**，不得另立第二套：

1. **准备与验证**：按 runbook 改版本真源与文档镜像、更新 CHANGELOG／重写 RELEASE_NOTES；跑 `.agents/skills/miniread-release/scripts/check-release.sh` 或 `.agents/skills/miniread-release/scripts/check-release.ps1`；`clean` 后双 flavor release 构建 + 双 flavor 单测；确认版本号进入 APK。**此后任何推送／tag 前先取得用户明确授权。**
2. **提交（jj）**：`jj st` 确认只有预期文件 → `jj commit -m "release: vX.Y.Z"`。
3. **前移 main（jj）**：`jj bookmark set main -r <新提交>`。**不要先 `git switch main`**（§7）。
4. **挂回并核对（git）**：`git switch main` → `git log --oneline -1 main` 应为版本提交 → `git status --short` 干净。
5. **推送 main（git，需授权）**：`git push origin main`。
6. **打附注 tag（git，需授权）**：`git tag -a vX.Y.Z -m "MiniRead vX.Y.Z\n\n<要点>"` → `git cat-file -t vX.Y.Z` 必须输出 `tag`。
7. **推送 tag（git，需授权）**：`git push origin vX.Y.Z` 触发 `.github/workflows/release.yml`。之后可 `jj git fetch` 让 jj 看见 tag（`tracked=false` 正常）。
8. **验证发布**：CI 通过 `Verify release signing`（zipalign／apksigner／拒绝 Android Debug／证书 SHA-256 与 keystore 一致）并发布两个 `MiniRead-<flavor>-<tag>.apk`；用 GitHub Release 页面或 `gh release view vX.Y.Z` 确认。

> 回退提示：tag 已推送到远端后发现必须重打时，移动远端 tag（`git push origin --delete` 再推）同样需要用户明确授权并谨慎评估；不要用 `jj tag set`、不要对 jj push 加 `--force` 来绕过。
