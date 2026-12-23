package com.i.miniread.util

import okhttp3.MediaType.Companion.toMediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * InterceptMime 纯 JVM 单元测试（issue #41）。
 *
 * 锁定定向拦截回给 WebView 的 MIME / 字符集规则：
 * 1. Content-Type 优先，扩展名兜底，最后 octet-stream；
 * 2. 二进制资源 encoding 必须为 null；
 * 3. 文本类才提取 charset，未声明时默认 utf-8。
 */
class InterceptMimeTest {

    // ===== resolveInterceptMimeType =====

    @Test
    fun mimeType_contentTypeWinsOverExtension() {
        assertEquals(
            "image/png",
            InterceptMime.resolveInterceptMimeType(
                "image/png".toMediaType(),
                "https://example.com/photo.jpg"
            )
        )
    }

    @Test
    fun mimeType_contentTypeWithCharset_stripsParameters() {
        assertEquals(
            "text/html",
            InterceptMime.resolveInterceptMimeType(
                "text/html; charset=utf-8".toMediaType(),
                "https://example.com/feed.bin"
            )
        )
    }

    @Test
    fun mimeType_missingContentType_fallsBackToExtension() {
        assertEquals(
            "image/png",
            InterceptMime.resolveInterceptMimeType(null, "https://example.com/a/b.png?size=large")
        )
    }

    @Test
    fun mimeType_missingContentTypeAndUnknownExtension_fallsBackToOctetStream() {
        assertEquals(
            "application/octet-stream",
            InterceptMime.resolveInterceptMimeType(null, "https://example.com/a/b.unknownext")
        )
        assertEquals(
            "application/octet-stream",
            InterceptMime.resolveInterceptMimeType(null, "https://example.com/")
        )
    }

    // ===== resolveInterceptEncoding =====

    @Test
    fun encoding_binaryMime_returnsNull() {
        assertNull(
            InterceptMime.resolveInterceptEncoding(
                "image/png; charset=utf-8".toMediaType(),
                "image/png"
            )
        )
        assertNull(InterceptMime.resolveInterceptEncoding(null, "application/octet-stream"))
    }

    @Test
    fun encoding_textMime_extractsCharset() {
        assertEquals(
            "GBK",
            InterceptMime.resolveInterceptEncoding(
                "text/html; charset=gbk".toMediaType(),
                "text/html"
            )
        )
        assertEquals(
            "UTF-8",
            InterceptMime.resolveInterceptEncoding(
                "text/plain; charset=utf-8".toMediaType(),
                "text/plain"
            )
        )
    }

    @Test
    fun encoding_textMimeWithoutCharset_defaultsToUtf8() {
        assertEquals("utf-8", InterceptMime.resolveInterceptEncoding("text/html".toMediaType(), "text/html"))
        assertEquals("utf-8", InterceptMime.resolveInterceptEncoding(null, "application/json"))
    }

    // ===== isTextualMime =====

    @Test
    fun textualMime_textAndStructuredText_returnsTrue() {
        assertTrue(InterceptMime.isTextualMime("text/html"))
        assertTrue(InterceptMime.isTextualMime("text/plain"))
        assertTrue(InterceptMime.isTextualMime("application/json"))
        assertTrue(InterceptMime.isTextualMime("application/ld+json"))
        assertTrue(InterceptMime.isTextualMime("application/xml"))
        assertTrue(InterceptMime.isTextualMime("application/rss+xml"))
        assertTrue(InterceptMime.isTextualMime("image/svg+xml"))
    }

    @Test
    fun textualMime_binaryMime_returnsFalse() {
        assertFalse(InterceptMime.isTextualMime("application/octet-stream"))
        assertFalse(InterceptMime.isTextualMime("image/png"))
        assertFalse(InterceptMime.isTextualMime("font/woff2"))
    }
}
