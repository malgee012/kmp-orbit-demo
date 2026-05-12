package com.example.kmporbit.shop.domain

import kotlinx.coroutines.delay

/**
 * 【UseCase 场景 3】**独立 UseCase**：协调多个 Repository
 *
 * ## 什么时候用独立 UseCase？
 *   - 一个业务动作同时 **写** 多个 Repository
 *   - 或者这个业务动作可能被多个 ViewModel 复用
 *
 * 结算（checkout）就是典型：
 *   - 写 CartRepository：清空购物车
 *   - 写 UserRepository：给用户加积分
 *
 * 这两件事必须"一起做"，不能只做一半。放在 ViewModel 里写，ViewModel 就要知道两个 Repo 的细节；
 * 放在任一 Repository 里都会让它依赖另一个 Repository（职责不干净）。
 * 最好的位置就是这里——独立的 UseCase 类。
 *
 * ## 本例的业务规则
 *   1. 购物车为空 → 直接抛异常
 *   2. 会员享受 9 折；非会员无折扣
 *   3. 每消费 10 元积 1 分
 *   4. 清空购物车 + 写积分（跨域）
 *
 * ## suspend + delay 模拟网络
 *   结算通常是要请求服务端的，这里用 delay(1200) 模拟 1.2s 的网络耗时。
 *   ViewModel 调 checkoutUseCase() 时需要在协程里 await，所以是 suspend 函数。
 */
class CheckoutUseCase(
    private val cartRepository: CartRepository,
    private val userRepository: UserRepository
) {
    suspend operator fun invoke(): CheckoutResult {
        val cart = cartRepository.getCart()
        if (cart.isEmpty()) throw Exception("购物车为空")

        val user = userRepository.getUser()
        // sumOf：列表求和的便捷方法，等价于 fold(0.0) { acc, it -> acc + ... }
        val originalPrice = cart.sumOf { it.product.price * it.quantity }

        // 业务规则 1：会员 9 折
        val discountRate = if (user.isMember) 0.9 else 1.0
        val finalPrice = originalPrice * discountRate

        // 业务规则 2：每消费 10 元获得 1 积分（向下取整）
        val pointsEarned = (finalPrice / 10).toInt()

        // 模拟服务端处理时间
        delay(1200)

        // 跨 Repository 写操作（独立 UseCase 的价值就体现在这里）
        cartRepository.clear()
        userRepository.addPoints(pointsEarned)

        return CheckoutResult(
            originalPrice = originalPrice,
            finalPrice = finalPrice,
            discountRate = discountRate,
            pointsEarned = pointsEarned
        )
    }
}
