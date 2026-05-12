package com.example.kmporbit.shop.domain

/**
 * 【UseCase 场景 2】**聚合 UseCases**：有业务规则、只被一个 VM 使用
 *
 * ## 什么时候用聚合 UseCases？
 *   - 有业务规则（不是纯 CRUD，那种直接调 Repo 就行）
 *   - 只写 **一个域**（这里就是"购物车"这一个域）
 *   - 只被一个 ViewModel 使用（Shop 这里只被 ShopViewModel 用）
 *
 * 满足以上三条的操作可以 "打包" 成一个 UseCases 数据类。好处：
 *   - ViewModel 的依赖变少：从"依赖多个 UseCase 类"→"依赖一个 UseCases"
 *   - 相关的业务规则集中在同一个文件里，易于维护
 *
 * ## 和 CheckoutUseCase 对比
 *   CartUseCases  只写 CartRepository              → 单域操作 → 聚合
 *   CheckoutUseCase 写 CartRepository + UserRepository → 跨域操作 → 独立 UseCase
 */
data class CartUseCases(
    private val cartRepository: CartRepository
) {
    fun getCart(): List<CartItem> = cartRepository.getCart()

    fun getQuantity(productId: Int): Int = cartRepository.getQuantity(productId)

    /**
     * 加入购物车：业务规则集中在这里
     *   1) 限购：单品最多 maxQty 件
     *   2) 库存：不能超过 product.stock
     *
     * ## 返回 `Result<Unit>` 而不是直接抛异常
     *   - 失败是"预期中"的（触达上限是常见情况）
     *   - Result 让调用方用 fold(...) 显式处理成功/失败两个分支，比 try-catch 更清晰
     *   - Unit 表示"成功时不需要返回值"
     *
     * @param product 商品对象：由 ViewModel 从 ProductRepository 查好传进来。
     *                 这样 CartUseCases 不必依赖 ProductRepository，职责更干净。
     * @param maxQty  单品限购数量，默认 3
     */
    fun addToCart(product: Product, maxQty: Int = 3): Result<Unit> {
        val currentQty = cartRepository.getQuantity(product.id)
        if (currentQty >= maxQty)
            return Result.failure(Exception("「${product.name}」单品最多购买 ${maxQty} 件"))
        if (currentQty >= product.stock)
            return Result.failure(Exception("「${product.name}」库存不足"))

        cartRepository.addItem(product)
        return Result.success(Unit)
    }

    fun removeFromCart(productId: Int) = cartRepository.removeItem(productId)
}
