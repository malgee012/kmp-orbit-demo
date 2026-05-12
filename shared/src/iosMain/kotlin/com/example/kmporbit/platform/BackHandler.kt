package com.example.kmporbit.platform

import androidx.compose.runtime.Composable

/**
 * PlatformBackHandler 的 iOS 实现
 *
 * iOS 没有全局返回键，用户是点导航栏的返回按钮或从屏幕左缘滑入返回。
 * 这两种都不需要 Compose 拦截，所以空实现。
 * （commonMain 要求每个平台都有 actual，就算是空方法也得写一个。）
 */
@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // iOS 无系统返回键，不需要额外处理
}
