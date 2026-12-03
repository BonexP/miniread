# MiniRead 发布前一致性检查（只读，不改任何文件）
# 用法: pwsh -File scripts/check-release.ps1 [-Version X.Y.Z]
param([string]$Version = "")

$ErrorActionPreference = 'Stop'
# 脚本位于 <repo>/.agents/skills/<name>/scripts/，仓库根在其上四层
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..\..')).Path
Set-Location $repoRoot

$fail = 0; $warn = 0
function Ok   ($m) { Write-Host "  PASS  $m" -ForegroundColor Green }
function Bad  ($m) { Write-Host "  FAIL  $m" -ForegroundColor Red;   $script:fail++ }
function Note ($m) { Write-Host "  WARN  $m" -ForegroundColor Yellow; $script:warn++ }

# 中文文件是 UTF-8 无 BOM，PowerShell 5.1 默认按 ANSI 读会乱码 —— 必须显式指定编码
function Read-Utf8($p) {
  if (-not (Test-Path $p)) { return $null }
  [System.IO.File]::ReadAllText((Resolve-Path $p).Path, [System.Text.Encoding]::UTF8)
}

# ---------- 唯一的真值来源 ----------
$gradle = 'app/build.gradle.kts'
$gt = Read-Utf8 $gradle
if ($null -eq $gt) { Bad "$gradle 不存在"; exit 1 }

$m1 = [regex]::Match($gt, 'appVersionName by extra\("([^"]+)"\)')
$m2 = [regex]::Match($gt, 'appVersionCode by extra\((\d+)\)')
if (-not $m1.Success -or -not $m2.Success) { Bad "无法从 $gradle 读出 appVersionName/appVersionCode"; exit 1 }

$ver = $m1.Groups[1].Value
$code = $m2.Groups[1].Value
Write-Host "版本号来源: $gradle -> $ver / $code"

if ($Version -and $Version -ne $ver) { Bad "命令行给的 $Version 与 $gradle 的 $ver 不一致" }

# ---------- 1. 五处版本号 ----------
function Check-Has($file, $needle, $desc) {
  $t = Read-Utf8 $file
  if ($null -eq $t) { Bad "$file 不存在"; return }
  if ($t.Contains($needle)) { Ok "$file 含 $desc" } else { Bad "$file 缺 $desc（找: $needle）" }
}

Check-Has 'README.md'                 "v$ver（versionCode $code）"            "v$ver（versionCode $code）"
Check-Has 'AGENTS.md'                 "当前 **$ver / $code**"                 "当前 **$ver / $code**"
Check-Has 'doc/README.md'             "v$ver**（versionCode $code）"           "v$ver**（versionCode $code）"
Check-Has 'doc/BUILD_FLAVORS_GUIDE.md' "当前 **$ver / $code**"                "当前 **$ver / $code**"

$ag = Read-Utf8 'AGENTS.md'
if ($ag) {
  $n = ([regex]::Matches($ag, [regex]::Escape("当前 **$ver / $code**"))).Count
  if ($n -ge 2) { Ok "AGENTS.md 两处版本号都在（$n 处）" }
  else { Bad "AGENTS.md 版本号只出现 $n 处，应为 2（§0.2 速查表 + §1）" }
}

# ---------- 2. 旧版本号残留 ----------
# 只查「版本号 / versionCode」这种成对口径（形如 `1.3.1 / 131` 或 `v1.4.0（versionCode 140）`），
# 不查裸版本号 —— 裸版本号在文档里大量用于历史叙述（「与 v1.0.0~v1.3.1 一致」「v1.3.1 起改为 4/6dp」），
# 那些是合法引用，不是没同步。
$prevVer = (& git tag --list 'v*' --sort=-v:refname 2>$null | Select-Object -Skip 1 -First 1) -replace '^v',''
$mdFiles = Get-ChildItem -Recurse -Filter *.md -File |
  Where-Object {
    $_.FullName -notmatch '\\doc\\archive\\' -and
    $_.FullName -notmatch '\\\.agent-teams\\' -and
    $_.FullName -notmatch '\\\.workbuddy\\' -and
    $_.FullName -notmatch '\\\.agents\\' -and
    # L3 历史存档：记录「当时是什么样」，改了才是伪造历史
    $_.Name -notin @('CHANGELOG.md','RELEASE_NOTES.md',
                     'MIGRATION_GUIDE.md','DETAILED_MIGRATION.md',
                     'BRANCH_COMPARISON.md','WORK_LOG.md')
  }
$stale = @()
if ($prevVer) {
  # 上一版的 versionCode：从 CHANGELOG 的上一版段里找不到就跳过该检查
  $prevCode = ([regex]::Match($prevVer, '^(\d+)\.(\d+)\.(\d+)$')) |
    ForEach-Object { "$($_.Groups[1].Value)0$($_.Groups[2].Value)" -replace '0(\d\d)$', '$1' }
  $needles = @("$prevVer /", "v$prevVer（", "v$prevVer**（")
  if ($prevCode) { $needles += "$prevVer / $prevCode" }
  foreach ($f in $mdFiles) {
    $t = Read-Utf8 $f.FullName
    if (-not $t) { continue }
    foreach ($nd in $needles) {
      if ($t.Contains($nd)) { $stale += "$($f.Name) [$nd]"; break }
    }
  }
}
if ($stale.Count -gt 0) { Bad "仍是上一版 $prevVer 的口径，未同步：$($stale -join ', ')" }
else { Ok "无上一版版本号口径残留（历史叙述中的裸版本号不计）" }

