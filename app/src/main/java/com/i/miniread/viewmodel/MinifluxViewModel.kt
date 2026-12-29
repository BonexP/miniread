package com.i.miniread.viewmodel

import android.app.Application
import android.util.Log
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.i.miniread.network.Category
import com.i.miniread.network.Entry
import com.i.miniread.network.EntryAndStatus
import com.i.miniread.network.Feed
import com.i.miniread.network.FeedCreationRequest
import com.i.miniread.network.RetrofitInstance
import com.i.miniread.util.DataStoreManager
import com.i.miniread.util.FeedSorter
import com.i.miniread.util.ScrollSnapshot
import com.i.miniread.util.TimeWindow
import kotlinx.coroutines.launch

class MinifluxViewModel(application: Application) : AndroidViewModel(application) {

    private val _authToken = MutableLiveData<String?>()
    val authToken: LiveData<String?> get() = _authToken

    private val _feeds = MutableLiveData<List<Feed>>()
    val feeds: LiveData<List<Feed>> get() = _feeds

    private val _entries = MutableLiveData<List<Entry>>()
    val entries: LiveData<List<Entry>> get() = _entries

    private val _categories = MutableLiveData<List<Category>>()
    val categories: LiveData<List<Category>> get() = _categories

    private val _articleError = MutableLiveData<Boolean>(false)
    val articleError: LiveData<Boolean> get() = _articleError

    private val _selectedEntry = MutableLiveData<Entry?>()
    val selectedEntry: LiveData<Entry?> get() = _selectedEntry

    private val _selectedEntryFeeds = MutableLiveData<List<Feed>>()
    val selectedEntryFeeds: LiveData<List<Feed>> get() = _selectedEntryFeeds

    private val _categoryUnreadCounts = MutableLiveData<Map<Int, Int>>()
    val categoryUnreadCounts: LiveData<Map<Int, Int>> get() = _categoryUnreadCounts

    private val _feedUnreadCounts = MutableLiveData<Map<Int, Int>>()
    val feedUnreadCounts: LiveData<Map<Int, Int>> get() = _feedUnreadCounts

    private val currentEntryList = mutableStateListOf<Entry>()

    // 条目列表请求令牌：仅主线程读写（viewModelScope 默认 Main.immediate 调度）。
    // 每次真实列表请求自增；响应回来时令牌不是最新值即视为过期并整份丢弃。
    private var entriesRequestSeq = 0L

    // 当前列表查询条件（供 loadMoreEntries 复用）与分页状态，仅主线程读写
    private var currentListQuery: (suspend (String, Int, Int) -> List<Entry>)? = null
    private var hasMorePages = true
    private var isLoadingMore = false

