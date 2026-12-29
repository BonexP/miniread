package com.i.miniread.util

import com.i.miniread.network.Entry

/** 分页合并纯逻辑：按 id 去重追加，并判断是否还有下一页（满页才继续翻）。 */
object EntryPagination {
    fun mergePage(
        existing: List<Entry>,
        incoming: List<Entry>,
        pageSize: Int
    ): Pair<List<Entry>, Boolean> {
        val seen = existing.mapTo(HashSet()) { it.id }
        val merged = existing.toMutableList()
        for (entry in incoming) {
            if (seen.add(entry.id)) merged.add(entry)
        }
        return merged to (incoming.size >= pageSize)
    }
}
