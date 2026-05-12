package com.example.kmporbit.todo.domain

/**
 * TodoItem —— 一条待办事项的数据模型
 *
 * `data class` 让 Kotlin 自动生成 equals / hashCode / copy / toString。
 * 每次修改都用 `copy()` 生成新对象，不在原对象上改字段，这样 Compose 才能感知到"变了"。
 */
data class TodoItem(
    val id: Long,
    val title: String,
    val isCompleted: Boolean = false
)

/**
 * TodoRepository —— 数据访问的 **抽象**
 *
 * 为什么定义一个接口而不是直接写实现？
 *   - 上层（UseCase / ViewModel）只依赖接口，不关心数据到底来自内存、数据库还是网络
 *   - 测试时可以轻松替换成 FakeRepository
 *   - 这是"依赖倒置"的典型用法：高层不依赖低层，双方都依赖抽象
 */
interface TodoRepository {
    fun getTodos(): List<TodoItem>
    fun addTodo(title: String): TodoItem
    fun removeTodo(id: Long)
    fun toggleTodo(id: Long): TodoItem?
}

/**
 * InMemoryTodoRepository —— 一个"纯内存"的实现，方便 Demo 跑起来
 *
 * 真实项目会换成 Room / SQLDelight / Ktor 请求等。上层代码完全不用改。
 * `init { }` 里塞了三条种子数据，进入 Demo 时列表不会是空的，体验更好。
 */
class InMemoryTodoRepository : TodoRepository {
    private val todos = mutableListOf<TodoItem>()
    private var nextId = 1L

    init {
        todos.add(TodoItem(nextId++, "学习 Orbit-MVI 架构", false))
        todos.add(TodoItem(nextId++, "理解 intent { reduce { } } DSL", false))
        todos.add(TodoItem(nextId++, "掌握 postSideEffect", true))
    }

    // toList() 返回一个 **新的** 不可变快照，外部拿到后改不动内部 todos，防御性拷贝
    override fun getTodos(): List<TodoItem> = todos.toList()

    override fun addTodo(title: String): TodoItem {
        val todo = TodoItem(nextId++, title)
        todos.add(0, todo)      // 加到列表开头，新任务优先显示
        return todo
    }

    override fun removeTodo(id: Long) {
        todos.removeAll { it.id == id }
    }

    override fun toggleTodo(id: Long): TodoItem? {
        val index = todos.indexOfFirst { it.id == id }
        if (index == -1) return null
        val updated = todos[index].copy(isCompleted = !todos[index].isCompleted)
        todos[index] = updated
        return updated
    }
}
