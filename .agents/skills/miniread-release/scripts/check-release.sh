#!/usr/bin/env bash
# MiniRead 发布前一致性检查（只读，不改任何文件）
# 用法: bash scripts/check-release.sh [X.Y.Z]
set -uo pipefail

cd "$(dirname "$0")/../../../.." || exit 1

RED=$'\033[31m'; GRN=$'\033[32m'; YEL=$'\033[33m'; RST=$'\033[0m'
fail=0; warn=0
ok()   { printf '%s  PASS%s  %s\n' "$GRN" "$RST" "$1"; }
bad()  { printf '%s  FAIL%s  %s\n' "$RED" "$RST" "$1"; fail=$((fail+1)); }
note() { printf '%s  WARN%s  %s\n' "$YEL" "$RST" "$1"; warn=$((warn+1)); }

# ---------- 唯一的真值来源 ----------
GRADLE=app/build.gradle.kts
VER=$(sed -n 's/.*appVersionName by extra("\([^"]*\)").*/\1/p' "$GRADLE" | head -1)
CODE=$(sed -n 's/.*appVersionCode by extra(\([0-9]*\)).*/\1/p' "$GRADLE" | head -1)

if [ -z "$VER" ] || [ -z "$CODE" ]; then
  bad "无法从 $GRADLE 读出 appVersionName/appVersionCode"
  exit 1
fi
echo "版本号来源: $GRADLE → $VER / $CODE"

if [ -n "${1:-}" ] && [ "$1" != "$VER" ]; then
  bad "命令行给的 $1 与 $GRADLE 的 $VER 不一致"
fi

# ---------- 1. 五处版本号 ----------
check_has() {  # $1=file $2=needle $3=说明
  if [ ! -f "$1" ]; then bad "$1 不存在"; return; fi
  if grep -qF -- "$2" "$1"; then ok "$1 含 $3"; else bad "$1 缺 $3（找: $2）"; fi
}

check_has README.md              "v${VER}（versionCode ${CODE}）"           "v${VER}（versionCode ${CODE}）"
check_has AGENTS.md              "当前 **${VER} / ${CODE}**"                "当前 **${VER} / ${CODE}**"
check_has doc/README.md          "v${VER}**（versionCode ${CODE}）"          "v${VER}**（versionCode ${CODE}）"
check_has doc/BUILD_FLAVORS_GUIDE.md "当前 **${VER} / ${CODE}**"             "当前 **${VER} / ${CODE}**"

# AGENTS.md 的 §0.2 与 §1 各要出现一次（共 ≥2）
n=$(grep -cF -- "当前 **${VER} / ${CODE}**" AGENTS.md || true)
[ "$n" -ge 2 ] && ok "AGENTS.md 两处版本号都在（$n 处）" || bad "AGENTS.md 版本号只出现 $n 处，应为 2（§0.2 速查表 + §1）"

# ---------- 2. 旧版本号残留 ----------
# 只查「版本号 / versionCode」这种成对口径，不查裸版本号 —— 裸版本号在文档里大量用于历史
# 叙述（「与 v1.0.0~v1.3.1 一致」「v1.3.1 起改为 4/6dp」），那些是合法引用。
PREV_VER=$(git tag --list 'v*' --sort=-v:refname 2>/dev/null | sed -n '2p' | sed 's/^v//')
STALE=""
if [ -n "$PREV_VER" ]; then
  STALE=$(grep -rlF -- "${PREV_VER} /" \
      --include='*.md' \
      --exclude-dir=.git --exclude-dir=.jj --exclude-dir=.gradle --exclude-dir=.gradle-local \
      --exclude-dir=build --exclude-dir=.workbuddy --exclude-dir=.agent-teams --exclude-dir=.agents \
      --exclude-dir=doc \
      README.md AGENTS.md doc/BUILD_FLAVORS_GUIDE.md 2>/dev/null || true)
  if [ -z "$STALE" ]; then
    STALE=$(grep -rlF -- "v${PREV_VER}（" --include='*.md' \
        --exclude-dir=.git --exclude-dir=.jj --exclude-dir=.gradle --exclude-dir=.gradle-local \
        --exclude-dir=build --exclude-dir=.workbuddy --exclude-dir=.agent-teams --exclude-dir=.agents \
        README.md AGENTS.md doc/README.md 2>/dev/null || true)
  fi
fi
if [ -n "$STALE" ]; then
  bad "仍是上一版 ${PREV_VER} 的成对口径（X.Y.Z / NNN），未同步：$(echo "$STALE" | tr '\n' ' ')"
else
  ok "无上一版版本号口径残留（历史叙述中的裸版本号不计）"
fi

# ---------- 3. CHANGELOG ----------
if grep -qF "## [${VER}]" CHANGELOG.md; then ok "CHANGELOG.md 有 [${VER}] 段"; else bad "CHANGELOG.md 缺 [${VER}] 段"; fi

if grep -qF "[${VER}]: https://github.com/BonexP/miniread/releases/tag/v${VER}" CHANGELOG.md; then
  ok "CHANGELOG.md 链接定义已补"
else
  bad "CHANGELOG.md 缺 [${VER}] 链接定义"
fi

# [Unreleased] 段必须为空（只有标题）
awk '/^## \[Unreleased\]/{f=1;next} /^## \[/{if(f)exit} f{print}' CHANGELOG.md | grep -qv '^\s*$' \
  && warn "CHANGELOG.md 的 [Unreleased] 段非空，是否忘了并入新版本？" \
  || ok "CHANGELOG.md 的 [Unreleased] 为空"

