package com.example.kmporbit.platform

/**
 * ====== KMP 的 expect / actual 机制：第一个示例 ======
 *
 * ## 背景
 * 这是一个 Kotlin Multiplatform (KMP) 项目，`shared/commonMain` 里的代码既要能在 Android 上跑，
 * 也要能在 iOS 上跑。但有些东西是 **平台相关** 的，比如"拿系统版本号"：Android 用 Build.VERSION，
 * iOS 用 UIDevice。这时候就要用到 expect / actual。
 *
 * ## expect 关键字：在 commonMain 声明"我需要一个东西"
 * 这里 `expect class Platform()` 表示：
 *   "我承诺每个目标平台都会提供一个叫 Platform 的类，它有个 String 字段 platform。"
 *   但 **不给具体实现**，实现由各平台在自己的 sourceSet 里写。
 *
 * ## actual 关键字：在 androidMain / iosMain 里提供"实际的东西"
 * 去看这两处：
 *   - shared/src/androidMain/.../platform/Platform.kt → "Android ${Build.VERSION.SDK_INT}"
 *   - shared/src/iosMain/.../platform/Platform.kt     → "iOS ${UIDevice.currentDevice.systemVersion}"
 *
 * ## commonMain 里怎么用？
 * 像用普通类一样调 `Platform().platform`。编译到哪个平台，就拿到哪个平台的实现。
 * 这个 Demo 实际没展示 getPlatform() 的调用，它只是骨架示例，保留着。
 */
expect class Platform() {
    val platform: String
}

/** 工厂函数：外面拿 Platform 实例更方便（不用写 new 关键字） */
fun getPlatform(): Platform = Platform()
