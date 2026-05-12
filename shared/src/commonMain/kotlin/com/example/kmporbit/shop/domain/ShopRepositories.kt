package com.example.kmporbit.shop.domain

// ─── Repository 接口 ───────────────────────────────────────────────────────────

/**
 * Shop 用到的三个 Repository（仓库）接口 + 内存实现。
 *
 * 每个 Repository 只管一个 **领域**（Product / Cart / User），这就是"分域"。
 * 后面的 UseCase 看"只写一个域"还是"跨多个域"来决定是聚合 UseCases 还是独立 UseCase。
 */

interface ProductRepository {
    fun getProducts(): List<Product>
}

interface CartRepository {
    fun getCart(): List<CartItem>
    fun getQuantity(productId: Int): Int
    fun addItem(product: Product)
    fun removeItem(productId: Int)
    fun clear()
}

interface UserRepository {
    fun getUser(): User
    fun addPoints(points: Int)
}

// ─── 内存实现 ──────────────────────────────────────────────────────────────────
// Demo 用，全部数据住在内存里。真实项目会换成 DB / 网络请求，上层接口不变。

class InMemoryProductRepository : ProductRepository {
    // 商品是静态的，直接写死几条
    private val products = listOf(
        Product(id = 1, name = "无线耳机", price = 299.0, stock = 10),
        Product(id = 2, name = "充电宝",   price = 99.0,  stock = 5),
        Product(id = 3, name = "手机支架", price = 39.0,  stock = 3)
    )
    override fun getProducts() = products
}

class InMemoryCartRepository : CartRepository {
    // 用 Map<productId, CartItem> 存，加/减更方便
    private val items = mutableMapOf<Int, CartItem>()

    override fun getCart() = items.values.toList()

    override fun getQuantity(productId: Int) = items[productId]?.quantity ?: 0

    override fun addItem(product: Product) {
        val current = items[product.id]
        items[product.id] = if (current == null) {
            CartItem(product, 1)                                   // 第一次加：数量 1
        } else {
            current.copy(quantity = current.quantity + 1)          // 已在车里：数量 +1
        }
    }

    override fun removeItem(productId: Int) {
        val current = items[productId] ?: return
        if (current.quantity <= 1) items.remove(productId)         // 只剩 1 件，直接移出购物车
        else items[productId] = current.copy(quantity = current.quantity - 1)
    }

    override fun clear() = items.clear()
}

class InMemoryUserRepository : UserRepository {
    // 种子用户：会员 + 100 积分
    private var user = User(name = "张三（会员）", points = 100, isMember = true)
    override fun getUser() = user
    override fun addPoints(points: Int) {
        user = user.copy(points = user.points + points)
    }
}
