package com.example.kmporbit.platform

/**
 * Platform 的 Android 实现
 *
 * `actual class Platform` 对应 commonMain 里的 `expect class Platform`。
 * 编译到 Android 时这段代码生效，能访问 android.os.Build 等 Android SDK。
 */
actual class Platform {
    actual val platform: String = "Android ${android.os.Build.VERSION.SDK_INT}"
}
