package com.i.miniread.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ReadingPositionPolicy 纯 JVM 单测（H-02/H-03）。
 *
 * 锁死 ArticleDetailScreen 编排层里最容易回归、且能安全抽出的三条判定：
 * 真·加载事件（isPageLoadEvent）、排版首次应用（isFirstTypographyApplication）、
 * force-record 的「禁止 0 覆盖」守卫（shouldSaveScrollSnapshot）。
 *
 * ⚠️ 不在此文件测试 `LaunchedEffect(pageLoadTick, sizeSignature)` 的组合时序本身——
 * 那属于 instrumentation / 真机回归范畴（坑 12/13/20）。
 */
class ReadingPositionPolicyTest {

    private fun snap(y: Int, content: Int = 5000, viewport: Int = 2000) =
        ScrollSnapshot(scrollY = y, contentHeight = content, viewportHeight = viewport)

    // ===== isPageLoadEvent =====

    @Test
    fun firstPageFinishedCountsAsLoadEvent() {
        assertTrue(ReadingPositionPolicy.isPageLoadEvent(pageLoadTick = 1, lastHandledPageLoadTick = -1))
    }

    @Test
    fun sameTickIsLayoutChangeNotLoadEvent() {
        // 旋转 / 分屏只改 sizeSignature、不推进 pageLoadTick → 必须走 skip-restore 判据。
        assertFalse(ReadingPositionPolicy.isPageLoadEvent(pageLoadTick = 3, lastHandledPageLoadTick = 3))
    }

    @Test
    fun advancedTickAfterReloadIsLoadEvent() {
        assertTrue(ReadingPositionPolicy.isPageLoadEvent(pageLoadTick = 4, lastHandledPageLoadTick = 3))
    }

    // ===== isFirstTypographyApplication =====

    @Test
    fun newPageIsFirstTypographyApplication() {
        assertTrue(
            ReadingPositionPolicy.isFirstTypographyApplication(
                pageLoadTick = 2, lastAppliedPageLoadTick = 1
            )
        )
    }

    @Test
    fun sameTickIsUserTypographyAdjustment() {
        assertFalse(
            ReadingPositionPolicy.isFirstTypographyApplication(
                pageLoadTick = 2, lastAppliedPageLoadTick = 2
            )
        )
    }

    // ===== shouldSaveScrollSnapshot (force-record 红线) =====

    @Test
    fun forceMustNotOverwriteWithZeroScrollY() {
        assertFalse(ReadingPositionPolicy.shouldSaveScrollSnapshot(snap(0), force = true))
    }

    @Test
    fun forceSavesNonZeroPosition() {
        assertTrue(ReadingPositionPolicy.shouldSaveScrollSnapshot(snap(1200), force = true))
    }

    @Test
    fun normalSaveAllowsTopPosition() {
        // 用户手动滚回顶部由非 force 路径写入，不能被上面的红线误伤。
        assertTrue(ReadingPositionPolicy.shouldSaveScrollSnapshot(snap(0), force = false))
    }

    @Test
    fun invalidLayoutIsNeverSaved() {
        assertFalse(
            ReadingPositionPolicy.shouldSaveScrollSnapshot(
                snap(1200, content = 0, viewport = 2000), force = false
            )
        )
        assertFalse(
            ReadingPositionPolicy.shouldSaveScrollSnapshot(
                snap(1200, content = 5000, viewport = 0), force = true
            )
        )
    }

    // ===== isShortArticle =====

    @Test
    fun shortArticleFillsNoScreen() {
        assertTrue(ReadingPositionPolicy.isShortArticle(snap(0, content = 1200, viewport = 2000)))
        assertTrue(ReadingPositionPolicy.isShortArticle(snap(0, content = 2000, viewport = 2000)))
    }

    @Test
    fun longArticleIsNotShort() {
        assertFalse(ReadingPositionPolicy.isShortArticle(snap(0, content = 5000, viewport = 2000)))
    }

    @Test
    fun zeroHeightIsNotShort() {
        assertFalse(ReadingPositionPolicy.isShortArticle(snap(0, content = 0, viewport = 2000)))
        assertFalse(ReadingPositionPolicy.isShortArticle(snap(0, content = 5000, viewport = 0)))
    }
}
