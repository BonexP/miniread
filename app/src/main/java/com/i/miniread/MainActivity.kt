package com.i.miniread

import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.i.miniread.network.RetrofitInstance
import com.i.miniread.ui.ArticleDetailScreen
import com.i.miniread.ui.CategoryListScreen
import com.i.miniread.ui.EntryListScreen
import com.i.miniread.ui.FeedListScreen
import com.i.miniread.ui.HiddenSettingsScreen
import com.i.miniread.ui.LoginScreen
import com.i.miniread.ui.SettingsHelpScreen
import com.i.miniread.ui.SubFeedScreen
import com.i.miniread.ui.TodayEntryListScreen
import com.i.miniread.ui.adaptive.AdaptiveLayoutHelper
import com.i.miniread.ui.adaptive.AppNavigationRail
import com.i.miniread.ui.theme.MinireadTheme
import com.i.miniread.util.DataStoreManager
import com.i.miniread.util.InterceptionRuntime
import com.i.miniread.util.ServerUrl
import com.i.miniread.viewmodel.MinifluxViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val viewModel: MinifluxViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            DataStoreManager.init(this) // 初始化 DataStore
            Log.d("MainActivity", "DataStoreManager initialized successfully")
        } catch (e: Exception) {
            Log.e("MainActivity", "Error initializing DataStoreManager", e)
        }

        setContent {
            MinireadTheme {
                MainContent(viewModel = viewModel)
            }
        }
    }

    /**
     * 处理按键事件 - E-Ink 版本专用功能
     * 
     * ⚠️ 注意事项：
     * - 此功能仅在 E-Ink 版本中启用
     * - 需要文章阅读页通过 setActiveWebView 登记 WebView
     * - 若未登记 WebView，音量键将保持默认行为
     * - 建议在设置中提供开关选项让用户选择是否启用此功能
     * 
     * 实现细节：
     * - 音量上键：向上滚动 500px
     * - 音量下键：向下滚动 800px（考虑阅读习惯，向下滚动距离更大）
     * - 其他按键：保持默认行为
     */
    @Volatile
    private var activeWebView: WebView? = null

    /**
     * 由文章阅读页在 WebView 创建时登记、销毁时传 null 清理。
     * 音量键翻页依赖此显式登记，替代原先在 Compose 宿主下恒为 null 的 currentFocus 判断。
     */
    fun setActiveWebView(webView: WebView?) {
        activeWebView = webView
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        // 仅在 E-Ink 版本启用音量键翻页；只处理首次按下，忽略长按重复事件
        if (BuildConfig.IS_EINK &&
            event?.action == KeyEvent.ACTION_DOWN &&
            event.repeatCount == 0
        ) {
            val webView = activeWebView
            if (webView != null) {
                when (keyCode) {
                    KeyEvent.KEYCODE_VOLUME_UP -> {
                        webView.scrollBy(0, -500)
                        return true
                    }
                    KeyEvent.KEYCODE_VOLUME_DOWN -> {
                        webView.scrollBy(0, 800)
                        return true
                    }
                }
            }
        }
        // WebView 未登记或非 E-Ink 版本：保持系统默认（音量）行为
        return super.onKeyDown(keyCode, event)
    }
}

sealed class Screen(val route: String, @StringRes val labelRes: Int) {
    data object Feeds : Screen("feeds", R.string.nav_feeds)
    data object Categories : Screen("categories", R.string.nav_categories)
    data object EntryList : Screen("entryList", R.string.nav_entry_list)
    data object ArticleDetail : Screen("articleDetail", R.string.nav_article_detail)
    data object TodayEntryList : Screen("todayEntryList", R.string.nav_today)
    data object SubFeedScreen : Screen("subFeed", R.string.nav_sub_feed)
    data object HiddenSettings : Screen("hiddenSettings", R.string.nav_hidden_settings)
    data object SettingsHelp : Screen("settingsHelp", R.string.nav_settings_help)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun MainContent(viewModel: MinifluxViewModel) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // Activity 已声明 configChanges（见 AndroidManifest.xml），旋转/分屏/深色切换不再重建
    // Activity，windowSizeClass 不能只在 onCreate 算一次。calculateWindowSizeClass 本身是
    // @Composable，内部以 LocalConfiguration 为信号重算，可保持手机横屏等场景下
    // 底部栏 ↔ NavigationRail 的自适应切换。
    val windowSizeClass = calculateWindowSizeClass(context as Activity).widthSizeClass
    val unlockedMsg = stringResource(R.string.settings_hidden_unlocked)

