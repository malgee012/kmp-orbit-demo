package com.example.kmporbit.counter.presentation

import com.example.kmporbit.counter.domain.IncrementCounterUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.orbitmvi.orbit.Container
import org.orbitmvi.orbit.ContainerHost
import org.orbitmvi.orbit.container

/**
 * ====== 第一步：State（状态） ======
 *
 * MVI 里的 **M**odel 就是这个 State。它描述"当前页面长什么样"的全部数据。
 *
 * 必须是 **不可变** 的（data class + val），每次变化都生成一个新对象（用 `copy()`）。
 * 这样 Compose / StateFlow 才能通过 `equals()` 判断"变没变"，决定要不要重绘。
 *
 * 只有一个字段 count，默认 0。
 */
data class CounterState(val count: Int = 0)

/**
 * ====== 第二步：ViewModel（Orbit 的 ContainerHost）======
 *
 * ## 和手写 MVI 的对照
 * | 手写 MVI                              | Orbit 做法                                   |
 * |---------------------------------------|----------------------------------------------|
 * | 定义 sealed class Intent              | 不需要，直接暴露方法 `fun increment()`       |
 * | 有个 `handleIntent(i: Intent)` 总入口 | 没有总入口，每个方法是独立的 `intent { }` 块 |
 * | `updateState { it.copy(...) }`        | `reduce { state.copy(...) }`                 |
 * | 自己维护 `StateFlow<State>`           | `container.stateFlow`（由 Orbit 生成）       |
 *
 * ## ContainerHost<State, SideEffect>
 *   - 第一个泛型 State       ：页面状态类型
 *   - 第二个泛型 SideEffect  ：一次性事件类型（Toast / 导航 / 震动…），
 *                             这里没有一次性事件，所以用 `Nothing` 表示"永远不会有"
 *
 * 只要实现这个接口并提供 `container`，这个类就成了一个 Orbit ViewModel。
 *
 * ## 为什么自己 new 一个 CoroutineScope？
 * commonMain（KMP 跨平台公共代码）里 **没有** Android 的 `androidx.lifecycle.ViewModel`，
 * 也没有 `viewModelScope`。所以协程的作用域得自己持有，页面销毁时手动 `cancel()`。
 *
 *   - Dispatchers.Main ：所有 intent 默认在主线程跑（更新 state 安全）
 *   - SupervisorJob    ：一个子协程出错，不会牵连其他子协程
 */
class CounterViewModel(
    // 构造函数注入 UseCase，方便测试时替换成 Mock（这里给了默认值，使用方不传也能跑）
    private val incrementCounterUseCase: IncrementCounterUseCase = IncrementCounterUseCase()
) : ContainerHost<CounterState, Nothing> {

    // VM 自己持有的协程作用域，给 Orbit 的 container 用
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    /**
     * Orbit 的 **容器**：包住 State + 协程 + intent 队列。
     * `scope.container(CounterState())` 表示"用这个 scope 驱动，初始状态是 count=0"。
     * 外部用 `viewModel.container.stateFlow` 或 Compose 的 `collectAsState()` 订阅。
     */
    override val container: Container<CounterState, Nothing> =
        scope.container(CounterState())

    /**
     * ====== 第三步：业务方法 = 一个 intent 块 ======
     *
     * 调用链：UI 点击 → vm.increment() → intent { } 入队 → Orbit 执行 → reduce 改 state → Compose 重绘
     *
     *   - `intent { ... }` 是 Orbit 提供的 DSL 扩展方法（ContainerHost 接口里带的）
     *   - intent 块里的 `state` 是 **当前最新状态**（由 Orbit 保证读到最新值）
     *   - `reduce { state.copy(...) }` 里返回的新对象会被发射给所有订阅者
     *
     * 重要：Orbit 的 intent 是 **串行队列**，多次调用会按顺序执行，不会有并发改 state 的问题。
     */
    fun increment() = intent {
        reduce { state.copy(count = incrementCounterUseCase(state.count)) }
    }

    /** 重置为 0，同样是一次 reduce。 */
    fun reset() = intent {
        reduce { state.copy(count = 0) }
    }

    /**
     * ====== 第四步：清理 ======
     *
     * Screen 销毁（离开页面）时由 Compose 的 DisposableEffect 调用这里，
     * cancel 掉 scope 就会连同 Orbit 的 container 一起停掉，避免内存泄漏。
     */
    fun clear() {
        scope.cancel()
    }
}