    // ===== 阅读进度（entryId -> 滚动快照）=====
    // 刻意使用普通 LinkedHashMap 而非 Compose 可观察容器：滚动是高频事件，
    // 可观察容器每帧 put 都会触发 ArticleDetailScreen 重组（连带 ArticleActionsBar
    // 与 AndroidView.update），在 E-Ink 上尤其糟。沿用 currentEntryList 的既有模式。
    // ⚠️ 所有读写均发生在主线程（WebView 回调 + Compose 事件），非线程安全，勿跨线程调用。
    private val readingPositions: LinkedHashMap<Int, ScrollSnapshot> =
        object : LinkedHashMap<Int, ScrollSnapshot>(16, 0.75f, true) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<Int, ScrollSnapshot>?
            ): Boolean = size > MAX_TRACKED_READING_POSITIONS
        }

    /**
     * 记录某篇文章的阅读位置；布局未就绪（内容高度或视口高度为 0）的快照直接丢弃，
     * 避免加载中的 0 值污染存储。
     */
    fun saveReadingPosition(entryId: Int, position: ScrollSnapshot) {
        if (position.contentHeight <= 0 || position.viewportHeight <= 0) return
        readingPositions[entryId] = position
    }

    /** 读取某篇文章保存的阅读位置；从未读过返回 null。 */
    fun getReadingPosition(entryId: Int): ScrollSnapshot? = readingPositions[entryId]

    companion object {
        /** 内存中最多保留多少篇文章的阅读位置，超出按 LRU 淘汰。 */
        private const val MAX_TRACKED_READING_POSITIONS = 50
        const val PAGE_SIZE = 50
    }

    /**
     * 零 RTT 打开文章：列表 Entry 已含完整 content 时先展示缓存，再后台刷新。
     * 缓存已显示时即使刷新失败也不会闪错误页（ArticleDetailScreen 仅在 selectedEntry 不匹配时显示错误）。
     */
    fun openEntry(entryId: Int) {
        currentEntryList.firstOrNull { it.id == entryId && !it.content.isNullOrBlank() }
            ?.let { _selectedEntry.postValue(it) }
        loadEntryById(entryId)
    }

    fun loadEntryById(entryId: Int) {
        _articleError.value = false
        viewModelScope.launch {
            try {
                val entry = RetrofitInstance.api.getEntry(_authToken.value ?: "", entryId)
                _selectedEntry.postValue(entry)
                _articleError.value = false
            } catch (e: Exception) {
                Log.e("MinifluxViewModel", "Error loading entry $entryId", e)
                _articleError.value = true
            }
        }
    }

    /**
     * 重新加载文章内容
     */
    fun reloadArticleContent(entryId: Int) {
        Log.d("MinifluxViewModel", "reloadArticleContent called for entry: $entryId")
        loadEntryById(entryId)
    }

    fun setAuthToken(token: String) {
        Log.d("MinifluxViewModel", "Auth token set")
        _authToken.value = token
    }

    fun markEntryAsRead(entryId: Int) {
        _authToken.value?.let { token ->
            Log.d("MinifluxViewModel", "Mark Entry Read")
            viewModelScope.launch {
                try {
                    val response = RetrofitInstance.api.updateEntriesStatus(
                        token, EntryAndStatus(
                            listOf(entryId), "read"
                        )
                    )
                    Log.d(
                        "MinifluxViewModel",
                        "Entry marked successfully: ${response.isSuccessful} "
                    )
                } catch (e: Exception) {
                    Log.e("MinifluxViewModel", "Error mark entry", e)
                }
            }
        } ?: Log.d("MinifluxViewModel", "No auth token available, cannot mark entry")
    }

    fun markEntryAsUnread(entryId: Int) {
        _authToken.value?.let { token ->
            Log.d("MinifluxViewModel", "Mark Entry Unread")
            viewModelScope.launch {
                try {
                    val response = RetrofitInstance.api.updateEntriesStatus(
                        token, EntryAndStatus(
                            listOf(entryId)
                        )
                    )
                    Log.d(
                        "MinifluxViewModel",
                        "Entry marked successfully: ${response.isSuccessful} "
                    )
                } catch (e: Exception) {
                    Log.e("MinifluxViewModel", "Error mark entry", e)
                }
            }
        } ?: Log.d("MinifluxViewModel", "No auth token available, cannot mark entry")
    }


    fun toggleStarred(entryId: Int, b: Boolean) {

        _authToken.value?.let { token ->
            Log.d("MinifluxViewModel", "Toggle entry mark")
            viewModelScope.launch {
                try {
                    val response = RetrofitInstance.api.toggleEntryBookMark(token, entryId)
                    Log.d(
                        "MinifluxViewModel",
                        "Toggle marked successfully: ${response.isSuccessful} "
                    )
                    if (response.isSuccessful) {
                        _selectedEntry.value?.let { current ->
                            if (current.id == entryId) _selectedEntry.postValue(current.copy(starred = b))
                        }
                        val index = currentEntryList.indexOfFirst { it.id == entryId }
                        if (index >= 0) {
                            currentEntryList[index] = currentEntryList[index].copy(starred = b)
                            _entries.postValue(currentEntryList.toList())
                        }
                    }
                } catch (e: Exception) {
                    Log.e("MinifluxViewModel", "Error mark entry", e)
                }
            }
        } ?: Log.d("MinifluxViewModel", "No auth token available, cannot mark entry")
    }

    fun fetchFeeds() {
        _authToken.value?.let { token ->
            Log.d("MinifluxViewModel", "Fetching feeds")
            viewModelScope.launch {
                try {
                    val response = RetrofitInstance.api.getFeeds(token)
                    Log.d("MinifluxViewModel", "Feeds fetched successfully: ${response.size} items")
                    _feeds.postValue(response)
                } catch (e: Exception) {
                    Log.e("MinifluxViewModel", "Error fetching feeds", e)
                    _feeds.postValue(emptyList())
                }
            }
        } ?: Log.d("MinifluxViewModel", "No auth token available, cannot fetch feeds")
    }



    fun fetchCategories() {
        _authToken.value?.let { token ->
            Log.d("MinifluxViewModel", "Fetching categories")
            viewModelScope.launch {
                try {
                    val response = RetrofitInstance.api.getCategories(token)
                    Log.d(
                        "MinifluxViewModel",
                        "Categories fetched successfully: ${response.size} items"
                    )
                    // 在MinifluxViewModel的fetchCategories()成功回调中添加
                    _categories.postValue(response)
//                    fetchUnreadEntryCountsByCategory() // 新增

                } catch (e: Exception) {
                    Log.e("MinifluxViewModel", "Error fetching categories", e)
                    _categories.postValue(emptyList())
                }
            }
        } ?: Log.d("MinifluxViewModel", "No auth token available, cannot fetch categories")
    }

    fun fetchEntries(status: String? = "unread", categoryId: Int? = null) {
        _authToken.value?.let { token ->
            Log.d(
                "MinifluxViewModel",
                "Fetching entries, status: $status, categoryId: $categoryId"
            )
            val query: suspend (String, Int, Int) -> List<Entry> = { t, limit, offset ->
                RetrofitInstance.api.getEntries(
                    t, status, categoryId, limit = limit, offset = offset
                ).entries
            }
            currentListQuery = query
            val requestId = ++entriesRequestSeq
            hasMorePages = true
            viewModelScope.launch {
                try {
                    val entries = query(token, PAGE_SIZE, 0)
                    Log.d(
                        "MinifluxViewModel",
                        "Entries fetched successfully: ${entries.size} items"
                    )
                    applyEntriesResult(requestId, entries)
                } catch (e: Exception) {
                    Log.d("MinifluxViewModel", "Response: ")
                    Log.e("MinifluxViewModel", "Error fetching entries", e)
                    applyEntriesResult(requestId, null)
                }
            }
        } ?: Log.d("MinifluxViewModel", "No auth token available, cannot fetch entries")
    }

    fun fetchEntries(
        feedId: Int,
        status: String? = "unread",
        order: String = "id",
        direction: String = "desc"
    ) {
        _authToken.value?.let { token ->
            Log.d(
                "MinifluxViewModel",
                "Fetching entries, status: $status"
            )
            val query: suspend (String, Int, Int) -> List<Entry> = { t, limit, offset ->
                RetrofitInstance.api.getFeedEntries(
                    t, feedId, status, order, direction, limit = limit, offset = offset
                ).entries
            }
            currentListQuery = query
            val requestId = ++entriesRequestSeq
            hasMorePages = true
            viewModelScope.launch {
                try {
                    val entries = query(token, PAGE_SIZE, 0)
//                    Log.d("MinifluxViewModel", "Response: $response")
                    Log.d(
                        "MinifluxViewModel",
                        "Entries fetched successfully: ${entries.size} items"
                    )
                    applyEntriesResult(requestId, entries)
                } catch (e: Exception) {
                    Log.d("MinifluxViewModel", "Response: ")
                    Log.e("MinifluxViewModel", "Error fetching entries", e)
                    applyEntriesResult(requestId, null)
                }
            }
        } ?: Log.d("MinifluxViewModel", "No auth token available, cannot fetch entries")
    }

    fun refreshEntries() {
        Log.d("refreshEntries", "refreshEntries: Using Default refreshEntries()!")
        fetchEntries()
    }

    fun refreshEntriesByFeed(feedId: Int) {
        Log.d("refreshEntriesByFeed", "refreshEntriesByFeed: using feedID $feedId")
        // 直接调用 fetchEntries，它内部已经使用了 viewModelScope.launch
        fetchEntries(feedId)
    }

    fun refreshEntriesByCategory(categoryId: Int) {
        Log.d("refreshEntriesByCategory", "refreshEntriesByCategory: using categoryId $categoryId")
        // 直接调用 fetchEntries，它内部已经使用了 viewModelScope.launch
        fetchEntries("unread", categoryId)
    }

    fun createFeed(feedUrl: String, categoryId: Int? = null) {
        _authToken.value?.let { token ->
            Log.d(
                "MinifluxViewModel",
                "Creating feed, feedUrl: $feedUrl, categoryId: $categoryId"
            )
            viewModelScope.launch {
                try {
                    val feedRequest =
                        FeedCreationRequest(feed_url = feedUrl, category_id = categoryId)
                    val response = RetrofitInstance.api.createFeed(token, feedRequest)
                    Log.d("MinifluxViewModel", "Feed created successfully: ${response.title}")
                    fetchFeeds() // Refresh the feed list after creation
                } catch (e: Exception) {
                    Log.e("MinifluxViewModel", "Error creating feed", e)
                }
            }
        } ?: Log.d("MinifluxViewModel", "No auth token available, cannot create feed")
    }

    fun deleteFeed(feedId: Int) {
        _authToken.value?.let { token ->
            Log.d("MinifluxViewModel", "Deleting feed, feedId: $feedId")
            viewModelScope.launch {
                try {
                    RetrofitInstance.api.deleteFeed(token, feedId)
                    Log.d("MinifluxViewModel", "Feed deleted successfully: feedId $feedId")
                    fetchFeeds() // Refresh the feed list after deletion
                } catch (e: Exception) {
                    Log.e("MinifluxViewModel", "Error deleting feed", e)
                }
            }
        }
    }

    fun fetchTodayEntries() {
        val status = "unread"
        _authToken.value?.let { token ->
            Log.d(
                "MinifluxViewModel",
                "Fetching today's entries, status: $status"
            )
            val publishedAfter = TimeWindow.publishedAfterForLast24h(System.currentTimeMillis())
            val query: suspend (String, Int, Int) -> List<Entry> = { t, limit, offset ->
                RetrofitInstance.api.getTodayEntries(
                    t, status = status, published_after = publishedAfter,
                    limit = limit, offset = offset
                ).entries
            }
            currentListQuery = query
            val requestId = ++entriesRequestSeq
            hasMorePages = true
            viewModelScope.launch {
                try {
                    Log.d("Time", "unixtimestamp before 24h is $publishedAfter")
                    val entries = query(token, PAGE_SIZE, 0)
//                    Log.d("MinifluxViewModel", "Response: $response")
                    Log.d(
                        "MinifluxViewModel",
                        "Entries fetched successfully: ${entries.size} items"
                    )
                    applyEntriesResult(requestId, entries)
                } catch (e: Exception) {
                    Log.d("MinifluxViewModel", "Response: ")
                    Log.e("MinifluxViewModel", "Error fetching entries", e)
                    applyEntriesResult(requestId, null)
                }
            }
        } ?: Log.d("MinifluxViewModel", "No auth token available, cannot fetch entries")
    }

    /** 列表触底加载下一页：复用当前查询条件，绝不清理既有列表；失败仅保留现有条目。 */
    fun loadMoreEntries() {
        val token = _authToken.value ?: return
        val query = currentListQuery ?: return
        if (isLoadingMore || !hasMorePages) return
        val listSeq = entriesRequestSeq
        val offset = currentEntryList.size
        isLoadingMore = true
        viewModelScope.launch {
            try {
                val entries = query(token, PAGE_SIZE, offset)
                if (listSeq != entriesRequestSeq) {
                    Log.d("MinifluxViewModel", "Dropping stale loadMore response: listSeq=$listSeq")
                    return@launch
                }
                if (entries.size < PAGE_SIZE) hasMorePages = false
                val existingIds = currentEntryList.mapTo(HashSet()) { it.id }
                val newEntries = entries.filter { it.id !in existingIds }
                if (newEntries.isNotEmpty()) {
                    currentEntryList.addAll(newEntries)
                    _entries.postValue(currentEntryList.toList())
                }
            } catch (e: Exception) {
                Log.e("MinifluxViewModel", "Error loading more entries", e)
            } finally {
                isLoadingMore = false
            }
        }
    }

    fun markCategoryAsRead(id: Int) {
        _authToken.value?.let { token ->
            Log.d("MinifluxViewModel", "Mark Entry Read")
            viewModelScope.launch {
                try {
                    val response = RetrofitInstance.api.markCategoryAsRead(
                        token, id
                    )
                    Log.d(
                        "MinifluxViewModel",
                        "Category marked successfully: ${response.isSuccessful} "
                    )
                    if (response.isSuccessful) {
                        fetchCategoriesUnreadCount()
                    } else {
                        Log.e(
                            "MinifluxViewModel",
                            "Error mark Category: HTTP ${response.code()}"
                        )
                    }
                } catch (e: Exception) {
                    Log.e("MinifluxViewModel", "Error mark Category", e)
                }
            }
        } ?: Log.d("MinifluxViewModel", "No auth token available, cannot mark Category as read")
    }

    fun fetchCategoriesUnreadCount() {
        _authToken.value?.let { token ->
            Log.d("MinifluxViewModel", "Fetching unread entry counts by category")
            viewModelScope.launch {
                try {
                    val categories = RetrofitInstance.api.getCategories(token)
                    val unreadCounts = mutableMapOf<Int, Int>()
                    Log.d("MinifluxViewModel", "getCategoriesUnreadCount: ")
                    for (category in categories) {
//                        val response = RetrofitInstance.api.getEntries(token, status = "unread", categoryId = category.id)
                        val categoryUnreadCount= category.unreadCount
//                        Log.d("MinifluxViewModel", "Entries fetched successfully: ${response.entries.size} items")
                        Log.d("MinifluxViewModel", "Category id: ${category.id} have $categoryUnreadCount unread items")
//                        Log.d("MinifluxViewModel", "Fetched entries: ${response.entries}")
                        unreadCounts[category.id] = categoryUnreadCount ?: 0
                    }

                    // 分类与未读计数来自同一次 getCategories 响应，一并发布：
                    // 顶栏刷新 / 进入分类页只调本方法即可同时更新列表与计数
                    _categories.postValue(categories)
                    _categoryUnreadCounts.postValue(unreadCounts)
                } catch (e: Exception) {
                    Log.e("MinifluxViewModel", "Error fetching unread entry counts by category", e)
                    _categoryUnreadCounts.postValue(emptyMap())
                }
            }
        } ?: Log.d("MinifluxViewModel", "No auth token available, cannot fetch unread entry counts by category")
    }

    fun fetchFeedsUnreadCount() {
        _authToken.value?.let { token ->
            Log.d("MinifluxViewModel", "Fetching unread entry counts by feed")
            viewModelScope.launch {
                try {
                    val unreadCounterList = RetrofitInstance.api.getFeedCounters(token).unreads
                    val unreadCounts = mutableMapOf<Int, Int>()

                    Log.d("MinifluxViewModel", "getFeedsUnreadCount: unreadCounterList: $unreadCounterList")

                    for ((feedIdStr, count) in unreadCounterList) {
                        val feedId = feedIdStr.toInt()
                        unreadCounts[feedId] = count
                        Log.d("MinifluxViewModel", "Feed id: $feedId have $count unread items")
                    }

                    Log.d("MinifluxViewModel", "unreadCounts: $unreadCounts")
                    _feedUnreadCounts.postValue(unreadCounts)
                } catch (e: Exception) {
                    Log.e("MinifluxViewModel", "Error fetching unread entry counts by feed", e)
                    // 失败保留上次计数；不发空 Map，避免 UI 误判“全部已读”
                }
            }
        } ?: Log.d("MinifluxViewModel", "No auth token available, cannot fetch unread entry counts by feed")
    }
    fun fetchCategoryFeeds(categoryId: Int){
        _authToken.value?.let { token ->
            Log.d("MinifluxViewModel", "Fetching category $categoryId feeds")
            viewModelScope.launch {
                try {
                    val response = RetrofitInstance.api.getCategoryFeeds(categoryId = categoryId, authToken = token)
                    Log.d("MinifluxViewModel", "Feeds category $categoryId fetched successfully: ${response.size} items")
                    _selectedEntryFeeds.postValue(response)
                } catch (e: Exception) {
                    Log.e("MinifluxViewModel", "Error fetching feeds", e)
                    _selectedEntryFeeds.postValue(emptyList())
                }
            }
        } ?: Log.d("MinifluxViewModel", "No auth token available, cannot fetch feeds")

    }

    fun markFeedAsRead(feedid: Int) {
        _authToken.value?.let { token ->
            Log.d("MinifluxViewModel", "Mark feed as  Read")
            viewModelScope.launch {
                try {
                    val response = RetrofitInstance.api.markFeedAsRead(
                        token, feedid
                    )
                    Log.d(
                        "MinifluxViewModel",
                        "Mark feed as read successfully: ${response.code()==204} "
                    )
                    if (response.isSuccessful) {
                        fetchFeedsUnreadCount()
                    } else {
                        Log.e(
                            "MinifluxViewModel",
                            "Error mark feed as read: HTTP ${response.code()}"
                        )
                    }
                } catch (e: Exception) {
                    Log.e("MinifluxViewModel", "Error mark feed as read", e)
                }
            }
        } ?: Log.d("MinifluxViewModel", "No auth token available, cannot mark entry")
    }


    /**
     * 条目列表的唯一写入点：真实列表 fetch（按分类 / 按 feed / 今日）的成功与失败都经这里
     * 同步更新 currentEntryList（翻篇导航用）并发布 _entries（UI 用）。
     * - requestId 已过期（已有更新的列表请求发出）→ 整份丢弃，不覆盖新列表；
     * - entries 为 null 表示失败：仅当仍是当前请求时才清空列表。
     */
    private fun applyEntriesResult(requestId: Long, entries: List<Entry>?) {
        if (requestId != entriesRequestSeq) {
            Log.d("MinifluxViewModel", "Dropping stale entries response: requestId=$requestId, latest=$entriesRequestSeq")
            return
        }
        currentEntryList.clear()
        if (entries != null) {
            currentEntryList.addAll(entries)
        }
        Log.d("MinifluxViewModel", "applyEntriesResult: success=${entries != null}, now list is ${currentEntryList.map { it.id }}")
        _entries.postValue(entries ?: emptyList())
    }

    // MinifluxViewModel.kt
    fun navigateToPreviousEntry(currentId: Int): Int? {
        Log.d("navigateToPreviousEntry", "navigateToPreviousEntry: Func call!")
        Log.d("navigateToPreviousEntry", "Set current list: now list is ${currentEntryList.map { it.id }};and whether list null is ${currentEntryList.isEmpty()}")
        if (currentEntryList.isEmpty()) return null

        Log.d("Navigation", "Current ID: $currentId (Type: ${currentId::class.java.simpleName})")

        val currentIndex = currentEntryList.indexOfFirst { it.id == currentId }

        Log.d("Navigation", "navigateToPreviousEntry: now var currentIndex is $currentIndex")
        return when {
            currentIndex == -1 -> null
            currentIndex > 0 -> {
                val target = currentEntryList[currentIndex - 1]
                if (!target.content.isNullOrBlank()) _selectedEntry.postValue(target)
                Log.d("Navigation", "Returning prevId: ${target.id}")
                target.id
            }
            else -> null
        }.also {
            if (it == null) Log.w("Navigation", "Invalid previous entry")
        }

    }

    fun navigateToNextEntry(currentId: Int): Int? {
        Log.d("navigateToNextEntry", "navigateToNextEntry: Func call!")
        Log.d("navigateToNextEntry", "Set current list: now list is ${currentEntryList.map { it.id }};and whether list null is ${currentEntryList.isEmpty()}")
        if (currentEntryList.isEmpty()) return null

        Log.d("Navigation", "Current ID: $currentId (Type: ${currentId::class.java.simpleName})")

        val currentIndex = currentEntryList.indexOfFirst { it.id == currentId }

        Log.d("Navigation", "navigateToNextEntry: now var currentIndex is $currentIndex")
        return when {
            currentIndex == -1 -> null
            currentIndex < currentEntryList.lastIndex -> {
                val target = currentEntryList[currentIndex + 1]
                if (!target.content.isNullOrBlank()) _selectedEntry.postValue(target)
                Log.d("Navigation", "Returning nextId: ${target.id}")
                target.id
            }
            else -> null
        }.also { if (it == null) Log.w("Navigation", "Invalid next entry") }
    }

    // 保存 Feed 的自定义排序
    fun saveFeedOrder(feedList: List<Feed>) {
        viewModelScope.launch {
            try {
                // 转换为 Map<FeedId, OrderIndex>
                val feedOrderMap = feedList.mapIndexed { index, feed ->
                    feed.id to index
                }.toMap()
                DataStoreManager.saveFeedOrder(feedOrderMap)
                Log.d("MinifluxViewModel", "Feed order saved successfully to DataStore")
            } catch (e: Exception) {
                Log.e("MinifluxViewModel", "Error saving feed order", e)
            }
        }
    }

    // 加载自定义排序的 Feeds
    suspend fun loadCustomFeedOrder(feeds: List<Feed>): List<Feed> {
        return try {
            val feedOrderMap = DataStoreManager.getFeedOrder()
            // 排序逻辑已抽取为纯函数 FeedSorter.sort（行为与原先完全一致），便于单元测试
            FeedSorter.sort(feeds, feedOrderMap, idOf = { it.id }, titleOf = { it.title })
        } catch (e: Exception) {
            Log.e("MinifluxViewModel", "Error loading feed order", e)
            feeds.sortedBy { it.title }
        }
    }
}
