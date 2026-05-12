package com.example.kmporbit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import com.example.kmporbit.app.presentation.AppScreen

/**
 * MainActivity —— Android 端的唯一 Activity，应用入口
 *
 * ## ComponentActivity vs AppCompatActivity
 *   - ComponentActivity：更轻量，Compose 项目首选
 *   - AppCompatActivity：传统 Android 视图体系用的基类，带向下兼容的 Theme 等
 *
 * ## setContent { ... }
 *   用 Compose 作为整个界面的内容，等价于传统 `setContentView(R.layout.xxx)`。
 *   里面的 `MaterialTheme(colorScheme = darkColorScheme()) { AppScreen() }`：
 *     - 套一层 Material3 的主题（这里直接用了深色）
 *     - 然后渲染 commonMain 里的 AppScreen（跨平台入口）
 *
 * iOS 端另有自己的入口 SwiftUI/UIViewController 调用同一个 AppScreen，本 Demo 没包含 iOS 运行代码，
 * 只保留 iosMain 的 platform/ 文件以演示 KMP 的 expect/actual。
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                AppScreen()
            }
        }
    }
}
