package com.i.miniread.util

import com.i.miniread.network.Category
import com.i.miniread.network.Entry
import com.i.miniread.network.Feed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** EntryPagination.mergePage 纯 JVM 单测：去重追加与 hasMore 判据。 */
class EntryPaginationTest {

    private fun entry(id: Int) = Entry(
        id = id,
        title = "Title $id",
        url = null,
        content = null,
        published_at = null,
        status = "unread",
        feed_id = 1,
        starred = false,
        feed = Feed(1, "Feed", "", "", Category(1, "Cat"), false)
    )

    private fun ids(list: List<Entry>) = list.map { it.id }

    @Test
    fun firstAppend_deduplicatesAndKeepsOrder() {
        val (merged, hasMore) = EntryPagination.mergePage(
            listOf(entry(1), entry(2)), listOf(entry(2), entry(3)), pageSize = 2
        )
        assertEquals(listOf(1, 2, 3), ids(merged))
        assertTrue(hasMore)
    }

    @Test
    fun duplicateIds_areFiltered() {
        val (merged, hasMore) = EntryPagination.mergePage(
            listOf(entry(1), entry(2)), listOf(entry(1), entry(2)), pageSize = 2
        )
        assertEquals(listOf(1, 2), ids(merged))
        assertTrue(hasMore)
    }

    @Test
    fun shortLastPage_hasMoreFalse() {
        val (merged, hasMore) = EntryPagination.mergePage(
            listOf(entry(1)), listOf(entry(2), entry(3)), pageSize = 5
        )
        assertEquals(listOf(1, 2, 3), ids(merged))
        assertFalse(hasMore)
    }

    @Test
    fun fullPage_hasMoreTrue() {
        val (_, hasMore) = EntryPagination.mergePage(
            emptyList(), listOf(entry(1), entry(2), entry(3)), pageSize = 3
        )
        assertTrue(hasMore)
    }

    @Test
    fun emptyPage_hasMoreFalse() {
        val (merged, hasMore) = EntryPagination.mergePage(
            listOf(entry(1)), emptyList(), pageSize = 50
        )
        assertEquals(listOf(1), ids(merged))
        assertFalse(hasMore)
    }
}
