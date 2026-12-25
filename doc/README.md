# MiniRead 文档地图（唯一导航入口）

> **角色**：全仓项目文档的唯一地图与维护规则；每个主题只有一个权威拥有者。冲突时以仓库根 [AGENTS.md](../AGENTS.md) 为准；文末「配套文档分工」与 AGENTS.md 同名表逐项一致。
> **快照**：2026-12-23，HEAD `b5cff60`（v1.4.1）。当前版本：**v1.4.1**（versionCode 141）；版本号唯一真源是 [app/build.gradle.kts](../app/build.gradle.kts) 的 `appVersionName` / `appVersionCode`，测试计数与命令口径见 [QUICK_BUILD_REFERENCE.md](./QUICK_BUILD_REFERENCE.md) 与 AGENTS.md §0.2、§3。
> **范围**：仅收录本项目文档；`.workbuddy/`（本机私有）、`agent-skills/`（第三方技能）与 `.agent-teams/`（团队状态）不属于本体系。

---

## 分层与维护规则

| 层级 | 含义 | 维护规则 |
| --- | --- | --- |
| **L1 权威** | 与代码同步维护的现行事实与操作入口 | 改代码／版本／测试数必须同步；版本号只从 `app/build.gradle.kts` 引用；不另立第二套口径 |
| **L2 参考** | 展开说明、快照速查与治理台账 | 顶部标注状态与快照日期；允许滞后但不得与 L1 冲突；冲突时一律以 AGENTS.md 为准 |
| **L3 历史存档** | 只读过程记录（2025-10 flavor 合并等） | 每份带「只读／历史／可能过期」横幅；历史正文与旧配置事实不改，允许补/统一只读横幅、修断链、登记入口；不据此判断现状或照抄配置 |
| **外部资料** | Miniflux 上游快照 | 只读，不随本项目维护；非本项目实现，不用于判断客户端接口 |

新增文档必须先在本文与 AGENTS.md「配套文档分工」登记层级和权威范围，再写内容；所有相对 Markdown 链接须指向存在的文件与有效锚点。

**版本与测试数单点维护**（避免脚本全绿但其它 L1 静默过期）：

- 版本真源是 `app/build.gradle.kts`；允许硬编码当前版本号的**只有** `check-release` 校验的 5 个镜像位置（`README.md`、`AGENTS.md` §0.2／§1、本文顶部、`doc/BUILD_FLAVORS_GUIDE.md`）。其余 L1 文档只写指针，不复制当前数字。
- 测试计数真源是 `app/src/test/` 实际 `@Test` 数；**仅维护在 `AGENTS.md` §0.2 与 §3**（`check-release` 校验）。其余 L1 文档只写指针，不复制当前例数。
- `CHANGELOG.md`、`RELEASE_NOTES.md` 及带快照日期的 L2／L3 文档不纳入同步；历史数值不回写。

---

## L1 权威 — 与代码同步维护

| 文档 | 层级 | 角色与权威范围 | 快照／状态 | 维护规则 |
| --- | --- | --- | --- | --- |
| [AGENTS.md](../AGENTS.md) | L1 | **唯一权威开发指令**：§0.2 单一红线清单、硬约束、禁区、已知坑索引、发布与 VCS 纪律 | 2026-12-23 / v1.4.1 | 红线集中在 §0.2，正文不双写；版本两处、测试数两处随真源同步；配套文档分工与本文一致 |
| [README.md](../README.md) | L1 | 项目门面：简介、下载与首次使用、功能、双变体、源码构建与文档入口 | 当前版本镜像 | 版本镜像按发布 skill 同步；用户可见功能、安装流程与入口随代码和发布变化更新 |
| [doc/README.md](./README.md) | L1 | **本文**：唯一文档地图、分层、主题归属与维护规则 | 2026-12-23 / v1.4.1 | 新增／移动／归档文档时同步；与 AGENTS.md 配套文档分工逐项对齐 |
| [QUICK_BUILD_REFERENCE.md](./QUICK_BUILD_REFERENCE.md) | L1 | **构建／测试／CI 命令与产物矩阵的唯一速查** | 当前命令口径 | 命令或 flavor 改动时同步；只列命令，完整解释归 BUILD_GUIDE.md |
| [BUILD_GUIDE.md](./BUILD_GUIDE.md) | L1 | 构建、签名、CI 与排障的完整说明 | 2026-12-23（含 release.yml 签名闸） | 构建／签名／CI 改动时同步 |
| [BUILD_FLAVORS_GUIDE.md](./BUILD_FLAVORS_GUIDE.md) | L1 | `standard` / `eink` 当前机制与开发约束 | 版本镜像 | flavor 机制或版本真源变化时同步 |
| [CHECKLIST.md](./CHECKLIST.md) | L1 | 可执行开发／测试／发布检查清单 | 当前检查入口 | 检查项变化随流程同步；命令指向 QUICK_BUILD_REFERENCE.md，不复制硬约束 |
| [.agents/skills/miniread-release/SKILL.md](../.agents/skills/miniread-release/SKILL.md) | L1 | **唯一发布 runbook**（从属运营手册）：版本镜像、CHANGELOG、发布操作与授权 | 2026-12-23 | 随发布流程／CI 与文档治理规则同步；只读检查脚本为同目录 `scripts/check-release.sh` / `.ps1` |
| [CHANGELOG.md](../CHANGELOG.md) | L1 | 按版本累积的发布历史 | 只读历史；含 `[1.4.1]` | 发新版增段并清空 `[Unreleased]`；**旧测试链与历史结论不回溯改写** |
| [RELEASE_NOTES.md](../RELEASE_NOTES.md) | L1 | 面向用户的当前版本发布说明 | **v1.4.1 冻结快照** | 下次发版**整份重写**，不追加、不回溯同步；历史演进看 CHANGELOG.md |

