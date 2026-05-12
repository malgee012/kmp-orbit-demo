package com.example.kmporbit.fetch.presentation

import com.example.kmporbit.fetch.domain.Article
import com.example.kmporbit.fetch.domain.FetchArticlesUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.Container
import org.orbitmvi.orbit.ContainerHost
import org.orbitmvi.orbit.container

/**
 * FetchState —— 异步加载的典型状态
 *
 * 三态 + 计数：
 *   - isLoading / articles / errorMessage   → loading、数据、错误
 *   - loadCount                             → 累计加载次数（为了 UI 上看"第几次失败"，普通项目不需要）
 *
 * 派生属性：
 *   - hasData   → 有数据没？
 *   - showEmpty → 不在 loading + 无数据 + 无错误，才显示"暂无数据"空态
 */
data class FetchState(
    val isLoading: Boolean = false,
    val articles: List<Article> = emptyList(),
    val errorMessage: String? = null,
    val loadCount: Int = 0
) {
    val hasData: Boolean get() = articles.isNotEmpty()
    val showEmpty: Boolean get() = !isLoading && articles.isEmpty() && errorMessage == null
}

/**
 * FetchViewModel —— 演示 **"新请求取消旧请求"** 的互斥加载
 *
 * ## 场景
 * 用户连续点了两次"刷新"：
 *   - 第 1 次请求还没回来，第 2 次就点了
 *   - 第 1 次的响应如果晚到，会覆盖第 2 次的结果 → 用户看到的是"老数据"
 *
 * ## 为什么不能只靠 Orbit 的串行队列？
 * Orbit 的 intent **串行**只能保证"写 state 不并发"，但并不会"新的来了取消旧的"。
 * 如果把 fetch 写在 intent 里，两次调用会一个接一个跑完，总共等 3 秒；而且中间没法取消。
 *
 * ## 正确做法：外部 `loadJob?.cancel()` + `scope.launch`
 *   - 每次调 loadArticles()：先取消上一次的 loadJob，再 launch 新的
 *   - 新的请求启动时，旧的已经被 cancel，不会再走到 reduce
 *   - intent 内部只负责"写 state"，请求本身在外部 scope 上跑
 *
 * 这个模式和 Timer 的外部 Job 是同一个套路："长任务放外部，state 写入走 intent"。
 */
class FetchViewModel(
    private val fetchArticlesUseCase: FetchArticlesUseCase = FetchArticlesUseCase()
) : ContainerHost<FetchState, Nothing> {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override val container: Container<FetchState, Nothing> =
        scope.container(FetchState())

    // 保存当前在跑的请求协程句柄，用来"新请求到来时取消它"
    private var loadJob: Job? = null

    /**
     * 首次 / 手动加载
     *   注意这里 **不是 `= intent { ... }`**：
     *   - 如果写成 intent，两次点击会排队，无法"取消旧的"
     *   - 写成普通函数，直接在 scope 上 launch，就能随时 cancel
     */
    fun loadArticles() {
        loadJob?.cancel()                // 取消可能存在的旧请求
        loadJob = scope.launch { doLoad() }
    }

    /** 刷新：和 loadArticles 实现一样，分两个方法只是语义更清楚 */
    fun refresh() {
        loadJob?.cancel()
        loadJob = scope.launch { doLoad() }
    }

    /** 关掉错误提示：这里是单次 state 变更，用 intent 就够了 */
    fun dismissError() = intent {
        reduce { state.copy(errorMessage = null) }
    }

    /**
     * 真正执行加载的私有 suspend 函数。
     *
     * 它在 scope.launch 里跑，`intent { ... }` 块仍然走 Orbit 的串行队列——
     * 这样我们既有"可取消的请求"，又有"安全的 state 写入"。
     */
    private suspend fun doLoad() = intent {
        reduce { state.copy(isLoading = true, errorMessage = null) }
        try {
            val articles = fetchArticlesUseCase()
            reduce {
                state.copy(
                    isLoading = false,
                    articles = articles,
                    loadCount = state.loadCount + 1
                )
            }
        } catch (e: Exception) {
            reduce { state.copy(isLoading = false, errorMessage = e.message ?: "未知错误") }
        }
    }

    fun clear() {
        loadJob?.cancel()
        scope.cancel()
    }
}
