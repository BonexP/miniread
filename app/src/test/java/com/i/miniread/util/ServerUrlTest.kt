package com.i.miniread.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * ServerUrl 纯 JVM 单元测试（JUnit4，无 android.* / Robolectric）。
 *
 * 覆盖登录页 / 启动加载 / Retrofit 初始化共用的 Base URL 规范化规则：
 * 补 scheme、仅 http/https、拒绝 userinfo/query/fragment、保留子路径并保证以 `/` 结尾。
 */
class ServerUrlTest {

    // ===== 常见 URL / 尾斜杠 / 子路径 =====

    @Test
    fun httpsUrlWithoutTrailingSlash_getsTrailingSlash() {
        assertEquals("https://example.com/", ServerUrl.normalize("https://example.com"))
    }

    @Test
    fun httpsUrlWithTrailingSlash_isUnchanged() {
        assertEquals("https://example.com/", ServerUrl.normalize("https://example.com/"))
    }

    @Test
    fun subpathWithoutTrailingSlash_keepsSubpathAndAddsSlash() {
        assertEquals(
            "https://example.com/miniflux/",
            ServerUrl.normalize("https://example.com/miniflux")
        )
    }

    @Test
    fun subpathWithTrailingSlash_isUnchanged() {
        assertEquals(
            "https://example.com/miniflux/",
            ServerUrl.normalize("https://example.com/miniflux/")
        )
    }

    @Test
    fun nestedSubpath_isPreserved() {
        assertEquals(
            "https://example.com/miniflux/sub/",
            ServerUrl.normalize("https://example.com/miniflux/sub")
        )
        assertEquals(
            "https://example.com/miniflux/sub/",
            ServerUrl.normalize("https://example.com/miniflux/sub/")
        )
    }

    @Test
    fun pathCase_isPreservedWhileSchemeAndHostAreLowercased() {
        assertEquals(
            "https://example.com/MiniFlux/",
            ServerUrl.normalize("HTTPS://Example.COM/MiniFlux")
        )
    }

    // ===== 缺少 scheme =====

    @Test
    fun missingScheme_defaultsToHttps() {
        assertEquals("https://example.com/", ServerUrl.normalize("example.com"))
        assertEquals("https://example.com/", ServerUrl.normalize("example.com/"))
    }

    @Test
    fun missingScheme_withSubpath_defaultsToHttpsAndKeepsSubpath() {
        assertEquals(
            "https://miniflux.example.com/sub/",
            ServerUrl.normalize("miniflux.example.com/sub")
        )
    }

    // ===== http 局域网 IP / 端口 =====

    @Test
    fun httpLanIpWithPort_isAllowedAndKeepsScheme() {
        assertEquals(
            "http://192.168.1.10:8080/",
            ServerUrl.normalize("http://192.168.1.10:8080")
        )
    }

    @Test
    fun httpLanIpWithPortAndSubpath_isPreserved() {
        assertEquals(
            "http://10.0.0.2:8080/miniflux/",
            ServerUrl.normalize("http://10.0.0.2:8080/miniflux/")
        )
        assertEquals(
            "http://192.168.1.10:8080/miniflux/",
            ServerUrl.normalize("http://192.168.1.10:8080/miniflux")
        )
    }

    @Test
    fun hostPortWithoutScheme_defaultsToHttps() {
        assertEquals(
            "https://192.168.1.10:8080/",
            ServerUrl.normalize("192.168.1.10:8080")
        )
        assertEquals("https://localhost:8080/", ServerUrl.normalize("localhost:8080"))
    }

    @Test
    fun nonDefaultPort_isPreserved_defaultPort_isDropped() {
        assertEquals(
            "https://example.com:8443/",
            ServerUrl.normalize("https://example.com:8443/")
        )
        assertEquals("https://example.com/", ServerUrl.normalize("https://example.com:443/"))
        assertEquals("http://example.com/", ServerUrl.normalize("http://example.com:80"))
    }

    @Test
    fun ipv6LoopbackWithPort_isSupported() {
        assertEquals("http://[::1]:8080/", ServerUrl.normalize("http://[::1]:8080"))
    }

    // ===== 空白 =====

    @Test
    fun surroundingWhitespace_isTrimmed() {
        assertEquals(
            "https://example.com/miniflux/",
            ServerUrl.normalize("  https://example.com/miniflux  ")
        )
        assertEquals(
            "https://example.com/",
            ServerUrl.normalize("\t example.com \n")
        )
    }

    @Test
    fun emptyOrBlank_returnsNull() {
        assertNull(ServerUrl.normalize(""))
        assertNull(ServerUrl.normalize("   "))
        assertNull(ServerUrl.normalize("\t\n"))
    }

    // ===== 非法输入 =====

    @Test
    fun nonHttpSchemes_areRejected() {
        assertNull(ServerUrl.normalize("ftp://example.com"))
        assertNull(ServerUrl.normalize("ftp://example.com/"))
        assertNull(ServerUrl.normalize("file:///etc/passwd"))
        assertNull(ServerUrl.normalize("ws://example.com"))
        assertNull(ServerUrl.normalize("javascript:alert(1)"))
    }

    @Test
    fun missingOrInvalidHost_isRejected() {
        assertNull(ServerUrl.normalize("https://"))
        assertNull(ServerUrl.normalize("http://"))
        assertNull(ServerUrl.normalize("https:///path"))
        assertNull(ServerUrl.normalize("://example.com"))
        assertNull(ServerUrl.normalize("not a url"))
        assertNull(ServerUrl.normalize("https://exa mple.com"))
    }

    @Test
    fun invalidPort_isRejected() {
        assertNull(ServerUrl.normalize("https://example.com:99999"))
        assertNull(ServerUrl.normalize("https://example.com:abc"))
    }

    // ===== userinfo / query / fragment 拒绝 =====

    @Test
    fun userInfo_isRejected() {
        assertNull(ServerUrl.normalize("https://user:pass@example.com"))
        assertNull(ServerUrl.normalize("https://user:pass@example.com/"))
        assertNull(ServerUrl.normalize("https://user@example.com"))
        assertNull(ServerUrl.normalize("https://:pass@example.com"))
        assertNull(ServerUrl.normalize("http://admin:secret@192.168.1.10:8080/"))
    }

    @Test
    fun query_isRejected() {
        assertNull(ServerUrl.normalize("https://example.com/?a=1"))
        assertNull(ServerUrl.normalize("https://example.com/miniflux?x=1"))
        assertNull(ServerUrl.normalize("https://example.com/miniflux/?"))
        assertNull(ServerUrl.normalize("https://example.com?token=secret"))
    }

    @Test
    fun fragment_isRejected() {
        assertNull(ServerUrl.normalize("https://example.com/#frag"))
        assertNull(ServerUrl.normalize("https://example.com/miniflux#section"))
        assertNull(ServerUrl.normalize("https://example.com/miniflux/#"))
    }

    // ===== 幂等 =====

    @Test
    fun normalize_isIdempotent() {
        val samples = listOf(
            "https://example.com",
            "example.com/miniflux",
            "http://192.168.1.10:8080",
            "  http://10.0.0.2:8080/miniflux  "
        )
        for (raw in samples) {
            val once = ServerUrl.normalize(raw)
            assertEquals(once, ServerUrl.normalize(once!!))
        }
    }
}
