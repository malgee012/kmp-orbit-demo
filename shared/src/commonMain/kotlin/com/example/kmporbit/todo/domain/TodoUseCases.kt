package com.example.kmporbit.todo.domain

/**
 * TodoUseCases —— 把 Todo 功能相关的所有 UseCase "打包" 成一个对象
 *
 * ## 什么时候该聚合成 `XxxUseCases`？
 * 在 Shop 示例里总结得很清楚（见 README）：
 *   - 纯 CRUD 没业务规则  → ViewModel 直接用 Repository 就行，别写 UseCase
 *   - 有规则、只被 1 个 VM 用 → 聚合成一个 UseCases（当前这种）
 *   - 跨多个 Repository 写  → 抽独立 UseCase 类
 *
 * 这里 `addTodo` 里就有一条 **业务规则**：空白标题不允许，必须抛异常。这条规则
 * 不该放在 Repository（Repository 只管存取），也不该放在 ViewModel（VM 只管流程），
 * 所以用 UseCase 承担。
 *
 * ## 为什么是 `data class` 而不是普通 class？
 * 只是为了免费拿到 equals/toString/copy，方便测试时替换字段。功能上等价于普通类。
 */
data class TodoUseCases(private val repository: TodoRepository) {

    fun getTodos(): List<TodoItem> = repository.getTodos()

    /**
     * 业务规则：标题 trim 后不能为空，否则抛 IllegalArgumentException。
     * ViewModel 里会 try-catch 这个异常并把错误信息写进 state.errorMessage。
     */
    fun addTodo(title: String): TodoItem {
        val trimmed = title.trim()
        require(trimmed.isNotEmpty()) { "Title cannot be empty" }
        return repository.addTodo(trimmed)
    }

    fun removeTodo(id: Long) = repository.removeTodo(id)

    fun toggleTodo(id: Long): TodoItem? = repository.toggleTodo(id)
}
