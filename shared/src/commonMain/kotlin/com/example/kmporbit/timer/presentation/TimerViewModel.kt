package com.example.kmporbit.timer.presentation

import com.example.kmporbit.timer.domain.PauseTimerUseCase
import com.example.kmporbit.timer.domain.ResetTimerUseCase
import com.example.kmporbit.timer.domain.StartTimerUseCase
import com.example.kmporbit.timer.domain.TickUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.Container
import org.orbitmvi.orbit.ContainerHost
import org.orbitmvi.orbit.container

/**
 * TimerState —— 计时器状态
 *
 * `formattedTime` 是派生属性：UI 只想要 "01:23" 这种格式的字符串，直接在 state 上暴露出来，
 * Composable 不用自己算。派生属性让 state 和 UI 保持"所见即所得"。
 *
 * canStart / canPause / canReset 也是派生属性，UI 可以直接用它们控制按钮的 enabled 状态：
 *   - canStart：当前没在跑时才能按"开始"
 *   - canPause：当前在跑时才能按"暂停"
 *   - canReset：有过计时（>0）才能按"重置"
 */
data class TimerState(
    val seconds: Int = 0,
    val isRunning: Boolean = false
) {
    val formattedTime: String
        get() {
            val minutes = seconds / 60
            val secs = seconds % 60
            return "${minutes.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
        }
    val canStart: Boolean get() = !isRunning
    val canPause: Boolean get() = isRunning
    val canReset: Boolean get() = seconds > 0
}

/**
 * TimerViewModel —— 演示 "长任务 + 任务互斥"
 *
 * ## 为什么不能把 tick 循环写进 intent 里？
 *
 * Orbit 的 intent 是 **串行队列**：同一时刻只跑一个 intent，后来的排队等。
 * 如果这样写：
 *
 *     fun start() = intent {
 *         while (true) {
 *             delay(1000)
 *             reduce { state.copy(seconds = state.seconds + 1) }
 *         }
 *     }
 *
 * 这个 intent 会 **永远占着队列**，后面的 pause / reset 再也执行不了。
 * 而且在 intent 内部也没法从外部取消（想停都停不下）。
 *
 * ## 正确做法：外部 `Job?` + `scope.launch`
 *
 * 把"长时间跑"的循环放到 VM 自己持有的 scope 上，内部每秒通过 `tick()` 派发一次
 * 短 intent 把秒数 +1 写回 state。这样：
 *   - intent 队列永远不会被堵住
 *   - timerJob?.cancel() 可以从外部随时停掉循环
 *   - 新一轮 start() 会先 cancel 旧的，天然实现"任务互斥"
 *
 * 这个模式在 Fetch 示例的"新请求取消旧请求"里还会再看到一次。
 */
class TimerViewModel(
    private val startTimerUseCase: StartTimerUseCase = StartTimerUseCase(),
    private val pauseTimerUseCase: PauseTimerUseCase = PauseTimerUseCase(),
    private val resetTimerUseCase: ResetTimerUseCase = ResetTimerUseCase(),
    private val tickUseCase: TickUseCase = TickUseCase()
) : ContainerHost<TimerState, Nothing> {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override val container: Container<TimerState, Nothing> =
        scope.container(TimerState())

    // 关键字段：保存当前在跑的循环协程的句柄，用来取消它
    private var timerJob: Job? = null

    fun start() = intent {
        // 防抖：已经在跑就忽略（避免重复点击 start 启动多份循环）
        if (state.isRunning) return@intent

        val (_, running) = startTimerUseCase(state.seconds)
        reduce { state.copy(isRunning = running) }

        // 取消上一个循环（正常情况下已经是 null，这里是防御性写法）
        timerJob?.cancel()
        // 在外部 scope 上启动循环，不占 intent 队列
        timerJob = scope.launch {
            // isActive：scope 被 cancel 后自动变 false，循环干净退出
            while (isActive) {
                delay(1000)
                tick()          // 每秒派发一次短 intent：写一次 state
            }
        }
    }

    fun pause() = intent {
        // 暂停 = 停掉外部循环 + 把 state 的 running 置 false
        timerJob?.cancel()
        timerJob = null
        val (_, running) = pauseTimerUseCase(state.seconds)
        reduce { state.copy(isRunning = running) }
    }

    fun reset() = intent {
        // 重置 = 停循环 + 清零
        timerJob?.cancel()
        timerJob = null
        val (seconds, running) = resetTimerUseCase()
        reduce { state.copy(seconds = seconds, isRunning = running) }
    }

    /**
     * 一次 tick：只读 state、算新值、写回。
     * 注意它是 `private`：外部用不到，只是 start() 循环内部的实现细节。
     */
    private fun tick() = intent {
        reduce { state.copy(seconds = tickUseCase(state.seconds)) }
    }

    fun clear() {
        // 双保险：显式 cancel job，再 cancel scope。scope 被 cancel 后 job 也会自动取消
        timerJob?.cancel()
        scope.cancel()
    }
}
