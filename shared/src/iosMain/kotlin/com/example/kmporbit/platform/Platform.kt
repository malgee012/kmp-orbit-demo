package com.example.kmporbit.platform

import platform.UIKit.UIDevice

/**
 * Platform 的 iOS 实现
 *
 * `platform.UIKit.UIDevice` 是 Kotlin/Native 生成的 iOS 系统 API 绑定，
 * 直接就能像普通 Kotlin API 一样调用。
 */
actual class Platform {
    actual val platform: String = "iOS ${UIDevice.currentDevice.systemVersion}"
}
