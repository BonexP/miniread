# MiniRead

![Build Debug](https://github.com/BonexP/miniread/workflows/Build%20Debug%20APKs/badge.svg)
![Release](https://github.com/BonexP/miniread/workflows/Build%20&%20Release%20Android%20APK/badge.svg)

**当前版本：v1.4.1（versionCode 141）**

### 项目简介

本项目是一个使用 Jetpack Compose 和 Material Design 3 (MD3) 构建的现代化 Miniflux Android 阅读客户端。应用提供简洁的 RSS 订阅管理功能，用户可以浏览、阅读和分类管理文章内容，并享受优雅且流畅的 UI 体验。

**MiniRead 提供两个产品变体：**
- 📱 **Standard 版本**：适用于常规 Android 设备，支持完整的 Material Design 3 主题、动态颜色和深色模式
- 📖 **E-Ink 版本**：专为电子墨水屏设备优化，采用高对比度黑白 UI，无动画，提供最佳阅读体验

> 💡 两个版本可以同时安装在同一设备上，互不冲突

> 📖 **开发者文档**：AI 开发指令与全部硬约束见仓库根目录 [AGENTS.md](AGENTS.md)（唯一权威）；文档总入口见 [doc/README.md](doc/README.md)；构建命令以 [doc/QUICK_BUILD_REFERENCE.md](doc/QUICK_BUILD_REFERENCE.md) 为准。

### 主要功能

1. **用户登录**：支持通过 Miniflux API Token 登录，并将 Token 安全存储以实现自动登录。
2. **查看 RSS 源**：展示用户订阅的 RSS 源，点击查看该源内的文章列表。
3. **分类管理**：用户可以按分类浏览内容，轻松切换查看不同主题的文章。
4. **文章阅读**：
    - 提供详细的文章阅读界面，支持显示文章内容、来源、发布时间。
    - 可选的**定向拦截**：按用户自行配置的目标域名、订阅源白名单与 Referer 规则，由 App 代取命中请求并附加请求头；默认关闭，配置方式见应用内高级设置页与其站内帮助。文档中不含任何具体实例地址。
    - 支持动态生成 HTML 内容，并注入自定义 CSS，优化移动设备的文章显示效果。
5. **TodayEntryList**：显示最近 24 小时的文章列表，用户可快速浏览最新内容。
6. **导航**：手机竖屏使用底部导航栏，平板横屏使用侧边导航栏（两者共用同一份 NavHost）。进入文章阅读页时隐藏底部导航栏（`shouldShowBottomBar`），正文滚动交给 WebView。

### 技术栈

- **Jetpack Compose**：基于声明式 UI 构建的现代 Android UI 框架。
- **Material Design 3 (MD3)**：提供最新的 Material Design 3 风格设计，为应用提供现代化 UI。
- **ViewModel 和 LiveData**：用于管理 UI 逻辑与数据同步，确保数据的稳定性和实时更新。
- **Retrofit**：负责所有网络请求和数据同步，简化与 Miniflux API 的交互。
- **WebView**：在文章阅读页面使用，支持动态内容渲染和自定义显示优化。

### 项目结构

- **MainActivity.kt**：应用的主活动，负责 UI 初始化和导航逻辑。
- **MinifluxViewModel.kt**：核心数据层，负责 API 调用、数据存储和 UI 数据管理。
- **FeedListScreen.kt**：展示用户订阅的 RSS 源列表，支持源选择与文章导航。
- **CategoryListScreen.kt**：管理和展示用户的分类，支持按分类筛选文章。
- **EntryListScreen.kt**：展示特定分类或订阅源下的文章列表，支持文章详情的导航。
- **TodayEntryListScreen.kt**：独立的今日文章页，复用 `EntryItem`，时间范围由 `util/TimeWindow.kt` 计算。
- **ArticleDetailScreen.kt**：文章阅读界面，使用 WebView 加载和优化文章内容。

### 文件说明

- **MainActivity.kt**：
    - 负责应用的导航结构，使用 Scaffold 实现 MD3 风格的 TopAppBar 和 BottomNavigation。
    - 在阅读文章时，自动隐藏底部导航栏，优化视觉体验。
- **MinifluxViewModel.kt**：
    - 通过 Miniflux API 获取 RSS 源、分类、文章等数据。
    - 定向拦截的生效判定走 `util/InterceptionRuntime.kt` 等纯逻辑模块（配置由用户在应用内填写，代码里不含硬编码地址）。
- **EntryListScreen.kt**：
    - 显示选定分类或订阅源的文章列表，点击文章导航至详情页面。
    - 支持通过 `LaunchedEffect` 实现动态刷新文章列表。
- **TodayEntryListScreen.kt**：
    - 与 `EntryListScreen` 思路相同的独立页面（Composable 函数之间不存在继承关系），只显示最近 24 小时的文章，时间窗口由 `util/TimeWindow.kt` 的纯函数计算。
- **ArticleDetailScreen.kt**：
    - 使用 WebView 渲染文章内容，支持动态注入 `Referer` 头和优化 HTML 渲染。
    - 通过注入自定义 CSS 和 JavaScript，提升文章在移动设备上的阅读体验。


### 快速开始

1. **克隆仓库**：
   ```bash
   git clone <repository-url>
   cd miniread
   ```
2. **打开 Android Studio**：导入项目，并等待依赖加载完成。
3. **配置 API Token**：在应用首次启动时，输入 Miniflux API Token 并保存。
4. **运行应用**：点击 `Run` 按钮，在模拟器或物理设备上调试应用。

### 部署与运行

1. **选择构建变体**：
   - 在 Android Studio 左侧打开 **Build Variants** 面板
   - 选择你想要的变体：
     - `standardDebug` - 标准版 Debug（推荐日常开发）
     - `einkDebug` - E-Ink 版 Debug
     - `standardRelease` - 标准版 Release
     - `einkRelease` - E-Ink 版 Release

#### 构建所有变体

**在 Android Studio 中：**
- 打开右侧 **Gradle** 面板
- 展开 `miniread` → `app` → `Tasks` → `build`
- 双击 `assemble` 任务即可构建所有变体

**在命令行中：**
```bash
# 构建所有变体（Standard + E-Ink，Debug + Release）
./gradlew assemble

# 或分别构建
./gradlew assembleStandardDebug    # 标准版 Debug
./gradlew assembleEinkDebug        # E-Ink 版 Debug
./gradlew assembleStandardRelease  # 标准版 Release
./gradlew assembleEinkRelease      # E-Ink 版 Release
```

构建完成后，APK 文件位于：
```
app/build/outputs/apk/
├── standard/debug/app-standard-debug.apk
├── standard/release/app-standard-release.apk
├── eink/debug/app-eink-debug.apk
└── eink/release/app-eink-release.apk
```

📖 **详细构建指南**: [BUILD_GUIDE.md](./doc/BUILD_GUIDE.md)

### 注意事项

- **Material Design 3 兼容性**：应用基于 Material Design 3 构建。Android 12（API 31）及以上走动态颜色（Material You），12 以下走预定义色板。
- **WebView 优化**：文章阅读页面经过优化，适配移动设备的显示效果。如遇加载性能问题，请检查网络状态或设备性能。
- **动态 API 配置**：确保 Miniflux API URL 和 Token 配置正确，以避免数据同步失败。

### 常见问题

1. **文章阅读页的导航栏**：进入文章阅读页后会隐藏底部导航栏，把纵向空间留给正文，滚动交给 WebView；返回上一级即恢复。
2. **分类或文章加载失败**：在分类和文章加载异常时，请检查网络状态，或确保 `fetchCategories()`、`refreshEntriesByFeed()` 等方法正常调用。
3. **TodayEntryListScreen 加载异常**：确保系统时间准确无误，否则可能导致当天文章列表显示不正确。

### 未来改进

1. **缓存机制**：计划添加文章离线缓存功能，提升用户无网状态下的阅读体验。
2. **推送通知**：未来将集成推送功能，当订阅源有新内容时实时通知用户。
3. **深色模式优化**：进一步优化深色模式下的 UI 设计，提升用户夜间阅读体验。


### 贡献指南

欢迎对本项目提出改进建议或报告 Bug。您可以通过提交 Pull Request 或 Issue 参与项目开发。

### 许可证

本项目基于 MIT 许可证开源发布。
