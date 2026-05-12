package com.example.kmporbit.platform

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

/**
 * PlatformBackHandler 的 Android 实现
 *
 * 直接转调 androidx 提供的 BackHandler：按物理/手势返回键时，会调 onBack()，
 * 同时拦截掉默认"关闭 Activity"的行为。
 */
@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}
