package com.example.kmporbit.shop.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.kmporbit.shop.domain.Product
import org.orbitmvi.orbit.compose.collectAsState

/**
 * ShopScreen —— Shop Demo 的视图
 *
 * 整个页面是一个纵向滚动列表（LazyColumn），从上到下分 5 块：
 *   1) 标题说明
 *   2) 用户信息卡片（对应场景 1）
 *   3) 商品列表（加入购物车对应场景 2）
 *   4) 错误提示（如果有）
 *   5) 购物车结算卡（对应场景 3）
 *   6) 结算结果（如果结算成功）
 *
 * UI 完全按 state 分支渲染，交互回调全部进 viewModel.xxx()。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopScreen(
    onBack: () -> Unit = {},
    viewModel: ShopViewModel = remember { ShopViewModel() }
) {
    DisposableEffect(viewModel) { onDispose { viewModel.clear() } }

    val state by viewModel.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Shop Demo") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── 1) 说明 ─────────────────────────────────────────
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "UseCase 三种场景演示",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "场景1: 直接调Repository  场景2: CartUseCases  场景3: CheckoutUseCase",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
                Spacer(Modifier.height(4.dp))
            }

            // ── 2) 用户信息（场景 1：VM 直接调 userRepository.getUser() ──
            state.user?.let { user ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = user.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "场景1: userRepository.getUser() 直接调用",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                )
                            }
                            Text(
                                text = "${user.points} 积分",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // ── 3) 商品列表标题（场景 2：通过 CartUseCases 加入购物车） ──
            item {
                Text(
                    text = "商品列表",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "场景2: addToCart → cartUseCases.addToCart()（含限购/库存规则）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
            }

            // 每个商品一张卡片；cart 里有对应条目就显示数量和减号按钮
            items(state.products) { product ->
                val qty = state.cart.find { it.product.id == product.id }?.quantity ?: 0
                ProductCard(
                    product = product,
                    cartQuantity = qty,
                    onAdd = { viewModel.addToCart(product.id) },
                    onRemove = { viewModel.removeFromCart(product.id) }
                )
            }

            // ── 4) 错误提示（限购/库存不足等） ──────────────────────
            state.errorMessage?.let { msg ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = msg,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.dismissResult() }) { Text("关闭") }
                        }
                    }
                }
            }

            // ── 5) 结算卡（场景 3：CheckoutUseCase 跨 Repository 写入） ──
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "购物车 (${state.cartCount} 件)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "场景3: checkout() → checkoutUseCase()（跨 Cart + User Repository）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "合计: ¥${state.totalPrice.toPrice()}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            // 结算按钮：loading 时显示"结算中"+转圈
                            Button(
                                onClick = { viewModel.checkout() },
                                enabled = state.canCheckout
                            ) {
                                if (state.isCheckingOut) {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .height(16.dp)
                                            .width(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("结算中...")
                                } else {
                                    Text(if (state.cart.isEmpty()) "购物车为空" else "立即结算")
                                }
                            }
                        }
                    }
                }
            }

            // ── 6) 结算成功结果卡（展示折扣、积分） ──────────────────
            state.checkoutResult?.let { result ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "结算成功",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(8.dp))
                            Text("原价：¥${result.originalPrice.toPrice()}")
                            if (result.discountRate < 1.0) {
                                Text(
                                    text = "会员折扣：${(result.discountRate * 10).toInt()} 折",
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "实付：¥${result.finalPrice.toPrice()}",
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "本次获得 ${result.pointsEarned} 积分",
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { viewModel.dismissResult() },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("继续购物") }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ProductCard(
    product: Product,
    cartQuantity: Int,
    onAdd: () -> Unit,
    onRemove: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "¥${product.price}  库存 ${product.stock} 件  限购 3 件",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
            // 已加入购物车才显示"-"和数量，加号始终在
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (cartQuantity > 0) {
                    TextButton(onClick = onRemove) { Text("-") }
                    Text(
                        text = "$cartQuantity",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                Button(onClick = onAdd) { Text("+") }
            }
        }
    }
}

/**
 * Double 保留两位小数的 KMP 兼容写法。
 *
 * 为什么不用 `"%.2f".format(this)`？—— Kotlin/Native（iOS 端）没有 String.format 支持，
 * 所以要手动拼字符串：整数部分 + "." + 两位补零的小数部分。
 */
private fun Double.toPrice(): String {
    val intPart = toLong()
    val decPart = ((this - intPart) * 100).toLong()
    return "$intPart.${decPart.toString().padStart(2, '0')}"
}