    // null = 正在读取本地存储（不渲染登录页，避免闪屏）；true/false = 已确定登录态
    var isLoggedIn by remember { mutableStateOf<Boolean?>(null) }

    // 隐藏入口：连续点击顶栏标题 7 次解锁高级设置页
    var titleTapCount by remember { mutableStateOf(0) }
    var lastTapAt by remember { mutableStateOf(0L) }

    // 阅读排版面板显隐（issue #19 v2）：状态提升到 MainContent，Aa 入口在全局顶栏，
    // 面板由 ArticleDetailScreen 以「覆盖式浮层」呈现（四形态统一锚定右上角 TopEnd），
    // 挂在正文 Box 尾兄弟节点、遮挡但不挤压 WebView（§8 坑 12/13/15）。
    // 用 rememberSaveable：旋转 / 配置变化后仍保持展开态（§8 坑 17 同款）。
    var showTypographyPanel by rememberSaveable { mutableStateOf(false) }

    // 启动时唯一一次读取本地存储并初始化 Retrofit（onCreate 不再并行做同样的事，
    // 避免双重初始化竞态；本 Effect 取代了原先的组合体每帧 RetrofitInstance.initialize）。
    LaunchedEffect(Unit) {
        try {
            // 本地 IO 全部留在 Dispatchers.IO：token 与 baseUrl 并行读，
            // SecureTokenStore 首次 MasterKey / EncryptedSharedPreferences 初始化随之离开主线程；
            // baseUrl 一落地即 normalize + RetrofitInstance.initialize，token 就绪后立刻回 Main
            // 发起 fetchFeeds / fetchCategories，尽早让首个内容 RTT 出发。
            // 拦截快照在迁移写回之后于 IO 并行加载并 await 完再翻转 isLoggedIn：
            // 已登录首帧（含文章页）必能看到规范化后的 baseUrl 与完整配置快照。
            val token = withContext(Dispatchers.IO) {
                val tokenDeferred = async { DataStoreManager.getApiToken() }
                val savedBaseUrl = DataStoreManager.getBaseUrl()
                val normalized = ServerUrl.normalize(savedBaseUrl)
                // 迁移：旧版本可能存了未规范化（无尾斜杠等）的地址，写回规范化值
                if (normalized != null && normalized != savedBaseUrl) {
                    runCatching { DataStoreManager.setBaseUrl(normalized) }
                        .onFailure { Log.e("MainActivity", "Failed to migrate saved base URL", it) }
                }
                val initOk = normalized != null &&
                    runCatching { RetrofitInstance.initialize(normalized) }
                        .onFailure {
                            Log.e("MainActivity", "Error initializing API from saved base URL", it)
                        }.isSuccess
                if (normalized == null && savedBaseUrl.isNotEmpty()) {
                    Log.w("MainActivity", "Saved base URL is invalid; falling back to login")
                }
                val interceptionDeferred = async {
                    runCatching { InterceptionRuntime.load() }
                        .onFailure { Log.e("MainActivity", "Error loading interception runtime", it) }
                }
                val savedToken = tokenDeferred.await()
                interceptionDeferred.await()
                if (initOk && savedToken.isNotEmpty()) savedToken else null
            }
            if (token != null) {
                viewModel.setAuthToken(token)
                viewModel.fetchFeeds()
                viewModel.fetchCategories()
            }
            isLoggedIn = token != null
        } catch (e: Exception) {
            Log.e("MainActivity", "Error loading saved credentials", e)
            isLoggedIn = false
        }
    }