## L2 参考 — 按需查阅

| 文档 | 层级 | 角色与权威范围 | 快照／状态 | 维护规则 |
| --- | --- | --- | --- | --- |
| [KNOWN_PITFALLS.md](./KNOWN_PITFALLS.md) | L2 | AGENTS.md §8 各坑的根因、回归点、实测数据与验收判据，及外部技能冲突附录 | 2026-12-23 | 坑结论与硬数值归 AGENTS §0.2，本文写「为什么」；被推翻旧方案只作历史摘要 |
| [VC_WORKFLOW.md](./VC_WORKFLOW.md) | L2 | jj / git 命令表、回退 jj、eol 配置诊断、tag 与 HEAD 实测 | 2026-12-23 | 纪律归 AGENTS §10.1，本文写命令与实测；执行写操作前先核当前环境 |
| [TECH_DEBT.md](../TECH_DEBT.md) | L2 | 活跃技术债、需授权项、产品未实现项与 **§5 已删除／已了结区** | 2026-12-23 | 删除项统一登记 §5（日期／issue／依据／恢复步骤）；§3.1 仅列 AGENTS §7 现行禁区 |
| [TECHNICAL_SUMMARY.md](./TECHNICAL_SUMMARY.md) | L2 | 架构与关键机制实现快照（单模块 Compose/MVVM、WebView、排版、主题、位置、测试） | 2026-12-23 / `b5cff60` | 按源码重写；不复制 AGENTS §0.2 红线全文 |
| [QUICK_REFERENCE.md](./QUICK_REFERENCE.md) | L2 | 当前有效符号、路径、配置与代码片段速查 | 2026-12-23 / `b5cff60` | 只收录现存符号；已删除 API/资产登记在 TECH_DEBT §5，不列入速查 |
| [TABLET_ADAPTATION.md](./TABLET_ADAPTATION.md) | L2 | 平板适配机制（WindowSizeClass、单一 NavHost、媒体查询高度守卫、排版浮层与阅读位置） | 2026-12-23 | 随响应式实现更新；历史演化归 KNOWN_PITFALLS |
| [UI_DIFFERENCES.md](./UI_DIFFERENCES.md) | L2 | `standard` / `eink` UI 差异与动画边界 | 2026-12-23 | 随 flavor 机制与 UI 实现更新；硬尺寸红线归 AGENTS §0.2 |
| [DEVICE_COMPATIBILITY.md](./DEVICE_COMPATIBILITY.md) | L2 | 已发生的设备验证记录（含日期、条件、局限）与未验证项 | 2026-12-23 | 只记事实，不写成普适兼容性承诺 |
| [QUICK_START.md](../QUICK_START.md) | L2 | 入门速览（环境、选变体、目录导航） | 当前命令口径 | 版本与命令只引用真源，不复制命令矩阵 |

## L3 历史存档 — 只读／可能过期

