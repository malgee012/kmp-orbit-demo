package com.example.kmporbit.fetch.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.kmporbit.fetch.domain.Article
import org.orbitmvi.orbit.compose.collectAsState

/**
 * FetchScreen —— 异步加载列表的视图
 *
 * 特别点：用 `LaunchedEffect(Unit)` 在进入页面时触发一次 loadArticles()。
 *   - 和 Todo 里"container { init 时 loadTodos() }" 的效果类似
 *   - 不同之处：loadArticles 是普通函数（因为要可取消），所以不能放 container 的 init lambda 里，
 *     用 LaunchedEffect 从 UI 侧触发更自然
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FetchScreen(
    onBack: () -> Unit = {},
    viewModel: FetchViewModel = remember { FetchViewModel() }
) {
    DisposableEffect(viewModel) { onDispose { viewModel.clear() } }

    val state by viewModel.collectAsState()

    // LaunchedEffect(Unit)：key 是 Unit，组合器挂载时跑一次，重组时不会重复跑
    LaunchedEffect(Unit) {
        viewModel.loadArticles()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Async Fetch") },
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
                .padding(16.dp)
        ) {
            Text(
                text = "Async Data Fetch",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "外部 scope 互斥调用 UseCase，intent 里 reduce 状态",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )

            // 演示用计数：看到"已加载 N 次"方便理解"每 3 次失败一次"的逻辑
            if (state.loadCount > 0) {
                Text(
                    text = "已加载 ${state.loadCount} 次 (每第 3 次模拟失败)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 刷新按钮：loading 时 disable，避免重复点
            // 即使 disable 失效，VM 内部 loadJob?.cancel() 也能兜住"互斥"这件事
            OutlinedButton(
                onClick = { viewModel.refresh() },
                enabled = !state.isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (state.isLoading) "加载中..." else "刷新数据")
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 错误卡片：失败时显示错误文本 + 重试按钮
            state.errorMessage?.let { error ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = error,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = { viewModel.loadArticles() }) { Text("重试") }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // 主内容区：按 state 分三种情况
            //   1) 首次 loading（还没拿到任何数据）→ 全屏 loading
            //   2) 空态（无 loading/无数据/无错误）→ 占位 + "加载数据"按钮
            //   3) 有数据 → 列表（即使二次 loading 也显示老数据，体验更平滑）
            when {
                state.isLoading && !state.hasData -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "正在加载文章...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                    }
                }

                state.showEmpty -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "暂无数据",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { viewModel.loadArticles() }) { Text("加载数据") }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.articles) { article -> ArticleCard(article = article) }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "scope.launch → UseCase(suspend) → intent { reduce { } }",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            )
        }
    }
}

@Composable
private fun ArticleCard(article: Article) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = article.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = article.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        }
    }
}