# ---------- 3. CHANGELOG ----------
$cl = Read-Utf8 'CHANGELOG.md'
if ($cl) {
  if ($cl.Contains("## [$ver]")) { Ok "CHANGELOG.md 有 [$ver] 段" } else { Bad "CHANGELOG.md 缺 [$ver] 段" }

  if ($cl.Contains("[$ver]: https://github.com/BonexP/miniread/releases/tag/v$ver")) {
    Ok "CHANGELOG.md 链接定义已补"
  } else { Bad "CHANGELOG.md 缺 [$ver] 链接定义" }

  # [Unreleased] 段必须为空（只有标题）
  $um = [regex]::Match($cl, '(?s)## \[Unreleased\](.*?)(?=\r?\n## \[)')
  if ($um.Success -and $um.Groups[1].Value.Trim() -ne '') {
    Note "CHANGELOG.md 的 [Unreleased] 段非空，是否忘了并入新版本？"
  } else { Ok "CHANGELOG.md 的 [Unreleased] 为空" }
} else { Bad "CHANGELOG.md 不存在" }

# ---------- 4. 测试例数 ----------
$real = (Get-ChildItem -Recurse app/src/test -Filter *.kt -File |
  Select-String -Pattern '@Test' | Measure-Object).Count
if ($ag -and $ag.Contains("**$real 个用例**")) {
  Ok "AGENTS.md 测试例数与实际一致（$real）"
} else {
  Bad "AGENTS.md 的测试例数与实际不符（实际 $real；找 '**$real 个用例**'）"
}

# ---------- 5. 文档内容同步（比版本号更重要）----------
# 反向检查：**历史上被删掉的源文件**，文档里是否还当它存在。
#
# 区间选择是关键：不能用「最新 tag..HEAD」——发布当下那区间往往是空的
# （代码早就提交了，只是还没打 tag），结果什么都查不到、给出假 PASS。
# 正确做法是「上一个 release tag..HEAD」，覆盖本次发布要带出去的全部删除。
$allTags = @(& git tag --list 'v*' --sort=-v:refname 2>$null)
$baseTag = if ($allTags.Count -ge 2) { $allTags[1] } else { $null }

if ($baseTag) {
  $deletedRaw = & git diff --name-only --diff-filter=D "$baseTag..HEAD" -- 'app/src' 2>$null
} else {
  $deletedRaw = & git log --diff-filter=D --name-only --format="" -n 200 -- 'app/src' 2>$null
}
$deleted = $deletedRaw | Where-Object { $_ -match '\.kt$' } |
  ForEach-Object { [System.IO.Path]::GetFileNameWithoutExtension($_) } |
  Where-Object { $_ } | Sort-Object -Unique

$hits = @()
if ($deleted) {
  foreach ($base in $deleted) {
    $m = $mdFiles | Where-Object {
      $t = Read-Utf8 $_.FullName
      $t -and $t.Contains($base)
    } | ForEach-Object { $_.Name }
    if ($m) { $hits += "$base -> $($m -join ', ')" }
  }
}
if ($hits.Count -gt 0) {
  Note "这些已删除的源文件仍被当前文档提及，逐个确认是「已标注删除」还是「忘记改」："
  $hits | ForEach-Object { Write-Host "          $_" -ForegroundColor Yellow }
} else {
  Ok "无「已删除但文档仍当它存在」的残留（对照 $(if($baseTag){$baseTag}else{'最近 200 提交'})）"
}

if ($baseTag) {
  $changedKt = (& git diff --name-only "$baseTag..HEAD" -- 'app/src' 'app/build.gradle.kts' 2>$null | Measure-Object).Count
  $changedMd = (& git diff --name-only "$baseTag..HEAD" -- '*.md' 2>$null | Measure-Object).Count
  if ($changedKt -gt 0 -and $changedMd -eq 0) {
    Note "本轮改了 $changedKt 个代码/配置文件但 0 个 .md —— 确认真的无文档影响"
  } elseif ($changedKt -gt 0) {
    Ok "代码改动 $changedKt 个，文档改动 $changedMd 个"
  }
}

# ---------- 6. 工作区 ----------
$st = & git status --porcelain 2>$null
if ($st) { Bad "工作区不干净，先提交或确认丢弃" } else { Ok "工作区干净" }

Write-Host ""
Write-Host "main: $(& git log --oneline -1 main 2>$null)"
Write-Host "最新 tag: $(& git tag --list 2>$null | Select-Object -Last 1)"
& git rev-parse "v$ver" *>$null
if ($LASTEXITCODE -eq 0) { Note "本地已存在 tag v$ver；若这是第二次检查，请确认是否需要移 tag（需用户授权）" }

Write-Host ""
if ($fail -eq 0) {
  Write-Host "全部通过（$warn 警告）" -ForegroundColor Green
  Write-Host ""
  Write-Host "下一步需要用户明确授权：git tag -a v$ver -m `"...`" ; git push origin main v$ver"
  exit 0
} else {
  Write-Host "$fail 项失败，$warn 警告 — 不要继续发布" -ForegroundColor Red
  exit 1
}