**全部只读**：每份带「只读／历史／可能过期」横幅；含 2025-10 flavor 合并期的旧版本号与已删除配置示范（flavor 级 `versionNameSuffix`、`EInkConfig` / `EInkUtils`、`flavor_*` 等）。**历史正文与旧配置事实不改，仅允许补/统一只读横幅、修断链、登记入口；不得据此判断现状或照抄配置**。

| 文档 | 层级 | 角色与权威范围 | 快照／状态 | 维护规则 |
| --- | --- | --- | --- | --- |
| [archive/](./archive/README.md) | L3 | 13 份历史过程文档（完成总结／修复报告／迁移记录）的目录入口与统一警示 | 2025-10 期间；2026-12-23 补横幅 | 目录清单与实际文件同步；不改写过程正文 |
| [MIGRATION_GUIDE.md](./MIGRATION_GUIDE.md) | L3 | 2025-10 迁移到 Flavor 架构的指南（历史） | 只读／可能过期 | 同上 |
| [DETAILED_MIGRATION.md](./DETAILED_MIGRATION.md) | L3 | 2025-10 分支合并详细迁移记录（历史） | 只读／可能过期 | 同上 |
| [BRANCH_COMPARISON.md](./BRANCH_COMPARISON.md) | L3 | 合并前 `main` / `eink` 分支对比（历史） | 只读／可能过期 | 同上 |
| [WORK_LOG.md](./WORK_LOG.md) | L3 | 2025-10-26 Flavor 合并工作日志（历史） | 只读／可能过期 | 同上 |

## 外部资料 — 非本项目实现

| 文档 | 层级 | 角色与权威范围 | 快照／状态 | 维护规则 |
| --- | --- | --- | --- | --- |
| [API Reference.md](../API%20Reference.md) | 外部资料 | Miniflux **上游 API 文档快照**，非本项目接口实现 | 只读／可能过期（2026-11-13 标注） | 不随本项目维护；本项目网络接口与数据类唯一真源是 `app/src/main/java/com/i/miniread/network/MinifluxApi.kt` |

---

## 主题 → 唯一权威拥有者

| 主题 | 唯一权威拥有者 | 其他文档的角色 |
| --- | --- | --- |
| 硬约束、红线、禁区、授权边界、版本控制纪律 | [AGENTS.md](../AGENTS.md) §0.2、§7、§10.1 | KNOWN_PITFALLS / VC_WORKFLOW / TECH_DEBT 展开论证与操作 |
| 坑的根因、回归点与验收判据 | [KNOWN_PITFALLS.md](./KNOWN_PITFALLS.md) | AGENTS §8 仅列编号索引与当前结论 |
| 技术债状态与已删除／已了结项 | [TECH_DEBT.md](../TECH_DEBT.md) | AGENTS §7 仅列现行禁区；§5 删除区为唯一恢复步骤来源 |
| 版本号真源与文档镜像 | `app/build.gradle.kts` + [发布 skill](../.agents/skills/miniread-release/SKILL.md) §2 | README、AGENTS、doc/README、BUILD_FLAVORS_GUIDE 为镜像 |
| 构建／测试／CI 命令与产物路径 | [QUICK_BUILD_REFERENCE.md](./QUICK_BUILD_REFERENCE.md) | BUILD_GUIDE 写完整机制，CHECKLIST 引用命令 |
| 构建、签名与 CI 行为 | [BUILD_GUIDE.md](./BUILD_GUIDE.md) | QUICK_BUILD_REFERENCE 仅命令矩阵 |
| 双 flavor 现行机制 | [BUILD_FLAVORS_GUIDE.md](./BUILD_FLAVORS_GUIDE.md) | UI_DIFFERENCES 讲界面表现 |
| 架构与关键机制实现 | [TECHNICAL_SUMMARY.md](./TECHNICAL_SUMMARY.md) | QUICK_REFERENCE 为符号速查 |
| 平板适配 | [TABLET_ADAPTATION.md](./TABLET_ADAPTATION.md) | KNOWN_PITFALLS 记历史演化 |
| UI 差异与动画边界 | [UI_DIFFERENCES.md](./UI_DIFFERENCES.md) | AGENTS §0.2 定硬数值 |
| 设备验证记录 | [DEVICE_COMPATIBILITY.md](./DEVICE_COMPATIBILITY.md) | 不推导普适承诺 |
| 发布操作与授权顺序 | [.agents/skills/miniread-release/SKILL.md](../.agents/skills/miniread-release/SKILL.md) | AGENTS §9 定政策，VC_WORKFLOW §7–§8 定指针顺序 |
| 变更历史／当前版本说明 | [CHANGELOG.md](../CHANGELOG.md) ／ [RELEASE_NOTES.md](../RELEASE_NOTES.md) | 两者均为只读历史，不回写当前口径 |
| Miniflux 上游 API 语义 | [API Reference.md](../API%20Reference.md)（外部资料） | 本项目接口以 `network/MinifluxApi.kt` 为准 |

