package com.example.kmporbit.platform

import androidx.compose.runtime.Composable

/**
 * ====== expect / actual 示例 2：平台相关的返回键处理 ======
 *
 * Android 有实体/虚拟系统返回键，Compose 提供 `BackHandler` 来拦截它；
 * iOS 没有全局返回键，通常靠导航栏的返回按钮。所以需要"每个平台自己写法不同"。
 *
 *   - androidMain 的 actual：转调 androidx.activity.compose.BackHandler
 *   - iosMain 的 actual    ：空实现（不需要拦截全局返回）
 *
 * 在 AppScreen 里调用它，就能在 Android 按返回键时回到菜单页：
 *   PlatformBackHandler { currentExample = null }
 */
@Composable
expect fun PlatformBackHandler(enabled: Boolean = true, onBack: () -> Unit)
