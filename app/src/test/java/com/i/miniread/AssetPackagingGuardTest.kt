package com.i.miniread

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 守卫「注入式 CSS 不引用任何字体文件」这条前提。
 *
 * 背景：`assets/fonts/`（19 个 ttf，17.8MB）与 `magick.css` 已于 2026-12-01 从仓库删除
 * （issue #20；`magick.css` 的 18 处 `@font-face` 全部指向 `.woff2`，而 `fonts/` 下 0 个 `.woff2`，
 * 引用本就是对不上的死链）。这条删除的前提是**注入式四份 CSS 只用系统字体族**。
 *
 * 若有人给这几份表加上 `@font-face`，字体会 404、运行期静默回退系统字体、不报任何错——
 * 这里把它变成一条失败的测试。当时若确实要启用自定义字体（TECH_DEBT B2），
 * 必须同时把字体文件放回 `assets/`，并改本测试为「断言字体文件确实存在」。
 */
class AssetPackagingGuardTest {

    /** 阅读页实际注入的四份 CSS（`ArticleDetailScreen.loadHtmlContentAsync` / `themeCssFor`）。 */
    private val injectedCss = listOf(
        "custom.css",
        "customdark.css",
        "tablet_styles.css",
        "normalize.css",
    )

    private fun assetsDir(): File {
        // 单测工作目录是 app/ 模块根；先试相对路径，再按仓库根兜底。
        val candidates = listOf(File("src/main/assets"), File("app/src/main/assets"))
        return candidates.firstOrNull { it.isDirectory }
            ?: error("找不到 assets 目录，candidates=${candidates.map { it.absolutePath }}")
    }

    @Test
    fun `injected css declares no font-face`() {
        val dir = assetsDir()
        val offenders = injectedCss.mapNotNull { name ->
            val f = File(dir, name)
            assertTrue("$name 应存在于 ${dir.absolutePath}", f.isFile)
            val css = f.readText()
            if (css.contains("@font-face") || (css.contains("url(") && css.contains(".ttf"))) name else null
        }
        assertTrue(
            "注入式 CSS 引用了字体文件，但仓库里已无 assets/fonts/，运行期会 404 并静默回退系统字体：" +
                " $offenders —— 要么删掉 @font-face，要么把字体文件放回 assets/ 并同步改本测试",
            offenders.isEmpty()
        )
    }

    @Test
    fun `template html declares no font-face`() {
        val f = File(assetsDir(), "template.html")
        assertTrue("template.html 应存在", f.isFile)
        assertTrue(
            "template.html 引用了字体文件，但仓库里已无 assets/fonts/",
            !f.readText().contains("@font-face")
        )
    }

    /**
     * 反向守卫：删除已完成，字体目录与 `magick.css` 不应被无意中加回来。
     *
     * 真要重新引入自定义字体时删掉本测试（并按上一条注释同步改前两个测试）。
     */
    @Test
    fun `deleted font assets stay deleted`() {
        val dir = assetsDir()
        assertFalse(
            "assets/fonts/ 曾被删除（issue #20），又出现了；若非有意重新引入自定义字体，请删除它",
            File(dir, "fonts").exists()
        )
        assertFalse(
            "assets/magick.css 曾被删除（issue #20），又出现了；它含 18 处指向不存在 .woff2 的死链",
            File(dir, "magick.css").exists()
        )
    }
}