# ---------- 4. 测试例数 ----------
REAL=$(grep -rho '@Test' app/src/test --include='*.kt' 2>/dev/null | wc -l | tr -d ' ')
if grep -qF "**${REAL} 个用例**" AGENTS.md; then
  ok "AGENTS.md 测试例数与实际一致（$REAL）"
else
  bad "AGENTS.md 的测试例数与实际不符（实际 $REAL；找 '**${REAL} 个用例**'）"
fi

# ---------- 5. 文档内容同步（比版本号更重要）----------
# 反向检查：**历史上被删掉的源文件**，文档里是否还当它存在。
#
# 区间选择是关键：不能用「最新 tag..HEAD」——发布当下那区间往往是空的
# （代码早就提交了，只是还没打 tag），结果什么都查不到、给出假 PASS。
# 正确做法是「上一个 release tag..HEAD」，覆盖本次发布要带出去的全部删除。
#
# 若已经有 N 个 tag，取倒数第二个；否则取 HEAD 的前 200 个提交。
TAGS=($(git tag --list 'v*' --sort=-v:refname 2>/dev/null))
if [ "${#TAGS[@]}" -ge 2 ]; then
  BASE_TAG="${TAGS[1]}"
else
  BASE_TAG=""
fi

deleted_since() {
  local base="$1"
  if [ -n "$base" ]; then
    git diff --name-only --diff-filter=D "$base"..HEAD -- 'app/src' 2>/dev/null
  else
    git log --diff-filter=D --name-only --format="" -n 200 2>/dev/null -- 'app/src'
  fi | grep '\.kt$' | sed 's|.*/||; s|\.kt$||' | sort -u
}

DELETED=$(deleted_since "$BASE_TAG")
HITS=""
if [ -n "$DELETED" ]; then
  while IFS= read -r base; do
    [ -z "$base" ] && continue
    # 只看 L1/L2 文档，排除 L3 存档与 CHANGELOG/RELEASE_NOTES（它们记录历史）
    m=$(grep -rl --include='*.md' -F "$base" . 2>/dev/null \
      | grep -v '^\./doc/archive/' | grep -v '^\./CHANGELOG\.md$' \
      | grep -v '^\./RELEASE_NOTES\.md$' | grep -v '^\./\.workbuddy/' \
      | grep -v '^\./\.agents/' | grep -v '^\./\.agent-teams/' \
      | grep -v '^\./doc/MIGRATION_GUIDE\.md$' | grep -v '^\./doc/DETAILED_MIGRATION\.md$' \
      | grep -v '^\./doc/BRANCH_COMPARISON\.md$' | grep -v '^\./doc/WORK_LOG\.md$' || true)
    [ -n "$m" ] && HITS="${HITS}${base}->$(echo "$m" | sed 's|^\./||' | tr '\n' ' '); "
  done <<< "$DELETED"
fi
if [ -n "$HITS" ]; then
  note "这些已删除的源文件仍被当前文档提及，逐个确认是「已标注删除」还是「忘记改」："
  printf '        %s\n' "$(echo "$HITS" | tr ';' '\n' | sed '/^$/d;s/^ *//')"
else
  ok "无「已删除但文档仍当它存在」的残留（对照 ${BASE_TAG:-最近 200 提交}）"
fi

# 本轮若动了代码却一个 .md 都没动，提醒复核
if [ -n "$BASE_TAG" ]; then
  changed_kt=$(git diff --name-only "$BASE_TAG"..HEAD -- 'app/src' 'app/build.gradle.kts' 2>/dev/null | wc -l | tr -d ' ')
  changed_md=$(git diff --name-only "$BASE_TAG"..HEAD -- '*.md' 2>/dev/null | wc -l | tr -d ' ')
  if [ "$changed_kt" -gt 0 ] && [ "$changed_md" -eq 0 ]; then
    note "本轮改了 $changed_kt 个代码/配置文件但 0 个 .md —— 确认真的无文档影响"
  elif [ "$changed_kt" -gt 0 ]; then
    ok "代码改动 $changed_kt 个，文档改动 $changed_md 个"
  fi
fi

# ---------- 6. 工作区 ----------
if [ -n "$(git status --porcelain 2>/dev/null)" ]; then
  bad "工作区不干净，先提交或确认丢弃"
else
  ok "工作区干净"
fi

echo
echo "main: $(git log --oneline -1 main 2>/dev/null)"
echo "最新 tag: $(git tag --list | tail -1)"
if [ -n "$(git log --oneline "v${VER}..HEAD" 2>/dev/null)" ] || git rev-parse "v${VER}" >/dev/null 2>&1; then
  note "本地已存在 tag v${VER}；若这是第二次检查，请确认是否需要移 tag（需用户授权）"
fi

echo
if [ "$fail" -eq 0 ]; then
  printf '%s全部通过%s（%d 警告）\n' "$GRN" "$RST" "$warn"
  echo
  echo "下一步需要用户明确授权：git tag -a v${VER} -m \"...\" && git push origin main v${VER}"
  exit 0
else
  printf '%s%d 项失败%s，%d 警告 — 不要继续发布\n' "$RED" "$fail" "$RST" "$warn"
  exit 1
fi