---

## 「我想…」快速导航

| 我想 | 去哪 |
| --- | --- |
| 知道 AI 开发该遵守什么 | [AGENTS.md](../AGENTS.md)（§0 优先级、§0.2 红线清单、§7 禁区、§8 已知坑） |
| 构建某个变体 / 查命令 | [QUICK_BUILD_REFERENCE.md](./QUICK_BUILD_REFERENCE.md) → [BUILD_GUIDE.md](./BUILD_GUIDE.md) |
| 了解 Flavor 架构 | [BUILD_FLAVORS_GUIDE.md](./BUILD_FLAVORS_GUIDE.md) |
| 改阅读页 / WebView 或旋转丢进度 | AGENTS.md §0.2「阅读页 WebView」「阅读位置」→ [KNOWN_PITFALLS.md](./KNOWN_PITFALLS.md) 坑 12–16 |
| 改 E-Ink 样式 / 提示条 / 星标 / 排版 | AGENTS.md §0.2 → [KNOWN_PITFALLS.md](./KNOWN_PITFALLS.md) 坑 8、17–20 |
| 发新版 / 打 tag / 推远程 | [.agents/skills/miniread-release/SKILL.md](../.agents/skills/miniread-release/SKILL.md) + AGENTS.md §9、§10.1（🚫 每次需用户明确授权） |
| 查 jj / git 命令与回退 | [VC_WORKFLOW.md](./VC_WORKFLOW.md) |
| 查两个变体的界面差异 / 平板适配 / 设备记录 | [UI_DIFFERENCES.md](./UI_DIFFERENCES.md) ／ [TABLET_ADAPTATION.md](./TABLET_ADAPTATION.md) ／ [DEVICE_COMPATIBILITY.md](./DEVICE_COMPATIBILITY.md) |
| 查历史（为何这样设计） | L3 存档，**只看背景，不照抄配置** |

---

## 两个产品变体（速览）

| Flavor | applicationId | `app_name` | `BuildConfig.IS_EINK` | 特点 |
| --- | --- | --- | --- | --- |
| `standard` | `com.i.miniread` | MiniRead | `false` | MD3 动态色、跟随系统深浅色 |
| `eink` | `com.i.miniread.eink` | MiniRead E-Ink | `true` | 恒浅色高对比、48dp 底栏、黑白直角；关键控件不使用动画（**非全局禁用**） |

两个 applicationId 不同，**可同机共存**；`standard` / `eink` source set 目前只有 `res/`，无 flavor Java/Kotlin。硬尺寸与动画边界见 AGENTS.md §0.2 与 [UI_DIFFERENCES.md](./UI_DIFFERENCES.md)。

---

## 常用命令（详见 L1）

```bash
./gradlew assembleStandardDebug        # 标准版 Debug
./gradlew assembleEinkDebug            # 墨水屏 Debug
./gradlew testStandardDebugUnitTest    # 纯 JVM 单测（当前例数见 AGENTS.md §0.2／§3）
./gradlew testEinkDebugUnitTest        # 纯 JVM 单测（当前例数见 AGENTS.md §0.2／§3）
```

产物：`app/build/outputs/apk/{standard,eink}/{debug,release}/`。完整命令矩阵见 [QUICK_BUILD_REFERENCE.md](./QUICK_BUILD_REFERENCE.md)。

发布前只读自检（**在仓库根目录执行**，脚本自身定位仓库根）：

```bash
bash .agents/skills/miniread-release/scripts/check-release.sh
# 或 Windows PowerShell：
powershell -NoProfile -ExecutionPolicy Bypass -File .agents/skills/miniread-release/scripts/check-release.ps1
```

---

**最后更新**：2026-12-25（README 重排为用户门面并同步角色说明；2026-12-23 完成文档体系重构、唯一地图、主题单 owner、L3 横幅与全仓链接核对）
**维护**：见 [AGENTS.md](../AGENTS.md)「配套文档分工」
