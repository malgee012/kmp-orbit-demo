package com.example.kmporbit.counter.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.orbitmvi.orbit.compose.collectAsState

/**
 * CounterScreen —— MVI 里的 **V**iew（视图）
 *
 * Compose 的 UI 就是一个函数：输入 state，输出 UI。它只做两件事：
 *   1) 订阅 state → 按 state 画界面
 *   2) 用户交互 → 调 viewModel 的方法（把"想做什么"告诉 VM）
 *
 * 注意：**UI 里不直接改 state**，一律通过 viewModel 方法走一圈 intent → reduce。
 * 这就是 MVI 的单向数据流：View → Intent → Model → View。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CounterScreen(
    // onBack 由上层 AppScreen 传进来，点返回时切回菜单
    onBack: () -> Unit = {},
    // `remember { ... }` 保证这个 VM 在重组时只创建一次（否则每次刷新都 new 一个新的 VM，state 会丢）
    viewModel: CounterViewModel = remember { CounterViewModel() }
) {
    // DisposableEffect：Compose 的生命周期钩子
    //   - key = viewModel：VM 变化时重新注册（本例 VM 不会变，仅首次进入页面触发）
    //   - onDispose：页面离开时调用，取消 VM 持有的 scope，防止协程泄漏
    DisposableEffect(viewModel) { onDispose { viewModel.clear() } }

    // 订阅 state：底层是 Orbit 的 container.stateFlow，通过 collectAsState 变成 Compose 的 State<T>
    // state 一变，这个 Composable 就会自动重组、重绘
    val state by viewModel.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Counter") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "KMP Orbit Demo",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 直接读 state.count —— state 变了这行会自动重算 → 文案自动更新
            Text(
                text = "Count: ${state.count}",
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(32.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 点击 → 调 VM 方法 → intent 入队 → reduce 改 state → 上面的 Text 自动重绘
                Button(onClick = { viewModel.increment() }) {
                    Text("+", style = MaterialTheme.typography.titleLarge)
                }
                Button(onClick = { viewModel.reset() }) {
                    Text("Reset", style = MaterialTheme.typography.titleMedium)
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = "Orbit 架构：vm.increment() → intent { reduce { state.copy(...) } } → 重渲染",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}
