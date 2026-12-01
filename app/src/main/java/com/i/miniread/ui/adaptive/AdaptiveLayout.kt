package com.i.miniread.ui.adaptive

import android.util.Log
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Stable

/**
 * 自适应布局工具类
 *
 * 用于检测设备类型和屏幕尺寸，提供平板/手机的适配逻辑
 */
@Stable
object AdaptiveLayoutHelper {

    private const val TAG = "AdaptiveLayoutHelper"

    /**
     * 根据 WindowWidthSizeClass 判断布局类型
     */
    fun shouldUseNavigationRail(windowSizeClass: WindowWidthSizeClass): Boolean {
        val shouldUse = windowSizeClass >= WindowWidthSizeClass.Medium
        Log.d(TAG, "Checking adaptive layout: WidthClass=$windowSizeClass, UseRail=$shouldUse")
        return shouldUse
    }
}
