package com.example.kmporbit.todo.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.kmporbit.todo.domain.TodoItem
import org.orbitmvi.orbit.compose.collectAsState

/**
 * TodoScreen —— 列表页的视图层
 *
 * 典型的"按 state 分支渲染"：isLoading → 空态 → 列表，三种分支由 when 决定。
 * 用户的增删改查操作全部通过 viewModel.xxx() 方法触发（单向数据流）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoScreen(
    onBack: () -> Unit = {},
    viewModel: TodoViewModel = remember { TodoViewModel() }
) {
    // 离开页面时取消 VM 持有的协程，避免泄漏
    DisposableEffect(viewModel) { onDispose { viewModel.clear() } }

    // 订阅 Orbit 的 state；state 变 → 整个 Composable 重组
    val state by viewModel.collectAsState()

    // 下面这俩是 **UI 本地状态**：对话框是否打开、输入框内容。
    // 它们不属于"业务状态"，和 VM 没关系，所以放在 Compose 里用 remember 保存就够了。
    var showDialog by remember { mutableStateOf(false) }
    var newTodoTitle by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Todo List") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add Todo")
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // 统计条：直接读 state 的派生属性，不用自己算
            TodoHeader(
                completedCount = state.completedCount,
                pendingCount = state.pendingCount
            )

            // 按 state 分支渲染：一次只会命中一个分支
            when {
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.todos.isEmpty() -> EmptyState()
                else -> TodoList(
                    todos = state.todos,
                    // 用户交互 → 回调回来 → 调 VM 方法 → 走 intent → state 更新 → UI 重绘
                    onTodoClick = { viewModel.toggleTodo(it) },
                    onTodoDelete = { viewModel.removeTodo(it) }
                )
            }

            // 错误信息：不阻塞主内容，作为一条附加条目展示
            state.errorMessage?.let { error ->
                ErrorMessage(error = error, onDismiss = {})
            }
        }

        // 添加对话框：showDialog 是 UI 本地状态，不走 VM
        if (showDialog) {
            AddTodoDialog(
                title = newTodoTitle,
                onTitleChange = { newTodoTitle = it },
                onConfirm = {
                    if (newTodoTitle.isNotBlank()) {
                        viewModel.addTodo(newTodoTitle)       // 真正的业务动作才交给 VM
                        newTodoTitle = ""
                        showDialog = false
                    }
                },
                onDismiss = {
                    showDialog = false
                    newTodoTitle = ""
                }
            )
        }
    }
}

// ---------- 下面都是纯展示组件，把大 Composable 拆小，便于复用和阅读 ----------

@Composable
private fun TodoHeader(completedCount: Int, pendingCount: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primary)
            .padding(24.dp)
    ) {
        Text(
            text = "Todo List",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "$pendingCount 待完成 · $completedCount 已完成",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
        )
    }
}

/**
 * 列表：LazyColumn 类似 RecyclerView，只渲染可见项。
 * `items(todos, key = { it.id })` 里传 key 很重要——列表增删改时 Compose 能准确复用对应项，
 * 动画和性能都会更好。
 */
@Composable
private fun TodoList(
    todos: List<TodoItem>,
    onTodoClick: (Long) -> Unit,
    onTodoDelete: (Long) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(todos, key = { it.id }) { todo ->
            TodoRow(
                todo = todo,
                onClick = { onTodoClick(todo.id) },
                onDelete = { onTodoDelete(todo.id) }
            )
        }
    }
}

@Composable
private fun TodoRow(
    todo: TodoItem,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = todo.isCompleted, onCheckedChange = { onClick() })
            Spacer(modifier = Modifier.size(12.dp))
            Text(
                text = todo.title,
                style = MaterialTheme.typography.bodyLarge,
                // 已完成的任务加删除线 + 变灰，视觉上弱化
                textDecoration = if (todo.isCompleted) TextDecoration.LineThrough else null,
                modifier = Modifier.weight(1f),
                color = if (todo.isCompleted) {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
            Spacer(modifier = Modifier.size(8.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Delete",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "暂无任务",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "点击 + 添加第一个任务",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
        )
    }
}

@Composable
private fun ErrorMessage(error: String, onDismiss: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Close, contentDescription = "Error", tint = MaterialTheme.colorScheme.error)
            Spacer(modifier = Modifier.size(12.dp))
            Text(
                text = error,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTodoDialog(
    title: String,
    onTitleChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加新任务") },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = onTitleChange,
                placeholder = { Text("请输入任务内容") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = title.isNotBlank()) { Text("添加") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
