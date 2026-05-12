package com.example.kmporbit.timer.domain

/**
 * Timer 相关的 UseCases —— 每个动作一个类
 *
 * 这些 UseCase 看着很简单（几乎就是一行代码），这里这样拆是为了：
 *   1) 示范"每个业务动作一个 UseCase"的写法
 *   2) 未来若要加规则（例如"最大计时 1 小时"）只需改对应 UseCase，不用动 ViewModel
 *
 * ## 关于返回 `Pair<Int, Boolean>`
 * `currentSeconds to true` 是 Kotlin 的 Pair 语法糖，等价于 `Pair(currentSeconds, true)`。
 * 这里用 Pair 把"秒数 + 是否运行中"一次性返回。真实项目里更推荐定义一个
 * `data class TimerResult(val seconds: Int, val isRunning: Boolean)`，可读性更好。
 */

/** 开始计时：不改变当前秒数，只把运行状态置 true */
class StartTimerUseCase {
    operator fun invoke(currentSeconds: Int) = currentSeconds to true
}

/** 暂停计时：秒数保留，运行状态置 false */
class PauseTimerUseCase {
    operator fun invoke(currentSeconds: Int) = currentSeconds to false
}

/** 重置：秒数清零 + 停止运行 */
class ResetTimerUseCase {
    operator fun invoke() = 0 to false
}

/** 滴答一次：秒数 +1（实际计时器每秒调一次） */
class TickUseCase {
    operator fun invoke(currentSeconds: Int) = currentSeconds + 1
}
