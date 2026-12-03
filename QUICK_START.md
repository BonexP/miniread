# 🚀 快速开始指南

> **L2 参考**（入门速览，2026-11-13 标注）。命令以 L1 的 [doc/QUICK_BUILD_REFERENCE.md](doc/QUICK_BUILD_REFERENCE.md) 为准；全部硬约束见 [AGENTS.md](AGENTS.md)（唯一权威）。

**仅需 5 分钟，立即开始使用 Build Flavors！**

## 📱 你现在有什么？

MiniRead 项目现在支持 **两个产品版本**：

| 版本 | 用途 | 特点 |
|------|------|------|
| 🎨 **Standard** | 普通手机/平板 | 彩色UI、流畅动画 |
| 📖 **E-Ink** | 电子墨水屏设备 | 黑白优化、无动画 |

## ⚡ 快速操作

### 1️⃣ 切换版本（Android Studio）

```
View → Tool Windows → Build Variants
选择：standardDebug 或 einkDebug
```

### 2️⃣ 构建特定版本

```bash
# 标准版
./gradlew assembleStandardDebug

# E-Ink 版
./gradlew assembleEinkDebug
```

### 3️⃣ 在代码中判断版本

```kotlin
import com.i.miniread.BuildConfig

if (BuildConfig.IS_EINK) {
    // E-Ink 版本的代码
} else {
    // 标准版的代码
}
```

## 📝 两个核心机制

> ⚠️ **2026-12-01 更新**：此前的 `EInkConfig` / `EInkUtils` / `EInkOptimized` 三个类
> **已从仓库删除**（issue #32，全仓零引用）。本项目的 flavor 差异只有**两条真实机制**，
> 见下。若你在旧文档或教程里看到 `import com.i.miniread.eink.EInkConfig`，
> 那是过期写法，照抄会编译失败。

### 1. BuildConfig.IS_EINK — 运行期判定

```kotlin
import com.i.miniread.BuildConfig

println("版本: ${BuildConfig.FLAVOR_TYPE}")   // "standard" / "eink"
println("是否 E-Ink: ${BuildConfig.IS_EINK}") // true / false
```

这是**唯一**的运行期 flavor 判据。E-Ink 样式全部走 `val eink = BuildConfig.IS_EINK`
条件参数，例如阅读页底栏：

```kotlin
BottomAppBar(
    modifier = if (BuildConfig.IS_EINK) Modifier.height(48.dp) else Modifier,
    containerColor = if (BuildConfig.IS_EINK) Color.White else MaterialTheme.colorScheme.surface,
    tonalElevation = if (BuildConfig.IS_EINK) 0.dp else BottomAppBarDefaults.ContainerElevation
)
```

### 2. 编译期同名文件替换 — 资源差异

flavor 专属的字符串与颜色放各自 source set，同名资源按 flavor 自动替换：

```
app/src/standard/res/values/strings.xml
app/src/eink/res/values/strings.xml
```

不用写任何 `if`，AAPT 在打包时按 flavor 选一份。

## 🎨 典型使用场景

### 场景 1：自适应动画

```kotlin
AnimatedVisibility(
    visible = isVisible,
    enter = if (BuildConfig.IS_EINK) {
        EnterTransition.None  // E-Ink: 无动画（残影）
    } else {
        fadeIn()              // 标准版: 淡入
    }
) {
    // 你的内容
}
```

### 场景 2：自适应颜色

```kotlin
// E-Ink 恒用 EInkLightColorScheme，standard 走 M3 主题色 —— 这个分派在 Theme.kt 里，
// 业务代码直接用 MaterialTheme.colorScheme，不需要自己判 flavor。
Text(
    text = "Hello",
    color = if (BuildConfig.IS_EINK) Color.Black else MaterialTheme.colorScheme.onSurface
)
```

### 场景 3：E-Ink 造型参数

```kotlin
// 纯黑白 + 直角 + 2dp 框，是 E-Ink 的固定配方（AGENTS.md §8 坑 17/18）
val eink = BuildConfig.IS_EINK
Surface(
    shape = if (eink) RectangleShape else RoundedCornerShape(8.dp),
    color = if (eink) Color.White else MaterialTheme.colorScheme.surface,
    border = if (eink) BorderStroke(2.dp, Color.Black) else null
)
```

## 📂 文件放在哪里？

```
app/src/
├── main/           ← 🎯 大部分代码放这里
├── standard/       ← 仅标准版专属代码
└── eink/          ← 仅E-Ink版专属代码
```

**规则**：能共享就共享，必须分开才分开！

## 🔍 查看完整示例

`FlavorUsageExample.kt` 已于 2026-11-30 删除（它演示的 `EInkConfig` 等 API 已不存在）。
真实范例看这两处：

- **运行期分支**：`ui/ArticleDetailScreen.kt` 的 `ArticleActionsBar`（standard 6 键 / E-Ink 7 键）
- **资源差异**：`app/src/{standard,eink}/res/values/`

## 📚 需要更多帮助？

| 需求 | 查看文档 |
|------|---------|
| 📖 完整教程 | [BUILD_FLAVORS_GUIDE.md](./doc/BUILD_FLAVORS_GUIDE.md) |
| ⚡ 命令速查 | [QUICK_REFERENCE.md](./doc/QUICK_REFERENCE.md) |
| 🔄 代码迁移（历史） | [MIGRATION_GUIDE.md](./doc/MIGRATION_GUIDE.md) |
| ✅ 质量检查 | [CHECKLIST.md](./doc/CHECKLIST.md) |

## 💡 记住这三点

1. **✨ 共享优先**：新代码先放 `main/`，必要时才分开
2. **🎨 别硬编码配色**：用 `BuildConfig.IS_EINK` 条件参数 + `MaterialTheme.colorScheme`，
   纯黑白造型见 `AGENTS.md` §8 坑 17/18
3. **🧪 都要测试**：两个版本都要测试！

## 🚦 你准备好了！

现在你可以：
- ✅ 切换和构建不同版本
- ✅ 在代码中判断当前版本
- ✅ 按 `BuildConfig.IS_EINK` 写 E-Ink 分支
- ✅ 知道去哪里查详细文档

**开始编码吧！** 🎉

---

**提示**：把这个文件加入书签，随时查看！