    if (isLoggedIn == null) {
        // 正在读存储：保持空白，不渲染登录页
    } else if (!isLoggedIn!!) {
        LoginScreen(viewModel = viewModel) { url, token ->
            scope.launch {
                val normalized = ServerUrl.normalize(url)
                if (normalized == null || token.isEmpty()) {
                    Log.e("MainActivity", "Login rejected: invalid server URL or empty token")
                    return@launch
                }
                // 落盘 + 构建 Retrofit 全部成功后才切换登录态；失败只记日志并留在登录页
                // 写盘（含 EncryptedSharedPreferences.commit）与快照刷新全在 IO，完成后回 Main
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        DataStoreManager.setBaseUrl(normalized)
                        DataStoreManager.setApiToken(token)
                        RetrofitInstance.initialize(normalized)
                        // baseUrl 变更后刷新定向拦截运行时快照
                        InterceptionRuntime.refreshBaseUrl()
                    }.onFailure {
                        Log.e("MainActivity", "Login failed: could not persist credentials", it)
                    }.isSuccess
                }
                if (ok) {
                    viewModel.setAuthToken(token)
                    viewModel.fetchFeeds()
                    viewModel.fetchCategories()
                    isLoggedIn = true
                }
            }
        }
    } else {
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route

        // 判断是否是 ArticleDetailScreen 的路由
        val shouldShowBottomBar = currentRoute?.startsWith(Screen.ArticleDetail.route) == false &&
            currentRoute?.startsWith(Screen.HiddenSettings.route) == false &&
            currentRoute?.startsWith(Screen.SettingsHelp.route) == false

        // 隐藏设置页与帮助页自带 AppBar，主顶栏必须让位，否则会出现上下两条 AppBar。
        // 首帧 currentRoute 为 null 时默认显示，避免闪一下无顶栏。
        val shouldShowTopBar = currentRoute?.let {
            !it.startsWith(Screen.HiddenSettings.route) &&
                !it.startsWith(Screen.SettingsHelp.route)
        } ?: true

        // Aa 排版入口只在阅读页显示（顶栏是全路由共享的全局 AppBar）
        val isArticleDetail = currentRoute?.startsWith(Screen.ArticleDetail.route) == true

        // 判断是否应该使用侧边导航栏（平板横屏模式）
        val useNavigationRail = AdaptiveLayoutHelper.shouldUseNavigationRail(windowSizeClass)

        LaunchedEffect(windowSizeClass) {
            Log.d("MainActivity", "WindowSizeClass changed: $windowSizeClass")
            Log.d("MainActivity", "Should use NavigationRail: $useNavigationRail")
        }

        Scaffold(
            topBar = {
                // 隐藏设置页 / 帮助页自带 AppBar，主顶栏让位（见 shouldShowTopBar）
                if (shouldShowTopBar) CenterAlignedTopAppBar(
                    title = {
                        Text(
                            stringResource(id = R.string.app_name),
                            // E-Ink 版本使用更小的字体
                            style = if (BuildConfig.IS_EINK)
                                androidx.compose.material3.MaterialTheme.typography.titleMedium
                            else
                                androidx.compose.material3.MaterialTheme.typography.titleLarge,
                            // 隐藏入口：连续点击 7 次解锁高级设置（indication=null 去掉水波纹）
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                val now = System.currentTimeMillis()
                                if (now - lastTapAt > 600L) {
                                    titleTapCount = 1
                                } else {
                                    titleTapCount += 1
                                }
                                lastTapAt = now
                                if (titleTapCount >= 7) {
                                    titleTapCount = 0
                                    Toast.makeText(
                                        context,
                                        unlockedMsg,
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    navController.navigate(Screen.HiddenSettings.route) {
                                        launchSingleTop = true
                                    }
                                }
                            }
                        )
                    },
                    actions = {
                        // 阅读排版入口（issue #19 v2）：与刷新同一栏，仅阅读页显示。
                        // 面板是覆盖式浮层（统一锚定右上角 TopEnd），叠在正文上而非挤走正文。
                        if (isArticleDetail) {
                            val typographyOpenDesc = stringResource(R.string.reader_typography_open)
                            IconButton(
                                onClick = { showTypographyPanel = !showTypographyPanel },
                                modifier = Modifier.semantics {
                                    contentDescription = typographyOpenDesc
                                }
                            ) {
                                Text(
                                    text = stringResource(R.string.reader_typography_aa),
                                    style = if (BuildConfig.IS_EINK)
                                        androidx.compose.material3.MaterialTheme.typography.titleSmall
                                    else
                                        androidx.compose.material3.MaterialTheme.typography.titleMedium,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                )
                            }
                        }
                        IconButton(onClick = {
                            Log.d(
                                "IconButton",
                                "Refresh button clicked, current route: $currentRoute"
                            )

                            // 根据当前路由执行不同的刷新逻辑
                            when {
                                // Today 页面：刷新今日条目
                                currentRoute?.startsWith(Screen.TodayEntryList.route) == true -> {
                                    Log.d("RefreshAction", "Refreshing Today entries")
                                    viewModel.fetchTodayEntries()
                                }

                                // Feeds 页面：刷新订阅源列表和未读计数
                                currentRoute?.startsWith(Screen.Feeds.route) == true -> {
                                    Log.d("RefreshAction", "Refreshing Feeds")
                                    viewModel.fetchFeeds()
                                    viewModel.fetchFeedsUnreadCount()
                                }

                                // Categories 页面：刷新分类列表和未读计数
                                currentRoute?.startsWith(Screen.Categories.route) == true -> {
                                    Log.d("RefreshAction", "Refreshing Categories")
                                    // fetchCategoriesUnreadCount 内部会调用 getCategories，
                                    // 所以只调用这一个方法即可同时获取分类和未读计数
                                    viewModel.fetchCategoriesUnreadCount()
                                    viewModel.fetchFeedsUnreadCount()
                                }

                                // SubFeed 页面（分类下的订阅源）：刷新该分类的订阅源
                                currentRoute?.startsWith(Screen.SubFeedScreen.route) == true -> {
                                    val categoryId =
                                        navBackStackEntry?.arguments?.getInt("categoryId")
                                    Log.d(
                                        "RefreshAction",
                                        "Refreshing SubFeed for category: $categoryId"
                                    )
                                    categoryId?.let {
                                        viewModel.fetchCategoryFeeds(it)
                                        viewModel.fetchFeedsUnreadCount()
                                    }
                                }

                                // EntryList 页面：根据 feedId 或 categoryId 刷新条目列表
                                currentRoute?.startsWith(Screen.EntryList.route) == true -> {
                                    val feedId = navBackStackEntry?.arguments?.getString("feedId")
                                        ?.toIntOrNull()
                                    val categoryId =
                                        navBackStackEntry?.arguments?.getString("categoryId")
                                            ?.toIntOrNull()

                                    when {
                                        feedId != null -> {
                                            Log.d(
                                                "RefreshAction",
                                                "Refreshing entries for feed: $feedId"
                                            )
                                            viewModel.refreshEntriesByFeed(feedId)
                                        }

                                        categoryId != null -> {
                                            Log.d(
                                                "RefreshAction",
                                                "Refreshing entries for category: $categoryId"
                                            )
                                            viewModel.refreshEntriesByCategory(categoryId)
                                        }

                                        else -> {
                                            Log.d("RefreshAction", "Refreshing default entries")
                                            viewModel.refreshEntries()
                                        }
                                    }
                                }

                                // ArticleDetail 页面：重新加载文章内容
                                currentRoute?.startsWith(Screen.ArticleDetail.route) == true -> {
                                    val entryId = navBackStackEntry?.arguments?.getInt("entryId")
                                    Log.d("RefreshAction", "Refreshing article: $entryId")
                                    entryId?.let {
                                        viewModel.reloadArticleContent(it)
                                        // TODO: 可以考虑添加以下功能：
                                        // - 清除 WebView 缓存
                                        // - 显示刷新加载动画
                                        // - 刷新后滚动到顶部
                                    }
                                }

                                // 默认情况：不执行任何操作
                                else -> {
                                    Log.d(
                                        "RefreshAction",
                                        "No refresh action for route: $currentRoute"
                                    )
                                }
                            }
                        }) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.action_refresh),
                                // E-Ink 版本使用更小的图标
                                modifier = if (BuildConfig.IS_EINK)
                                    Modifier.size(18.dp)
                                else
                                    Modifier
                            )
                        }
                    },
                    // E-Ink 版本使用更小的高度
                    modifier = if (BuildConfig.IS_EINK)
                        Modifier.height(40.dp)
                    else
                        Modifier
                )
            },
            bottomBar = {
                // 只在手机模式下显示底部导航栏
                if (shouldShowBottomBar && !useNavigationRail) {
                    BottomNavigationBar(navController = navController)
                }
            },
            // 顶栏隐藏时必须清空主 Scaffold 的 inset，否则内层 Scaffold 会二次消费状态栏高度，
            // 在标题上方多出一条状态栏高度的空白。
            contentWindowInsets = if (shouldShowTopBar) {
                ScaffoldDefaults.contentWindowInsets
            } else {
                WindowInsets(0)
            }
        ) { innerPadding ->
            // 单一 NavHost：调用位置恒定为 Row → Surface → NavHost，if 只切换 AppNavigationRail；
            // 旋转导致 useNavigationRail 翻转时 NavHost 的组合位置不变，内容子树（含阅读页
            // WebView）不被重建 —— 页面不重新加载，滚动位置由 WebView 原生保留（严格同一段文字）。
            // ⚠️ 不要改回 if/else 两份 NavHost —— 那会让每次旋转都重建整个内容子树。
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useNavigationRail) {
                    AppNavigationRail(navController = navController)
                }
                Surface(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = Screen.TodayEntryList.route
                    ) {
                        composable(Screen.Feeds.route) {
                            FeedListScreen(viewModel) { feedId ->
                                navController.navigate(Screen.EntryList.route + "?feedId=$feedId")
                            }
                        }
                        composable(Screen.Categories.route) {
                            CategoryListScreen(viewModel = viewModel, { categoryId ->
                                navController.navigate(Screen.EntryList.route + "?categoryId=$categoryId")
                            }, { categoryId ->
                                navController.navigate(Screen.SubFeedScreen.route + "?categoryId=$categoryId")
                            })
                        }
                        composable(
                            route = Screen.EntryList.route + "?feedId={feedId}&categoryId={categoryId}",
                            arguments = listOf(
                                navArgument("feedId") {
                                    type = NavType.StringType; nullable = true
                                },
                                navArgument("categoryId") {
                                    type = NavType.StringType; nullable = true
                                }
                            )) { backStackEntry ->
                             val feedId =
                                backStackEntry.arguments?.getString("feedId")?.toIntOrNull()
                            val categoryId =
                                backStackEntry.arguments?.getString("categoryId")?.toIntOrNull()
                            EntryListScreen(viewModel, navController, feedId, categoryId)
                        }
                        composable(
                            route = Screen.ArticleDetail.route + "?entryId={entryId}",
                            arguments = listOf(navArgument("entryId") { type = NavType.IntType })
                        ) { backStackEntry ->
                            val entryId = backStackEntry.arguments?.getInt("entryId")
                            if (entryId != null) {
                                ArticleDetailScreen(
                                    viewModel = viewModel,
                                    entryId = entryId,
                                    navController = navController,
                                    showTypographyPanel = showTypographyPanel,
                                    onCloseTypographyPanel = { showTypographyPanel = false }
                                )
                            } else {
                                Log.d("MainActivity", "MainContent: Error while getting entryId")
                            }
                        }
                        composable(Screen.TodayEntryList.route) {
                            TodayEntryListScreen(viewModel, navController)
                        }
                        composable(Screen.HiddenSettings.route) {
                            HiddenSettingsScreen(navController, viewModel)
                        }
                        composable(
                            route = Screen.SettingsHelp.route + "?section={section}",
                            arguments = listOf(
                                navArgument("section") {
                                    type = NavType.StringType
                                    // 必须给默认值：不带参数进入时 getString 才是 ""，而不是崩在参数校验
                                    defaultValue = ""
                                }
                            )
                        ) { backStackEntry ->
                            SettingsHelpScreen(
                                navController = navController,
                                sectionId = backStackEntry.arguments?.getString("section").orEmpty()
                            )
                        }
                        composable(
                            route = "subFeed?categoryId={categoryId}",
                            arguments = listOf(navArgument("categoryId") { type = NavType.IntType })
                        ) { backStackEntry ->
                            val categoryId = backStackEntry.arguments?.getInt("categoryId")
                            categoryId?.let {
                                SubFeedScreen(
                                    viewModel = viewModel,
                                    categoryId = it,
                                    onFeedSelected = { feedId ->
                                        navController.navigate(Screen.EntryList.route + "?feedId=$feedId")
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 底部导航栏
 *
 * E-Ink 版本优化：
 * - 减小高度（48dp vs 80dp）
 * - 移除文本标签以减少刷新区域和视觉复杂度
 * - 使用更小的图标
 * - 使用纯白背景避免残影
 */
@Composable
fun BottomNavigationBar(navController: NavController) {
    NavigationBar(
        // E-Ink 版本使用更小的高度
        modifier = if (BuildConfig.IS_EINK)
            Modifier.height(48.dp)
        else
            Modifier,
        // E-Ink 版本使用纯白背景
        containerColor = if (BuildConfig.IS_EINK)
            androidx.compose.ui.graphics.Color.White
        else
            androidx.compose.material3.MaterialTheme.colorScheme.surface
    ) {
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route

        val screens = listOf(Screen.Feeds, Screen.TodayEntryList, Screen.Categories)

        screens.forEach { screen ->
            NavigationBarItem(
                // E-Ink 版本移除文本标签以节省空间和减少刷新
                label = if (BuildConfig.IS_EINK) null else {
                    { Text(stringResource(screen.labelRes)) }
                },
                selected = currentRoute == screen.route,
                onClick = {
                    navController.navigate(screen.route) {
                        popUpTo(navController.graph.startDestinationId) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = {
                    // Choose icon
                    val iconVector = when(screen) {
                            Screen.Feeds -> Icons.Default.Menu
                            Screen.TodayEntryList -> Icons.Default.DateRange
                            Screen.Categories -> Icons.Default.Menu
                            else -> Icons.Default.Menu
                    }

                    Icon(
                        imageVector = iconVector,
                        contentDescription = stringResource(screen.labelRes),
                        // E-Ink 版本使用更小的图标
                        modifier = if (BuildConfig.IS_EINK)
                            Modifier.size(20.dp)
                        else
                            Modifier,
                        // E-Ink 版本使用黑白对比
                        tint = if (BuildConfig.IS_EINK) {
                            if (currentRoute == screen.route)
                                androidx.compose.ui.graphics.Color.Black
                            else
                                androidx.compose.ui.graphics.Color.DarkGray
                        } else {
                            androidx.compose.material3.LocalContentColor.current
                        }
                    )
                }
            )
        }
    }
}
