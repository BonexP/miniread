package com.i.miniread.util

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * 服务端地址规范化（纯 JVM，只依赖 okhttp3.HttpUrl，无 android.*）。
 *
 * 登录页、启动加载、Retrofit 初始化共用同一套规则，保证：
 * - 落盘 / 传给 Retrofit 的地址永远是规范化后的形式（路径以 `/` 结尾，Retrofit 的硬要求）；
 * - 带 userinfo / query / fragment 的地址不会进入 Retrofit 与日志。
 */
object ServerUrl {

    /** 形如 `scheme://` 的前缀；只认 `://`，这样 `localhost:8080` 这类 host:port 会被补 scheme。 */
    private val SCHEME_PREFIX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")

    /**
     * 规范化用户输入或已保存的 Miniflux 服务端地址。
     *
     * 规则：
     * - 去首尾空白；空串返回 null
     * - 缺少 scheme 时补 `https://`；仅允许 http / https
     * - 拒绝 userinfo（username / password 非空）、query、fragment
     * - host 必须有效（由 OkHttp 解析校验）
     * - 路径保证以 `/` 结尾并保留子路径：`https://host/miniflux` → `https://host/miniflux/`
     *
     * @return 规范化后的地址；返回 null 表示输入不可用，调用方应提示用户重新输入。
     */
    fun normalize(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val withScheme =
            if (SCHEME_PREFIX.containsMatchIn(trimmed)) trimmed else "https://$trimmed"
        // OkHttp 会把 `https:///path` 宽松地解析成 host=path；这里先拒绝空 authority，
        // 避免把漏写 host 的输入悄悄变成另一个主机。
        val authority = withScheme.substringAfter("://")
        if (authority.isEmpty() || authority[0] in "/\\?#") return null
        val url = withScheme.toHttpUrlOrNull() ?: return null

        if (url.scheme != "http" && url.scheme != "https") return null
        if (url.username.isNotEmpty() || url.password.isNotEmpty()) return null
        if (url.query != null || url.fragment != null) return null
        if (url.host.isBlank()) return null

        // OkHttp 已校验 host/port 并规范化 scheme/host/path；这里只需保证路径以 `/` 结尾，
        // 保留子路径（不要用 `newBuilder().encodedPath("/")` 之类覆盖路径）。
        val text = url.toString()
        return if (text.endsWith("/")) text else "$text/"
    }
}
