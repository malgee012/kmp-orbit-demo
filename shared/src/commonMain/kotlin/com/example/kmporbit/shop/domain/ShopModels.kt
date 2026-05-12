package com.example.kmporbit.shop.domain

/**
 * Shop Demo 用到的所有数据模型，都是 `data class` + 不可变字段。
 * 把模型集中在一个文件里是小规模项目的常见做法，大项目会按领域拆分。
 */

/** 商品：价格、库存都是不可变的快照 */
data class Product(
    val id: Int,
    val name: String,
    val price: Double,
    val stock: Int
)

/** 购物车条目：商品 + 数量 */
data class CartItem(
    val product: Product,
    val quantity: Int
)

/** 用户信息：积分、是否会员（用来判断是否打折） */
data class User(
    val name: String,
    val points: Int,
    val isMember: Boolean
)

/**
 * 结算结果：把"原价 / 实付 / 折扣率 / 本次积分"一起返回给 UI。
 * 用一个结果对象比 4 个分散的字段清晰得多。
 */
data class CheckoutResult(
    val originalPrice: Double,
    val finalPrice: Double,
    val discountRate: Double,
    val pointsEarned: Int
)
