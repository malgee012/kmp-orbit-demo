package com.example.kmporbit.app.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.kmporbit.platform.PlatformBackHandler

/**
 * 6 个示例的枚举 + 元信息
 *
 * 用 enum 一次列出所有 Demo，MenuScreen 直接 forEach 渲染卡片。
 * 新增 Demo 只需：
 *   1) 这里加一个枚举值
 *   2) ExampleScreen 的 when 分支里加一个对应 Screen
 */
enum class DemoExample(val title: String, val description: String) {
    COUNTER(
        title = "Counter",
        description = "基础计数器 - 理解 Orbit intent { reduce { } } 流程"
    ),
    TODO(
        title = "Todo List",
        description = "待办事项 - intent DSL 加载列表"
    ),
    TIMER(
        title = "Timer",
        description = "计时器 - intent 协程 + 任务互斥"
    ),
    LOGIN(
        title = "Login Form",
        description = "登录表单 - postSideEffect 展示 Toast"
    ),
    FETCH(
        title = "Async Fetch",
        description = "异步加载 - 三态更新 + 重试"
    ),
    SHOP(
        title = "Shop Demo",
        description = "UseCase 三种场景 - 直接调/聚合/跨Repository"
    )
}

/**
 * AppScreen —— 整个应用的路由入口
 *
 * 为了尽量简单，这里 **没用导航库**（如 voyager / decompose / androidx.navigation），
 * 只用一个本地 state `currentExample` 切换页面：
 *   - currentExample == null → 显示菜单
 *   - != null → 显示对应 Demo
 *
 * Android 上按系统返回键会触发 PlatformBackHandler，把 currentExample 置空，回菜单。
 */
@Composable
fun AppScreen() {
    // 单一路由状态：当前选中的 Demo，null = 在菜单页
    var currentExample by remember { mutableStateOf<DemoExample?>(null) }

    if (currentExample == null) {
        MenuScreen(onExampleSelected = { currentExample = it })
    } else {
        // 已进入 Demo：注册系统返回键监听，按返回 = 回菜单
        PlatformBackHandler { currentExample = null }

        ExampleScreen(
            example = currentExample!!,
            onBack = { currentExample = null }
        )
    }
}

/**
 * 菜单页：标题 + 所有 Demo 的卡片列表
 */
@Composable
private fun MenuScreen(
    onExampleSelected: (DemoExample) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(48.dp))

            Text(
                text = "KMP Orbit Demo",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "选择一个示例开始学习",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )

            Spacer(modifier = Modifier.height(32.dp))

            // 遍历所有 Demo 生成卡片。第一个不加间距，其余加 16dp 分隔
            DemoExample.entries.forEachIndexed { index, example ->
                if (index > 0) Spacer(modifier = Modifier.height(16.dp))
                ExampleCard(
                    title = example.title,
                    description = example.description,
                    onClick = { onExampleSelected(example) }
                )
            }
        }
    }
}

@Composable
private fun ExampleCard(
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 左侧圆角方块图标：按 title 不同用不同图标
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (title) {
                        DemoExample.COUNTER.title -> Icons.Default.Add
                        DemoExample.TODO.title -> Icons.Default.Check
                        DemoExample.TIMER.title -> Icons.Default.Refresh
                        DemoExample.LOGIN.title -> Icons.Default.Check
                        DemoExample.FETCH.title -> Icons.Default.Refresh
                        else -> Icons.Default.Add
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Spacer(modifier = Modifier.size(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }
    }
}

/**
 * 简单的分发器：按当前 example 显示对应 Screen。
 *
 * 完整路径写全（`com.example.kmporbit.counter.presentation.CounterScreen`）是为了
 * 避免顶部 import 太长太乱；实际项目里用 import 或 navigation 库更常见。
 */
@Composable
private fun ExampleScreen(
    example: DemoExample,
    onBack: () -> Unit
) {
    when (example) {
        DemoExample.COUNTER -> com.example.kmporbit.counter.presentation.CounterScreen(onBack = onBack)
        DemoExample.TODO -> com.example.kmporbit.todo.presentation.TodoScreen(onBack = onBack)
        DemoExample.TIMER -> com.example.kmporbit.timer.presentation.TimerScreen(onBack = onBack)
        DemoExample.LOGIN -> com.example.kmporbit.form.presentation.LoginScreen(onBack = onBack)
        DemoExample.FETCH -> com.example.kmporbit.fetch.presentation.FetchScreen(onBack = onBack)
        DemoExample.SHOP -> com.example.kmporbit.shop.presentation.ShopScreen(onBack = onBack)
    }
}
