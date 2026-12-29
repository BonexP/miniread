package com.i.miniread.network

import android.util.Log
import com.google.gson.annotations.SerializedName
import com.i.miniread.BuildConfig
import com.i.miniread.util.ServerUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface MinifluxApi {

    @GET("v1/feeds")
    suspend fun getFeeds(
        @Header("X-Auth-Token") authToken: String
    ): List<Feed>

    @GET("v1/categories")
    suspend fun getCategories(
        @Header("X-Auth-Token") authToken: String,
        @Query("counts") counts: Boolean = true
    ): List<Category>

    @POST("v1/feeds")
    suspend fun createFeed(
        @Header("X-Auth-Token") authToken: String,
        @Body feed: FeedCreationRequest
    ): Feed

    @DELETE("v1/feeds/{feedId}")
    suspend fun deleteFeed(
        @Header("X-Auth-Token") authToken: String,
        @Path("feedId") feedId: Int
    ): Response<Void?>

    @GET("v1/feeds/{feedId}/entries")
    suspend fun getFeedEntries(
        @Header("X-Auth-Token") authToken: String,
        @Path("feedId") feedId: Int,
        @Query("status") status: String?,
        @Query("order") order: String,
        @Query("direction") direction: String?,
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null,
    ): EntriesResponse

    @GET("v1/feeds/counters")
    suspend fun getFeedCounters(
        @Header("X-Auth-Token") authToken: String
    ): FeedCountersResponse

    data class FeedCountersResponse(
        val reads: Map<String, Int>,
        val unreads: Map<String, Int>
    )

    @GET("v1/entries/{entryId}")
    suspend fun getEntry(
        @Header("X-Auth-Token") authToken: String,
        @Path("entryId") entryId: Int
    ): Entry

    @PUT("v1/entries")
    suspend fun updateEntriesStatus(
        @Header("X-Auth-Token") authToken: String,
        @Body body: EntryAndStatus,
    ): Response<Void?>

    @PUT("v1/categories/{categoryID}/mark-all-as-read")
    suspend fun markCategoryAsRead(
        @Header("X-Auth-Token") authToken: String,
        @Path("categoryID") category: Int
    ): Response<Void?>

    @PUT("v1/feeds/{feedId}/mark-all-as-read")
    suspend fun markFeedAsRead(
        @Header("X-Auth-Token") authToken: String,
        @Path("feedId") feedId: Int
    ): Response<Void>

    @GET("v1/entries")
    suspend fun getEntries(
        @Header("X-Auth-Token") authToken: String,
        @Query("status") status: String? = "unread",
        @Query("category_id") categoryId: Int? = null,
        @Query("direction") direction: String? = "desc",
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null,
    ): EntriesResponse


    @GET("v1/entries")
    suspend fun getTodayEntries(
        @Header("X-Auth-Token") authToken: String,
        @Query("status") status: String? = "unread",
        @Query("direction") direction: String? = "desc",
        @Query("published_after") published_after: Long? = System.currentTimeMillis() / 1000 - 86400,
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null,
    ): EntriesResponse

    @PUT("v1/entries/{entryId}/bookmark")
    suspend fun toggleEntryBookMark(
        @Header("X-Auth-Token") authToken: String,
        @Path("entryId") entryId: Int
    ): Response<Void?>

    @GET("v1/categories/{categoryId}/feeds")
    suspend fun getCategoryFeeds(
        @Header("X-Auth-Token") authToken: String,
        @Path("categoryId") categoryId: Int,
    ): List<Feed>


}


data class EntryAndStatus
    (
    val entry_ids: List<Int>,
    val status: String = "unread"
)


// 创建 EntriesResponse 数据类以匹配新的 API 响应结构
data class EntriesResponse(
    val total: Int,
    val entries: List<Entry>
)

data class Feed(
    var id: Int,
    val title: String,
    val site_url: String,
    val feed_url: String,
    val category: Category,
    val disabled: Boolean,
    @SerializedName("unread_count") val unreadCount: Int = 0,
)


data class Entry(
    val id: Int,
    val title: String?,
    val url: String?,
    val content: String?,
    val published_at: String?,
    val status: String?,
    val feed_id: Int,
    val starred: Boolean,
    val feed: Feed
)

data class Category(
    val id: Int,
    val title: String,
    @SerializedName("feed_count") val feedCount: Int = 0,
    @SerializedName("total_unread") val unreadCount: Int = 0
)

data class FeedCreationRequest(
    val feed_url: String,
    val category_id: Int? = null
)

object RetrofitInstance {
    private const val TAG = "MinifluxApi"

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG)
            HttpLoggingInterceptor.Level.BASIC
        else
            HttpLoggingInterceptor.Level.NONE
    }

    private val httpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .build()

    // 调用点：启动时 MainContent 的单一 LaunchedEffect 与登录回调协程，@Volatile 仅作可见性保险
    @Volatile
    private var retrofit: Retrofit? = null

    @Volatile
    private var initializedBaseUrl: String? = null

    @Volatile
    private var cachedApi: MinifluxApi? = null

    /**
     * 幂等初始化：先经 [ServerUrl.normalize] 规范化（补尾斜杠 / 保留子路径 / 拒绝 userinfo、
     * query、fragment），规范化结果与上次相同且已构建过则直接返回，不重建 Retrofit / GsonConverterFactory。
     *
     * @throws IllegalArgumentException 地址无效（不是 http/https、host 非法、带 userinfo/query/fragment 等）
     */
    fun initialize(baseUrl: String) {
        val normalized = ServerUrl.normalize(baseUrl)
            ?: throw IllegalArgumentException(
                "Invalid base URL: expected an http(s) URL with a valid host and no userinfo, query or fragment"
            )
        if (retrofit != null && initializedBaseUrl == normalized) return
        // 只记录 host：不记录完整 URL（可能含 userinfo / query / 子路径）
        val host = normalized.toHttpUrlOrNull()?.host
        Log.d(TAG, "Initializing Retrofit (host=$host)")
        val created = Retrofit.Builder()
            .baseUrl(normalized)
            .client(httpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        retrofit = created
        cachedApi = created.create(MinifluxApi::class.java)
        initializedBaseUrl = normalized
    }

    val api: MinifluxApi
        get() = cachedApi
            ?: error("RetrofitInstance is not initialized. Call initialize(baseUrl) first.")

    init {
        Log.d(TAG, "RetrofitInstance initialized!")
    }
}
