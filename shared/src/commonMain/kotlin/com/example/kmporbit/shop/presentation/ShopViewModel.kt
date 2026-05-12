package com.example.kmporbit.shop.presentation

import com.example.kmporbit.shop.domain.CartItem
import com.example.kmporbit.shop.domain.CartUseCases
import com.example.kmporbit.shop.domain.CheckoutResult
import com.example.kmporbit.shop.domain.CheckoutUseCase
import com.example.kmporbit.shop.domain.InMemoryCartRepository
import com.example.kmporbit.shop.domain.InMemoryProductRepository
import com.example.kmporbit.shop.domain.InMemoryUserRepository
import com.example.kmporbit.shop.domain.Product
import com.example.kmporbit.shop.domain.ProductRepository
import com.example.kmporbit.shop.domain.User
import com.example.kmporbit.shop.domain.UserRepository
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
 * ShopState —— 商店页的完整状态
 *
 * 一个 state 包住：商品、购物车、用户、结算中标记、结算结果、错误信息。
 * 派生属性：
 *   - totalPrice   → 购物车商品总价
 *   - cartCount    → 购物车商品总件数
 *   - canCheckout  → 可结算？（购物车非空 + 不在结算中）
 *
 * 这些派生值 UI 直接用，不用在 Composable 里算。
 */
data class ShopState(
    val products: List<Product> = emptyList(),
    val cart: List<CartItem> = emptyList(),
    val user: User? = null,
    val isCheckingOut: Boolean = false,
    val checkoutResult: CheckoutResult? = null,
    val errorMessage: String? = null
) {
    val totalPrice: Double get() = cart.sumOf { it.product.price * it.quantity }
    val cartCount: Int get() = cart.sumOf { it.quantity }
    val canCheckout: Boolean get() = cart.isNotEmpty() && !isCheckingOut
}

/**
 * ShopViewModel —— 本工程最综合的一个 VM，把前面学到的东西全用上了
 *
 * ## 它演示了什么？
 *
 * ### UseCase 三种场景（README 里最重要的一张表）
 *   | 场景 | 写法                         | 这里的例子                      |
 *   |------|------------------------------|---------------------------------|
 *   | 1    | ViewModel 直接调 Repository  | 读取 user / products            |
 *   | 2    | 聚合 XxxUseCases             | addToCart / removeFromCart      |
 *   | 3    | 独立跨域 UseCase             | checkout 同时写 Cart + User     |
 *
 * ### 关键判据（怎么选）
 *   这个操作"**写了几个域**"？
 *   - 只读、没规则                → 场景 1（直接调）
 *   - 写一个域，有规则            → 场景 2（聚合）
 *   - 写多个域                    → 场景 3（独立 UseCase）
 *
 * ### Orbit 用法复习
 *   - container(state) { init } 做首屏加载（同 Todo）
 *   - intent { reduce { } } 做普通状态变更（同 Counter）
 *   - checkout 走外部 Job + scope.launch，因为要可取消的长任务（同 Fetch / Timer）
 */
class ShopViewModel(
    private val productRepository: ProductRepository = InMemoryProductRepository(),
    private val userRepository: UserRepository = InMemoryUserRepository(),
    // 注意：cartRepository 同一个实例被 CartUseCases 和 CheckoutUseCase 共用，
    // 这样 checkout 清空后，cartUseCases.getCart() 读到的也是空车
    cartRepository: InMemoryCartRepository = InMemoryCartRepository(),
    private val cartUseCases: CartUseCases = CartUseCases(cartRepository),
    private val checkoutUseCase: CheckoutUseCase = CheckoutUseCase(cartRepository, userRepository)
) : ContainerHost<ShopState, Nothing> {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override val container: Container<ShopState, Nothing> =
        scope.container(ShopState()) {
            // ===== 场景 1：直接调 Repository =====
            // 读取商品和用户是纯 CRUD，没有业务规则，不值得为它写 UseCase。
            // 直接在 container 的 init 里 reduce 一次就搞定首屏数据。
            reduce {
                state.copy(
                    products = productRepository.getProducts(),
                    user = userRepository.getUser()
                )
            }
        }

    // 专门跑 checkout 的协程句柄，用于"新请求取消旧请求"
    private var checkoutJob: Job? = null

    /**
     * ===== 场景 2：通过 CartUseCases 加入购物车 =====
     * 业务规则（限购 / 库存）都在 CartUseCases 里，这里只负责：
     *   - 从 state 里找到对应的 Product
     *   - 调 UseCase
     *   - 根据 Result 成功/失败分支，把结果写进 state
     */
    fun addToCart(productId: Int) = intent {
        val product = state.products.find { it.id == productId } ?: return@intent
        // Result.fold：成功走 onSuccess，失败走 onFailure，比 try-catch 更直白
        cartUseCases.addToCart(product).fold(
            onSuccess = {
                reduce {
                    state.copy(
                        cart = cartUseCases.getCart(),      // 重新读一份最新购物车
                        errorMessage = null
                    )
                }
            },
            onFailure = { e ->
                // 失败时把错误信息写进 state，UI 的错误卡片会展示出来
                reduce { state.copy(errorMessage = e.message) }
            }
        )
    }

    /** 场景 2：通过 CartUseCases 减少数量（纯 CRUD，没有规则，但仍然走 UseCase 保持一致） */
    fun removeFromCart(productId: Int) = intent {
        cartUseCases.removeFromCart(productId)
        reduce { state.copy(cart = cartUseCases.getCart()) }
    }

    /**
     * ===== 场景 3：通过 CheckoutUseCase 结算（跨域） =====
     *
     * 为什么不 `= intent { ... }` 而要用外部 Job？
     *   - checkout 是长任务（delay(1200)）
     *   - 我们希望"用户快速点两次结算"时，新的取消旧的，而不是排队
     *   - 这正是 Fetch 示例里的"外部 Job 互斥"模式，复制过来用
     *
     * 注意：这个方法是普通函数，不是 intent；**在 scope.launch 里**，每次要写 state 还是走 `intent { reduce { } }`，
     * 这样 state 写入依然是安全的（Orbit 串行队列保证），又能随时取消整个长任务。
     */
    fun checkout() {
        // 直接读 stateFlow.value 而不走 intent：只是个防御性判断，不改 state
        if (!container.stateFlow.value.canCheckout) return
        checkoutJob?.cancel()
        checkoutJob = scope.launch {
            // 先写 loading
            intent { reduce { state.copy(isCheckingOut = true, errorMessage = null) } }
            try {
                val result = checkoutUseCase()
                // 成功：关 loading + 写结果 + 重新读购物车和用户（积分变了）
                intent {
                    reduce {
                        state.copy(
                            isCheckingOut = false,
                            checkoutResult = result,
                            cart = cartUseCases.getCart(),
                            user = userRepository.getUser()
                        )
                    }
                }
            } catch (e: Exception) {
                // 失败：关 loading + 写错误
                intent {
                    reduce { state.copy(isCheckingOut = false, errorMessage = e.message) }
                }
            }
        }
    }

    /** 关掉"结算成功"卡片 / 错误卡片 */
    fun dismissResult() = intent {
        reduce { state.copy(checkoutResult = null, errorMessage = null) }
    }

    fun clear() {
        checkoutJob?.cancel()
        scope.cancel()
    }
}
