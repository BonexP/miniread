package com.i.miniread

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 守卫 `app/build.gradle.kts` 的 `androidResources.ignoreAssetsPatterns = ["magick.css", "*.ttf"]`。
 *
 * 那条排除规则把 `assets/fonts/` 与 `magick.css` 从 APK 里剔掉（release 15.7MB → 5.8MB），
 * 前提是**注入式 CSS 不引用任何字体文件**。若有人给这几份表加 `@font-face` 却忘了同步删排除规则，
 * 运行期会静默回退系统字体、不报错——这里把它变成一条失败的测试。
 *
 * ⚠️ 真要启用 NotoSerifSC（TECH_DEBT B2 方案 b）时：本测试与那条排除规则一起改。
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
            if (css.contains("@font-face") || css.contains("url(") && css.contains(".ttf")) name else null
        }
        assertTrue(
            "注入式 CSS 引用了字体文件，APK 排除规则（ignoreAssetsPatterns）会让它们 404：" +
                " $offenders —— 要么删掉 @font-face，要么同步删除 build.gradle.kts 里的排除规则",
            offenders.isEmpty()
        )
    }

    @Test
    fun `template html declares no font-face`() {
        val f = File(assetsDir(), "template.html")
        assertTrue("template.html 应存在", f.isFile)
        assertTrue(
            "template.html 引用了字体文件，会与 APK 排除规则冲突",
            !f.readText().contains("@font-face")
        )
    }
}
