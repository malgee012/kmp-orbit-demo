package com.example.kmporbit.counter.domain

/**
 * IncrementCounterUseCase —— 一个"业务动作"的最小封装
 *
 * ## 这是什么？
 * UseCase（用例）= 一段可以复用的业务逻辑。这里的逻辑就是"把数字 +1"。
 *
 * 真实项目里当然不会把 +1 这种事单独写一个类，这里只是演示 **分层** 的意思：
 *   - ViewModel（上层）  ：负责流程编排、状态变更、调用 UseCase
 *   - UseCase（中层）    ：负责业务规则本身（可以独立被测试、被复用）
 *   - Repository（下层） ：负责数据读写（本例没用到）
 *
 * ## 为什么用 `operator fun invoke(...)`？
 * 定义 `invoke` 以后，这个类的实例就能像函数一样调用：
 *
 *     val useCase = IncrementCounterUseCase()
 *     val next = useCase(10)   // 等价于 useCase.invoke(10) → 11
 *
 * 这是 Kotlin 在 UseCase/Interactor 模式里的常见写法，调用点读起来像调一个函数。
 */
class IncrementCounterUseCase {
    operator fun invoke(currentCount: Int): Int = currentCount + 1
}
