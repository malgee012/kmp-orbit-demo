package com.example.kmporbit.todo.presentation

import com.example.kmporbit.todo.domain.InMemoryTodoRepository
import com.example.kmporbit.todo.domain.TodoItem
import com.example.kmporbit.todo.domain.TodoUseCases
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.orbitmvi.orbit.Container
import org.orbitmvi.orbit.ContainerHost
import org.orbitmvi.orbit.container

/**
 * TodoState —— 列表页的完整状态
 *
 * ## 经典三态模型：isLoading / 数据 / errorMessage
 * 列表页几乎都是这一套：
 *   - isLoading = true               → UI 显示 loading
 *   - todos 非空 && !isLoading       → UI 显示列表
 *   - todos 空 && !isLoading         → UI 显示"暂无任务"空态
 *   - errorMessage != null           → UI 追加错误提示
 *
 * ## `get()` 派生属性
 * completedCount / pendingCount 不是独立字段，而是基于 todos 实时算出来的。
 * 这样就不会出现"todos 改了但 count 忘了同步"的数据不一致问题。
 * 只要 state.todos 变了，这俩值自动就是对的。
 */
data class TodoState(
    val isLoading: Boolean = false,
    val todos: List<TodoItem> = emptyList(),
    val errorMessage: String? = null
) {
    val completedCount: Int get() = todos.count { it.isCompleted }
    val pendingCount: Int get() = todos.size - completedCount
}

/**
 * TodoViewModel —— 演示 Orbit 的 **首屏预加载**
 *
 * 相比 Counter，这里新增了一个重要能力：**Container 创建后立即执行初始化逻辑**。
 *
 * 看 `container { ... }` 那个尾随 lambda：
 *   scope.container(TodoState(isLoading = true)) {
 *       loadTodos()         // 这段代码会在 Container 创建完、订阅者到来后自动跑一次
 *   }
 *
 * 这等价于手写 MVI 里的：
 *   init { handleIntent(LoadTodos) }
 *
 * 所以进入 TodoScreen 时：初始 state = 空列表 + isLoading=true → 自动触发 loadTodos() →
 * 拿到数据 → reduce 写回 state → UI 自动刷新成列表。
 */
class TodoViewModel(
    // 默认装配：UseCases 包着内存版 Repository，Demo 够用
    private val useCases: TodoUseCases = TodoUseCases(InMemoryTodoRepository())
) : ContainerHost<TodoState, Nothing> {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override val container: Container<TodoState, Nothing> =
        scope.container(TodoState(isLoading = true)) {
            // 这里就是 Orbit 的 "init" —— Container 构造完自动执行
            loadTodos()
        }

    /**
     * 加载列表：典型的三段式 reduce
     *   1) 先把 isLoading 置 true、清掉旧错误      → UI 显示 loading
     *   2) try 里成功 → 写数据、关 loading
     *   3) catch 里失败 → 关 loading、写 errorMessage
     */
    fun loadTodos() = intent {
        reduce { state.copy(isLoading = true, errorMessage = null) }
        try {
            val todos = useCases.getTodos()
            reduce { state.copy(isLoading = false, todos = todos) }
        } catch (e: Exception) {
            reduce { state.copy(isLoading = false, errorMessage = "加载失败: ${e.message}") }
        }
    }

    /**
     * 添加一条 Todo。
     * 注意：UseCases 对空标题会 `require` 抛异常，这里 try-catch 转成 errorMessage。
     */
    fun addTodo(title: String) = intent {
        try {
            useCases.addTodo(title)
            val todos = useCases.getTodos()                       // 重新拉一份最新列表
            reduce { state.copy(todos = todos, errorMessage = null) }
        } catch (e: Exception) {
            reduce { state.copy(errorMessage = "添加失败: ${e.message}") }
        }
    }

    /**
     * 删除：Repository 里真正删完后，state 里用 filterNot 同步移除。
     * 也可以像 addTodo 那样重新 getTodos()，这里用本地过滤省掉一次读取。
     */
    fun removeTodo(id: Long) = intent {
        useCases.removeTodo(id)
        reduce { state.copy(todos = state.todos.filterNot { it.id == id }) }
    }

    /**
     * 切换完成状态：同理，本地直接 map 出新列表，一次 reduce 搞定。
     */
    fun toggleTodo(id: Long) = intent {
        useCases.toggleTodo(id)
        reduce {
            state.copy(
                todos = state.todos.map { todo ->
                    if (todo.id == id) todo.copy(isCompleted = !todo.isCompleted) else todo
                }
            )
        }
    }

    fun clear() {
        scope.cancel()
    }
}
