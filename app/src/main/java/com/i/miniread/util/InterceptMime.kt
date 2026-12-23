package com.i.miniread.util

import okhttp3.MediaType

/**
 * 定向拦截回给 WebView 的 MIME / 字符集判定（纯 JVM，无 Android 依赖）。
 *
 * 抽出来是为了单测能直接覆盖 issue #41 的三条规则：
 * - `Content-Type` 优先，缺失时按 URL 扩展名猜，最后兜底 `application/octet-stream`；
 * - 二进制资源 encoding 必须为 `null`（`WebResourceResponse` 第二参数是字符集，不是 Content-Encoding）；
 * - 只有文本类 MIME 才提取 charset / 默认 utf-8。
 */
object InterceptMime {

    /**
     * 决定回给 WebView 的 MIME。
     *
     * 顺序：服务端 `Content-Type` → 按 URL 扩展名猜 → `application/octet-stream`。
     * ⚠️ 兜底**不能**是 `text/html`：图片 / 字体拿到 text/html 会被当文本渲染而显示不出。
     */
    fun resolveInterceptMimeType(contentType: MediaType?, url: String): String {
        if (contentType != null) {
            val fromHeader = "${contentType.type}/${contentType.subtype}"
            if (fromHeader.length > 1) return fromHeader
        }
        val fileName = url.substringBefore('?').substringAfterLast('/')
        val guessed = runCatching {
            java.net.URLConnection.guessContentTypeFromName(fileName)
        }.getOrNull()
        if (!guessed.isNullOrBlank()) return guessed
        return "application/octet-stream"
    }

    /**
     * 决定回给 WebView 的字符集；**二进制资源必须返回 null**。
     *
     * `WebResourceResponse(mimeType, encoding, data)` 里 encoding 非 null 时 WebView 按文本
     * 解码 —— 给 PNG / 字体传 `utf-8` 会破坏字节（issue #41 的第三个症状）。
     */
    fun resolveInterceptEncoding(contentType: MediaType?, mimeType: String): String? {
        if (!isTextualMime(mimeType)) return null
        return contentType?.charset()?.name() ?: "utf-8"
    }

    fun isTextualMime(mimeType: String): Boolean {
        val m = mimeType.lowercase()
        return m.startsWith("text/") ||
            m == "application/json" || m.endsWith("+json") ||
            m == "application/xml" || m.endsWith("+xml") ||
            m == "application/javascript" || m == "application/x-javascript" ||
            m == "application/ecmascript" ||
            m == "image/svg+xml"
    }
}
